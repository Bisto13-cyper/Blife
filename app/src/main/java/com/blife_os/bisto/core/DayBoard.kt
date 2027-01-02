package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.entity.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * What today's page is made of, as plain lists: the tasks he marked as featured, and the
 * appointments that fall on this day, in the order they happen. Pure, so the board can be tested
 * without a screen.
 */
object DayBoard {

    /** The starred tasks that are still open: they stay at the top of the day. */
    fun featured(tasks: List<TaskEntity>): List<TaskEntity> =
        tasks.filter { it.pinned && it.status != TaskStatus.DONE }

    /** Everything with a time on it today, earliest first. */
    fun appointments(
        tasks: List<TaskEntity>,
        date: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<TaskEntity> = tasks
        .filter { task ->
            val at = task.reminderAt ?: return@filter false
            Instant.ofEpochMilli(at).atZone(zone).toLocalDate() == date
        }
        .sortedBy { it.reminderAt }

    /** The time an appointment is at, or null when it has none. */
    fun timeOf(task: TaskEntity, zone: ZoneId = ZoneId.systemDefault()): String? {
        val at = task.reminderAt ?: return null
        val local = Instant.ofEpochMilli(at).atZone(zone).toLocalTime()
        val hour = local.hour.toString().padStart(2, '0')
        val minute = local.minute.toString().padStart(2, '0')
        return "$hour:$minute"
    }
}
