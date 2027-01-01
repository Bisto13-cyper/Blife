package com.blife_os.bisto.data.repository

import android.content.Context
import com.blife_os.bisto.clock.ClockScheduler
import com.blife_os.bisto.core.engines.clock.AlarmMath
import com.blife_os.bisto.core.engines.clock.AlarmSpec
import com.blife_os.bisto.core.engines.clock.AlarmTargetKind
import com.blife_os.bisto.core.engines.clock.RepeatMask
import com.blife_os.bisto.core.engines.clock.TimerMath
import com.blife_os.bisto.core.engines.clock.TimerSpec
import com.blife_os.bisto.core.engines.clock.TimerState
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.ClockAlarmEntity
import com.blife_os.bisto.data.entity.ClockTimerEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

/** The next alarm to ring, for Main/Dashboard/Orbit/Room ("everywhere"). */
data class NextAlarm(
    val alarmId: String,
    val label: String,
    val at: LocalDateTime,
    val snoozed: Boolean = false
)

/** A pickable purpose target (task/habit/roadmap) for the alarm editor. */
data class AlarmTargetOption(
    val kind: AlarmTargetKind,
    val id: Long,
    val title: String
)

/**
 * Clock use cases (G11): every write persists first, then re-arms
 * the scheduler, so the database is always the truth and
 * AlarmManager is only its projection. Restoring a backup or
 * rebooting therefore only needs [rescheduleAll].
 */
class ClockRepository(
    private val db: BlifeDatabase,
    private val appContext: Context
) {
    private val dao get() = db.clockDao()

    fun observeAlarms(): Flow<List<ClockAlarmEntity>> = dao.observeAlarms()

    fun observeTimers(): Flow<List<ClockTimerEntity>> = dao.observeTimers()

    /**
     * Next alarm everywhere: soonest enabled occurrence, counting a
     * live snooze as the next ring. Recomputed on every alarm change;
     * screens also tick, so a passed minute never lingers.
     */
    fun observeNextAlarm(): Flow<NextAlarm?> =
        dao.observeEnabledAlarms().map { alarms -> nextAlarmOf(alarms) }

    suspend fun nextAlarmOnce(): NextAlarm? =
        nextAlarmOf(dao.listAlarms().filter { it.enabled })

    private fun nextAlarmOf(alarms: List<ClockAlarmEntity>): NextAlarm? {
        val now = LocalDateTime.now()
        val nowMs = System.currentTimeMillis()
        val snoozed = alarms
            .filter { it.snoozedUntil > nowMs }
            .minByOrNull { it.snoozedUntil }
        val regular = AlarmMath.nextAlarm(alarms.map { it.toSpec() }, now)
        val snoozeAt = snoozed?.let {
            LocalDateTime.ofInstant(Instant.ofEpochMilli(it.snoozedUntil), ZoneId.systemDefault())
        }
        return when {
            snoozed != null && snoozeAt != null &&
                (regular == null || snoozeAt.isBefore(regular.second)) ->
                NextAlarm(snoozed.id, snoozed.label, snoozeAt, snoozed = true)
            regular != null -> NextAlarm(
                regular.first.id, regular.first.label, regular.second
            )
            else -> null
        }
    }

    suspend fun saveAlarm(alarm: ClockAlarmEntity): ClockAlarmEntity {
        val now = System.currentTimeMillis()
        val stamped = alarm.copy(
            createdAt = if (alarm.createdAt == 0L) now else alarm.createdAt,
            updatedAt = now
        )
        dao.upsertAlarm(stamped)
        ClockScheduler.armAlarm(appContext, stamped)
        // Next alarm changed: widgets + lock glance follow (G13).
        com.blife_os.bisto.external.ExternalSurfacesManager
            .refreshAsync(appContext)
        return dao.alarmById(stamped.id) ?: stamped
    }

    suspend fun setAlarmEnabled(id: String, enabled: Boolean) {
        val alarm = dao.alarmById(id) ?: return
        saveAlarm(
            alarm.copy(
                enabled = enabled,
                snoozesUsed = 0,
                snoozedUntil = if (enabled) alarm.snoozedUntil else 0L
            )
        )
        if (!enabled) ClockScheduler.cancelAlarm(appContext, id)
    }

    suspend fun deleteAlarm(id: String) {
        ClockScheduler.cancelAlarm(appContext, id)
        dao.deleteAlarm(id)
        com.blife_os.bisto.external.ExternalSurfacesManager
            .refreshAsync(appContext)
    }

    suspend fun saveTimer(timer: ClockTimerEntity): ClockTimerEntity {
        val now = System.currentTimeMillis()
        val stamped = timer.copy(
            createdAt = if (timer.createdAt == 0L) now else timer.createdAt,
            updatedAt = now
        )
        dao.upsertTimer(stamped)
        ClockScheduler.armTimer(appContext, stamped)
        return stamped
    }

    suspend fun startTimer(id: String) {
        val timer = dao.timerById(id) ?: return
        val spec = TimerMath.start(timer.toSpec(), System.currentTimeMillis())
        saveTimer(timer.withSpec(spec))
    }

    suspend fun pauseTimer(id: String) {
        val timer = dao.timerById(id) ?: return
        val spec = TimerMath.pause(timer.toSpec(), System.currentTimeMillis())
        ClockScheduler.cancelTimer(appContext, id)
        saveTimer(timer.withSpec(spec))
    }

    suspend fun resumeTimer(id: String) {
        val timer = dao.timerById(id) ?: return
        val spec = TimerMath.resume(timer.toSpec(), System.currentTimeMillis())
        saveTimer(timer.withSpec(spec))
    }

    suspend fun cancelTimer(id: String) {
        val timer = dao.timerById(id) ?: return
        ClockScheduler.cancelTimer(appContext, id)
        saveTimer(timer.withSpec(TimerMath.cancel(timer.toSpec())))
    }

    suspend fun deleteTimer(id: String) {
        ClockScheduler.cancelTimer(appContext, id)
        dao.deleteTimer(id)
    }

    /** Purpose picker sources, straight from the owning DAOs. */
    suspend fun targetOptions(kind: AlarmTargetKind): List<AlarmTargetOption> =
        when (kind) {
            AlarmTargetKind.TASK -> db.taskDao().listAll()
                .sortedByDescending { it.date }
                .take(50)
                .map { AlarmTargetOption(kind, it.id, it.title) }
            AlarmTargetKind.HABIT -> db.habitDao().activeHabits()
                .map { AlarmTargetOption(kind, it.id, it.title) }
            AlarmTargetKind.ROADMAP -> db.roadmapDao().listAll()
                .map { AlarmTargetOption(kind, it.id, it.name) }
            AlarmTargetKind.NONE -> emptyList()
        }

    /** Re-arm everything from the database (boot, restore, app start). */
    suspend fun rescheduleAll() = ClockScheduler.rescheduleAll(appContext)

    companion object {
        fun newId(): String = UUID.randomUUID().toString()
    }
}

