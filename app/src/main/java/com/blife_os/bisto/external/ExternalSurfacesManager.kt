package com.blife_os.bisto.external

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.MainActivity
import com.blife_os.bisto.R
import com.blife_os.bisto.clock.ClockScheduler
import com.blife_os.bisto.core.engines.external.LockGlance
import com.blife_os.bisto.core.engines.external.WidgetContentBuilder
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.data.repository.ClockRepository
import com.blife_os.bisto.ui.shell.BlifeSectionRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * G13 Android half: home widgets, share target switch, dynamic
 * shortcuts and the lock-screen glance notification. Every surface
 * is local, permission-honest and really disable-able from
 * Settings → Surfaces. Decisions about what may be shown live in
 * core/engines/external; this object only renders them.
 */
object ExternalSurfacesManager {

    private const val GLANCE_CHANNEL = "blife_glance"
    private const val GLANCE_ID = 0xB11FE
    private const val WIDGET_PREFS = "blife_widgets"

    @Volatile
    private var lastRefreshMs: Long = 0L

    /**
     * Refresh widgets + glance after an alarm change, app start,
     * boot or a settings change. Debounced: rescheduling twenty
     * alarms must not mean twenty widget redraws.
     */
    fun refreshAsync(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastRefreshMs < 1_500L) return
        lastRefreshMs = now
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { refresh(appContext) }
        }
    }

    suspend fun refresh(context: Context) {
        val prefs = preferences(context)
        val settings = prefs.surfaceSettings.value
        val db = BlifeDatabase.get(context)
        val nextAlarm = runCatching {
            ClockRepository(db, context).nextAlarmOnce()
        }.getOrNull()
        val use24Hour = prefs.clockSettings.value.use24Hour
        val alarmTime = nextAlarm?.let {
            WidgetContentBuilder.formatTime(it.at.hour, it.at.minute, use24Hour)
        }
        val oneThingTitle = prefs.oneThing.value?.taskId?.let { taskId ->
            runCatching { db.taskDao().byId(taskId)?.title }.getOrNull()
        }

        updateWidgets(
            context = context,
            enabled = settings.widgetsEnabled,
            alarmTime = alarmTime,
            alarmLabel = nextAlarm?.label,
            oneThingTitle = oneThingTitle,
            db = db
        )
        updateGlance(
            context = context,
            enabled = settings.lockGlanceEnabled,
            alarmTime = alarmTime
        )
    }

    private fun preferences(context: Context): Preferences =
        (context.applicationContext as? BlifeApplication)?.preferences
            ?: Preferences(context)

    // ---------- widgets ----------

    private suspend fun updateWidgets(
        context: Context,
        enabled: Boolean,
        alarmTime: String?,
        alarmLabel: String?,
        oneThingTitle: String?,
        db: BlifeDatabase
    ) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val widgetPrefs = context.getSharedPreferences(
            WIDGET_PREFS, Context.MODE_PRIVATE
        )

        val alarmIds = manager.getAppWidgetIds(
            ComponentName(context, NextAlarmWidgetProvider::class.java)
        )
        alarmIds.forEach { id ->
            val content = WidgetContentBuilder.nextAlarmWidget(
                enabled = enabled,
                alarmTime = alarmTime,
                alarmLabel = alarmLabel,
                oneThingTitle = oneThingTitle,
                showOneThing = widgetPrefs.getBoolean("one_thing_$id", true),
                noAlarmText = context.getString(R.string.widget_no_alarm),
                disabledText = context.getString(R.string.widget_disabled)
            )
            val views = RemoteViews(context.packageName, R.layout.widget_next_alarm)
            views.setTextViewText(R.id.widget_headline, content.headline)
            views.setTextViewText(R.id.widget_subline, content.subline)
            views.setOnClickPendingIntent(
                R.id.widget_root, openRouteIntent(context, "clock", id)
            )
            manager.updateAppWidget(id, views)
        }

        val roomIds = manager.getAppWidgetIds(
            ComponentName(context, RoomGlanceWidgetProvider::class.java)
        )
        if (roomIds.isNotEmpty()) {
            val workspaces = runCatching { db.mainDao().listWorkspaces() }
                .getOrDefault(emptyList())
            // The House replaced the Room: a page stored before the
            // rename still says "ROOM", a page saved after says "HOUSE".
            val room = workspaces.firstOrNull {
                it.mode == "HOUSE" || it.mode == "ROOM"
            }
                ?: workspaces.firstOrNull()
            val count = room?.let {
                runCatching { db.mainDao().listPlacements(it.id).size }
                    .getOrDefault(0)
            } ?: 0
            roomIds.forEach { id ->
                val content = WidgetContentBuilder.roomGlanceWidget(
                    enabled = enabled,
                    roomName = room?.name,
                    placementCount = count,
                    nextAlarmTime = alarmTime?.let {
                        context.getString(R.string.widget_next_alarm_at, it)
                    },
                    emptyText = context.getString(R.string.widget_room_empty),
                    disabledText = context.getString(R.string.widget_disabled),
                    itemsText = { n ->
                        context.resources.getQuantityString(
                            R.plurals.widget_room_items, n, n
                        )
                    }
                )
                val views = RemoteViews(
                    context.packageName, R.layout.widget_room_glance
                )
                views.setTextViewText(R.id.widget_headline, content.headline)
                views.setTextViewText(R.id.widget_subline, content.subline)
                views.setOnClickPendingIntent(
                    R.id.widget_root, openRouteIntent(context, "home", id)
                )
                manager.updateAppWidget(id, views)
            }
        }
    }

    private fun openRouteIntent(
        context: Context,
        route: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(ClockScheduler.EXTRA_ROUTE, route)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // ---------- lock-screen glance ----------

    private fun updateGlance(context: Context, enabled: Boolean, alarmTime: String?) {
        val manager = NotificationManagerCompat.from(context)
        // Inlined POST_NOTIFICATIONS check (same pattern as
        // notifications/Notifications.kt): lint cannot trace the
        // permission through LockGlance.decide, and that failed the
        // 0.69.2 lint job. Semantics unchanged: no permission means
        // no glance, and any shown glance is cancelled.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                manager.cancel(GLANCE_ID)
                return
            }
        }
        val decision = LockGlance.decide(
            enabled, notificationsGranted = true, alarmTime
        )
        if (!decision.show) {
            manager.cancel(GLANCE_ID)
            return
        }
        ensureGlanceChannel(context)
        // Time only. No label, no purpose, no task — by construction
        // in LockGlance.decide, not by remembering to omit fields.
        val notification = NotificationCompat.Builder(context, GLANCE_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(
                context.getString(
                    R.string.glance_next_alarm, decision.timeText
                )
            )
            .setContentText(context.getString(R.string.glance_body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openRouteIntent(context, "clock", GLANCE_ID))
            .build()
        runCatching { manager.notify(GLANCE_ID, notification) }
    }

    private fun ensureGlanceChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            GLANCE_CHANNEL,
            context.getString(R.string.glance_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.glance_channel_desc)
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java)
            ?.createNotificationChannel(channel)
    }

    // ---------- share target switch ----------

    /**
     * Really removes Blife from the system share sheet (component
     * disabled), rather than receiving shares and ignoring them.
     */
    fun applyShareTargetEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, ShareCaptureActivity::class.java),
                if (enabled) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                },
                PackageManager.DONT_KILL_APP
            )
        }
    }

    // ---------- dynamic shortcuts ----------

    /**
     * User-chosen sections as launcher shortcuts. Static shortcuts
     * (shortcuts.xml: Clock, Capture) are part of the installed app
     * and cannot be removed at runtime — settings says so plainly;
     * this switch controls the dynamic ones completely.
     */
    fun applyDynamicShortcuts(context: Context) {
        val prefs = preferences(context)
        val settings = prefs.surfaceSettings.value
        runCatching {
            ShortcutManagerCompat.removeAllDynamicShortcuts(context)
            if (!settings.dynamicShortcutsEnabled) return
            val known = BlifeSectionRegistry.all().associateBy { it.id }
            settings.sanitised(known.keys).shortcutSectionIds
                .forEach { sectionId ->
                    val def = known[sectionId] ?: return@forEach
                    val intent = Intent(context, MainActivity::class.java)
                        .apply {
                            action = Intent.ACTION_VIEW
                            putExtra(ClockScheduler.EXTRA_ROUTE, def.route)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                    val shortcut = ShortcutInfoCompat.Builder(
                        context, "section-$sectionId"
                    )
                        .setShortLabel(def.titleEn)
                        .setLongLabel(def.titleEn)
                        .setIcon(
                            IconCompat.createWithResource(
                                context, R.drawable.ic_shortcut
                            )
                        )
                        .setIntent(intent)
                        .build()
                    ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
                }
        }
    }

    /** Apply every surface switch at once (settings change, app start). */
    fun applyAll(context: Context) {
        val settings = preferences(context).surfaceSettings.value
        applyShareTargetEnabled(context, settings.shareTargetEnabled)
        applyDynamicShortcuts(context)
        refreshAsync(context)
    }
}
