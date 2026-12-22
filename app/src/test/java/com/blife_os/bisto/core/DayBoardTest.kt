package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.entity.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** What today's page is made of: featured tasks, and the day's appointments in order. */
class DayBoardTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 22)
    private val zone: ZoneId = ZoneId.of("Africa/Cairo")

    private fun task(
        id: Long,
        pinned: Boolean = false,
        status: TaskStatus = TaskStatus.TODO,
        at: LocalTime? = null,
        date: LocalDate = today
    ) = TaskEntity(
        id = id,
        title = "task $id",
        date = date,
        status = status,
        pinned = pinned,
        reminderAt = at?.let { date.atTime(it).atZone(zone).toInstant().toEpochMilli() }
    )

    @Test
    fun featuredAreTheStarredOnesStillOpen() {
        val tasks = listOf(
            task(1, pinned = true),
            task(2, pinned = false),
            task(3, pinned = true, status = TaskStatus.DONE)
        )
        assertEquals(listOf(1L), DayBoard.featured(tasks).map { it.id })
    }

    @Test
    fun appointmentsAreOnlyTodaysAndInOrder() {
        val tasks = listOf(
            task(1, at = LocalTime.of(17, 30)),
            task(2, at = LocalTime.of(9, 0)),
            task(3, at = LocalTime.of(11, 0), date = today.plusDays(1)),
            task(4)
        )
        assertEquals(listOf(2L, 1L), DayBoard.appointments(tasks, today, zone).map { it.id })
    }

    @Test
    fun aTaskWithoutATimeIsNotAnAppointment() {
        assertEquals(emptyList<TaskEntity>(), DayBoard.appointments(listOf(task(1)), today, zone))
        assertNull(DayBoard.timeOf(task(1), zone))
    }

    @Test
    fun theTimeIsShownTheWayAClockShowsIt() {
        assertEquals("09:05", DayBoard.timeOf(task(1, at = LocalTime.of(9, 5)), zone))
        assertEquals("17:30", DayBoard.timeOf(task(2, at = LocalTime.of(17, 30)), zone))
    }
}
