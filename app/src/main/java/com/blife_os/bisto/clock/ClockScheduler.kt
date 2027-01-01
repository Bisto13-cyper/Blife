package com.blife_os.bisto.clock

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.blife_os.bisto.MainActivity
import com.blife_os.bisto.core.engines.clock.AlarmMath
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.ClockAlarmEntity
import com.blife_os.bisto.data.entity.ClockTimerEntity
import com.blife_os.bisto.data.repository.toSpec
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * AlarmManager projection of the clock tables (G11). The database is
 * the truth; this object only arms/cancels triggers from it, so
 * boot, restore and app start all converge on [rescheduleAll].
 *
 * Exactness is honest: with SCHEDULE_EXACT_ALARM granted, alarms use
 * setAlarmClock (the system alarm path, exempt from Doze) and timers
 * setExactAndAllowWhileIdle. Without it, both fall back to inexact
 * setAndAllowWhileIdle and the Clock screen explains and links to
 * the system setting — never a silent promise of exactness.
 * Offline only; no network permission is involved anywhere here.
 */
object ClockScheduler {

    const val EXTRA_KIND = "clock_kind"
    const val EXTRA_ID = "clock_id"
    const val EXTRA_ACTION = "clock_action"
    const val EXTRA_OPEN_TARGET = "clock_open_target"
    const val EXTRA_ROUTE = "open_route"

    const val KIND_ALARM = "alarm"
    const val KIND_TIMER = "timer"
    const val ACTION_RING = "ring"
    const val ACTION_DISMISS = "dismiss"
    const val ACTION_SNOOZE = "snooze"

    /** Broadcast the ring activity listens for to stop itself. */
    const val ACTION_STOP_RING = "com.blife_os.bisto.clock.STOP_RING"

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(AlarmManager::class.java)
        return manager?.canScheduleExactAlarms() == true
    }

    /**
     * System screen where the user grants exact-alarm permission.
     * ACTION_REQUEST_SCHEDULE_EXACT_ALARM exists only on API 31+;
     * below that exact alarms need no grant, so fall back to the
     * app-details screen instead of an unresolvable intent.
     */
    fun exactAlarmSettingsIntent(context: Context): Intent {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
        } else {
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS
        }
        return Intent(action, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun requestCode(kind: String, id: String): Int =
        ("clock-$kind-$id").hashCode()

    private fun ringIntent(context: Context, kind: String, id: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.blife_os.bisto.clock.RING.$kind.$id"
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_ACTION, ACTION_RING)
        }
        return PendingIntent.getBroadcast(
            context, requestCode(kind, id), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Intent other components use for notification dismiss/snooze. */
    fun actionIntent(
        context: Context,
        kind: String,
        id: String,
        action: String,
        openTarget: Boolean = true
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            this.action = "com.blife_os.bisto.clock.$action.$kind.$id"
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_ACTION, action)
            putExtra(EXTRA_OPEN_TARGET, openTarget)
        }
        return PendingIntent.getBroadcast(
            context, requestCode("$kind-$action", id), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun showIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_ROUTE, "clock")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, requestCode("show", "clock"), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Arm one alarm from its row: a live snooze wins, else the next
     * occurrence. Disabled alarms are cancelled. The armed moment is
     * written back as nextTriggerAt for display/audit.
     */
    suspend fun armAlarm(context: Context, alarm: ClockAlarmEntity) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = ringIntent(context, KIND_ALARM, alarm.id)
        if (!alarm.enabled) {
            manager.cancel(pending)
            writeTrigger(context, alarm, 0L)
            return
        }
        val nowMs = System.currentTimeMillis()
        val triggerMs = when {
            alarm.snoozedUntil > nowMs -> alarm.snoozedUntil
            else -> AlarmMath.nextOccurrence(alarm.toSpec(), LocalDateTime.now())
                ?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
        }
        if (triggerMs == null) {
            manager.cancel(pending)
            writeTrigger(context, alarm, 0L)
            return
        }
        // canScheduleExactAlarms() is checked inline, not via the
        // canScheduleExact() helper: lint's exact-alarm permission
        // check cannot see through a helper (0.69.2 lint failure).
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        ) {
            manager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerMs, showIntent(context)),
                pending
            )
        } else {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, triggerMs, pending
            )
        }
        writeTrigger(context, alarm, triggerMs)
    }

    private suspend fun writeTrigger(
        context: Context,
        alarm: ClockAlarmEntity,
        triggerMs: Long
    ) {
        if (alarm.nextTriggerAt == triggerMs) return
        runCatching {
            BlifeDatabase.get(context).clockDao()
                .updateAlarm(alarm.copy(nextTriggerAt = triggerMs))
        }
    }

    fun cancelAlarm(context: Context, id: String) {
        context.getSystemService(AlarmManager::class.java)
            ?.cancel(ringIntent(context, KIND_ALARM, id))
    }

    /** Arm a running timer; a past end fires immediately (never lost). */
    fun armTimer(context: Context, timer: ClockTimerEntity) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = ringIntent(context, KIND_TIMER, timer.id)
        if (timer.state != "RUNNING") {
            manager.cancel(pending)
            return
        }
        val triggerMs = maxOf(timer.endAtMs, System.currentTimeMillis() + 500)
        // Inline canScheduleExactAlarms() check, as in armAlarm:
        // lint cannot trace the permission through a helper.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        ) {
            manager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, triggerMs, pending
            )
        } else {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, triggerMs, pending
            )
        }
    }

    fun cancelTimer(context: Context, id: String) {
        context.getSystemService(AlarmManager::class.java)
            ?.cancel(ringIntent(context, KIND_TIMER, id))
    }

    /**
     * Re-arm everything from the database. Called on boot, time or
     * timezone change, app update, app start and after backup
     * restore. Orphan triggers from replaced tables no-op in the
     * receiver because their row is gone.
     */
    suspend fun rescheduleAll(context: Context) {
        val dao = BlifeDatabase.get(context).clockDao()
        dao.listAlarms().forEach { armAlarm(context, it) }
        dao.listTimers().forEach { armTimer(context, it) }
        // Boot/restore/start: external surfaces show the new truth.
        com.blife_os.bisto.external.ExternalSurfacesManager
            .refreshAsync(context)
    }
}