fun ClockAlarmEntity.toSpec(): AlarmSpec = AlarmSpec(
    id = id, hour = hour, minute = minute,
    repeatDays = RepeatMask.decode(repeatMask),
    enabled = enabled, label = label, purpose = purpose,
    targetKind = runCatching { AlarmTargetKind.valueOf(targetKind) }
        .getOrDefault(AlarmTargetKind.NONE),
    targetId = targetId,
    snoozeMinutes = snoozeMinutes, snoozeMax = snoozeMax,
    gentleWake = gentleWake, vibrate = vibrate
)

fun ClockAlarmEntity.withSpec(spec: AlarmSpec): ClockAlarmEntity = copy(
    hour = spec.hour, minute = spec.minute, label = spec.label,
    purpose = spec.purpose, repeatMask = RepeatMask.encode(spec.repeatDays),
    enabled = spec.enabled, targetKind = spec.targetKind.name,
    targetId = spec.targetId, snoozeMinutes = spec.snoozeMinutes,
    snoozeMax = spec.snoozeMax, gentleWake = spec.gentleWake,
    vibrate = spec.vibrate
)

fun ClockTimerEntity.toSpec(): TimerSpec = TimerSpec(
    id = id, label = label, durationMs = durationMs,
    state = runCatching { TimerState.valueOf(state) }
        .getOrDefault(TimerState.IDLE),
    endAtMs = endAtMs, remainingMs = remainingMs
)

fun ClockTimerEntity.withSpec(spec: TimerSpec): ClockTimerEntity = copy(
    label = spec.label, durationMs = spec.durationMs,
    state = spec.state.name, endAtMs = spec.endAtMs,
    remainingMs = spec.remainingMs
)
