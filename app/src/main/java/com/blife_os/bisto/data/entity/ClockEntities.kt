package com.blife_os.bisto.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Clock tables (G11, schema 40). UUID string primary keys like the
 * Main Workspace tables: an alarm keeps its identity across backup
 * restore, and the scheduler's PendingIntent request code derives
 * from the id, so a restored alarm re-schedules onto the same slot
 * instead of duplicating. No foreign keys on purpose — backup
 * restore replaces tables in any order, and an alarm whose linked
 * task/habit/roadmap vanished must degrade to "no target", never
 * fail a restore. Backup v2 is generic over sqlite_master, so both
 * tables ride along automatically; after a restore the scheduler
 * re-arms everything (BackupRepository hook + app-start reschedule).
 */
@Entity(
    tableName = "clock_alarms",
    indices = [Index("enabled"), Index("nextTriggerAt")]
)
data class ClockAlarmEntity(
    @PrimaryKey val id: String,
    val hour: Int,
    val minute: Int,
    @ColumnInfo(defaultValue = "''") val label: String = "",
    /** Alarm with Purpose: the written reason, shown while ringing. */
    @ColumnInfo(defaultValue = "''") val purpose: String = "",
    /** RepeatMask bits (Mon=1 … Sun=64); 0 = one-shot. */
    @ColumnInfo(defaultValue = "0") val repeatMask: Int = 0,
    @ColumnInfo(defaultValue = "1") val enabled: Boolean = true,
    /** AlarmTargetKind name: NONE/TASK/HABIT/ROADMAP. */
    @ColumnInfo(defaultValue = "'NONE'") val targetKind: String = "NONE",
    @ColumnInfo(defaultValue = "0") val targetId: Long = 0L,
    /** Title snapshot so the ring screen never needs a join to speak. */
    @ColumnInfo(defaultValue = "''") val targetTitle: String = "",
    @ColumnInfo(defaultValue = "5") val snoozeMinutes: Int = 5,
    @ColumnInfo(defaultValue = "3") val snoozeMax: Int = 3,
    @ColumnInfo(defaultValue = "0") val snoozesUsed: Int = 0,
    /** Epoch millis a snooze rings again; 0 = not snoozing. */
    @ColumnInfo(defaultValue = "0") val snoozedUntil: Long = 0L,
    @ColumnInfo(defaultValue = "1") val gentleWake: Boolean = true,
    @ColumnInfo(defaultValue = "1") val vibrate: Boolean = true,
    /** Epoch millis of the armed trigger; 0 = not armed. Display/audit. */
    @ColumnInfo(defaultValue = "0") val nextTriggerAt: Long = 0L,
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0L,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0L
)

@Entity(
    tableName = "clock_timers",
    indices = [Index("state"), Index("position")]
)
data class ClockTimerEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(defaultValue = "''") val label: String = "",
    val durationMs: Long,
    /** TimerState name: IDLE/RUNNING/PAUSED/DONE. */
    @ColumnInfo(defaultValue = "'IDLE'") val state: String = "IDLE",
    /** Epoch millis a running timer ends; survives process death. */
    @ColumnInfo(defaultValue = "0") val endAtMs: Long = 0L,
    @ColumnInfo(defaultValue = "0") val remainingMs: Long = 0L,
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0L,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0L
)
