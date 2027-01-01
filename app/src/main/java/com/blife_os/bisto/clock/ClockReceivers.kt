package com.blife_os.bisto.clock

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.blife_os.bisto.MainActivity
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.clock.AlarmMath
import com.blife_os.bisto.core.engines.clock.AlarmTargetKind
import com.blife_os.bisto.core.engines.clock.SnoozeRules
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.ClockAlarmEntity
import com.blife_os.bisto.data.repository.toSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Ring/dismiss/snooze handling (G11). One code path for the
 * notification actions and the ring activity's buttons, so snooze
 * rules and after-ring state can never diverge between surfaces.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(ClockScheduler.EXTRA_KIND) ?: return
        val id = intent.getStringExtra(ClockScheduler.EXTRA_ID) ?: return
        val action = intent.getStringExtra(ClockScheduler.EXTRA_ACTION)
            ?: ClockScheduler.ACTION_RING
        val openTarget = intent.getBooleanExtra(
            ClockScheduler.EXTRA_OPEN_TARGET, true
        )
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when {
                    kind == ClockScheduler.KIND_ALARM &&
                        action == ClockScheduler.ACTION_RING ->
                        ringAlarm(context, id)
                    kind == ClockScheduler.KIND_ALARM &&
                        action == ClockScheduler.ACTION_SNOOZE ->
                        snoozeAlarm(context, id)
                    kind == ClockScheduler.KIND_ALARM ->
                        dismissAlarm(context, id, openTarget)
                    kind == ClockScheduler.KIND_TIMER &&
                        action == ClockScheduler.ACTION_RING ->
                        ringTimer(context, id)
                    kind == ClockScheduler.KIND_TIMER ->
                        dismissTimer(context, id)
                }
            } finally {
                // Ring/snooze/dismiss all move the next alarm (G13).
                com.blife_os.bisto.external.ExternalSurfacesManager
                    .refreshAsync(context)
                pending.finish()
            }
        }
    }

    private suspend fun ringAlarm(context: Context, id: String) {
        val dao = BlifeDatabase.get(context).clockDao()
        val alarm = dao.alarmById(id) ?: return // orphan trigger: no-op
        if (!alarm.enabled) return
        ClockNotifications.showAlarmRinging(context, alarm)
    }

    private suspend fun snoozeAlarm(context: Context, id: String) {
        val dao = BlifeDatabase.get(context).clockDao()
        val alarm = dao.alarmById(id) ?: return
        val until = SnoozeRules.snoozeUntil(
            alarm.toSpec(), alarm.snoozesUsed, LocalDateTime.now()
        )
        ClockNotifications.cancel(context, ClockScheduler.KIND_ALARM, id)
        stopRingActivity(context)
        if (until == null) {
            // Snooze spent: snoozing again is a dismiss, said honestly
            // by the ring screen hiding the button; here it just ends.
            dismissAlarm(context, id, openTarget = false)
            return
        }
        val updated = alarm.copy(
            snoozesUsed = alarm.snoozesUsed + 1,
            snoozedUntil = until.atZone(ZoneId.systemDefault())
                .toInstant().toEpochMilli(),
            updatedAt = System.currentTimeMillis()
        )
        dao.updateAlarm(updated)
        ClockScheduler.armAlarm(context, updated)
    }

    private suspend fun dismissAlarm(
        context: Context,
        id: String,
        openTarget: Boolean
    ) {
        val dao = BlifeDatabase.get(context).clockDao()
        val alarm = dao.alarmById(id)
        ClockNotifications.cancel(context, ClockScheduler.KIND_ALARM, id)
        stopRingActivity(context)
        if (alarm != null) {
            val after = AlarmMath.afterRing(alarm.toSpec())
            val updated = alarm.copy(
                enabled = after.enabled,
                snoozesUsed = 0,
                snoozedUntil = 0L,
                updatedAt = System.currentTimeMillis()
            )
            dao.updateAlarm(updated)
            // Repeating alarms re-arm for their next day right away;
            // one-shots are now off and armAlarm cancels their trigger.
            ClockScheduler.armAlarm(context, updated)
            if (openTarget) openTarget(context, alarm)
        }
    }

    private suspend fun ringTimer(context: Context, id: String) {
        val dao = BlifeDatabase.get(context).clockDao()
        val timer = dao.timerById(id) ?: return
        if (timer.state != "RUNNING") return
        val done = timer.copy(
            state = "DONE", endAtMs = 0L, remainingMs = 0L,
            updatedAt = System.currentTimeMillis()
        )
        dao.updateTimer(done)
        ClockNotifications.showTimerDone(context, done.id, done.label)
    }

    private fun dismissTimer(context: Context, id: String) {
        ClockNotifications.cancel(context, ClockScheduler.KIND_TIMER, id)
    }

    private fun stopRingActivity(context: Context) {
        context.sendBroadcast(
            Intent(ClockScheduler.ACTION_STOP_RING)
                .setPackage(context.packageName)
        )
    }

    /** Alarm with Purpose: after dismiss, open what the alarm was for. */
    private fun openTarget(context: Context, alarm: ClockAlarmEntity) {
        val route = routeForTarget(alarm.targetKind, alarm.targetId)
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(ClockScheduler.EXTRA_ROUTE, route)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        runCatching { context.startActivity(intent) }
    }

    companion object {
        fun routeForTarget(kind: String, targetId: Long): String = when {
            kind == AlarmTargetKind.TASK.name && targetId > 0 -> "task/$targetId"
            kind == AlarmTargetKind.HABIT.name -> "habits"
            kind == AlarmTargetKind.ROADMAP.name && targetId > 0 ->
                "roadmap/$targetId"
            else -> "clock"
        }
    }
}

/** Re-arm after boot / clock changes / app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ClockScheduler.rescheduleAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Ringing notifications. The alarm one is full-screen-intent to the
 * ring activity (the sanctioned wake path; on Android 14+ the user
 * may need to allow full-screen notifications for Blife — the Clock
 * screen says so). Without POST_NOTIFICATIONS nothing shows, which
 * the Clock screen also surfaces instead of failing silently.
 */
object ClockNotifications {

    const val ALARM_CHANNEL = "blife_alarms"
    const val TIMER_CHANNEL = "blife_timers"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
            ?: return
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val alarm = NotificationChannel(
            ALARM_CHANNEL,
            context.getString(R.string.clock_channel_alarm),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.clock_channel_alarm_desc)
            setSound(
                alarmSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            enableVibration(true)
            setBypassDnd(false)
        }
        val timer = NotificationChannel(
            TIMER_CHANNEL,
            context.getString(R.string.clock_channel_timer),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.clock_channel_timer_desc)
            setSound(
                alarmSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            enableVibration(true)
        }
        manager.createNotificationChannel(alarm)
        manager.createNotificationChannel(timer)
    }

    // The POST_NOTIFICATIONS check is inlined in each show* method
    // (same pattern as notifications/Notifications.kt): lint's
    // NotificationPermission check cannot see through a helper, and
    // a helper here is what failed the 0.69.2 lint job.

    private fun notificationId(kind: String, id: String): Int =
        ("clock-notif-$kind-$id").hashCode()

    fun cancel(context: Context, kind: String, id: String) {
        NotificationManagerCompat.from(context)
            .cancel(notificationId(kind, id))
    }

    fun showAlarmRinging(context: Context, alarm: ClockAlarmEntity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannels(context)
        val ringIntent = Intent(context, AlarmRingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ClockScheduler.EXTRA_ID, alarm.id)
        }
        val fullScreen = PendingIntent.getActivity(
            context, ("ring-${alarm.id}").hashCode(), ringIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = alarm.label.ifBlank {
            context.getString(R.string.clock_alarm_ringing)
        }
        val body = listOf(alarm.purpose, alarm.targetTitle)
            .filter { it.isNotBlank() }.joinToString(" — ")
            .ifBlank { context.getString(R.string.clock_alarm_ringing) }
        val canSnooze = SnoozeRules.canSnooze(alarm.toSpec(), alarm.snoozesUsed)
        val builder = NotificationCompat.Builder(context, ALARM_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)
            .addAction(
                0, context.getString(R.string.clock_dismiss),
                ClockScheduler.actionIntent(
                    context, ClockScheduler.KIND_ALARM, alarm.id,
                    ClockScheduler.ACTION_DISMISS
                )
            )
        if (canSnooze) {
            builder.addAction(
                0,
                context.getString(
                    R.string.clock_snooze_minutes, alarm.snoozeMinutes
                ),
                ClockScheduler.actionIntent(
                    context, ClockScheduler.KIND_ALARM, alarm.id,
                    ClockScheduler.ACTION_SNOOZE
                )
            )
        }
        NotificationManagerCompat.from(context)
            .notify(notificationId(ClockScheduler.KIND_ALARM, alarm.id), builder.build())
    }

    fun showTimerDone(context: Context, id: String, label: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context, ("timer-open-$id").hashCode(),
            Intent(context, MainActivity::class.java).apply {
                putExtra(ClockScheduler.EXTRA_ROUTE, "clock")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = label.ifBlank { context.getString(R.string.clock_timer_done) }
        val notification = NotificationCompat.Builder(context, TIMER_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.clock_timer_done))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(
                0, context.getString(R.string.clock_dismiss),
                ClockScheduler.actionIntent(
                    context, ClockScheduler.KIND_TIMER, id,
                    ClockScheduler.ACTION_DISMISS
                )
            )
            .build()
        NotificationManagerCompat.from(context)
            .notify(notificationId(ClockScheduler.KIND_TIMER, id), notification)
    }
}
