package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.CycleDay
import com.blife_os.bisto.core.CycleToday
import com.blife_os.bisto.core.TimeAggregator
import com.blife_os.bisto.core.TimeSession
import com.blife_os.bisto.core.model.CycleState
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.TimeEntryEntity
import com.blife_os.bisto.data.toSpec
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Time tracking. The open session lives in the database, not in memory, so killing the app or a
 * reboot does not lose the timer: the row is still open and the next open picks it up and keeps
 * counting from its real start time.
 */
class TimeRepository(private val db: BlifeDatabase) {

    private val entries = db.timeEntryDao()
    private val rules = db.recurrenceRuleDao()
    private val cycles = db.cycleStateDao()

    fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<TimeEntryEntity>> =
        entries.observeBetween(from, to)

    fun observeRunning(): Flow<TimeEntryEntity?> = entries.observeRunning()

    suspend fun running(): TimeEntryEntity? = entries.running()

    /** Starting while something is already running stops it first, so two timers never overlap. */
    suspend fun start(label: String, projectId: Long? = null, taskId: Long? = null): Long = db.withTransaction {
        entries.running()?.let { open -> entries.stop(open.id, System.currentTimeMillis()) }
        entries.insert(
            TimeEntryEntity(
                taskId = taskId,
                projectId = projectId,
                label = label.trim(),
                startedAt = System.currentTimeMillis(),
                endedAt = null,
                date = LocalDate.now()
            )
        )
    }

    suspend fun stopRunning() {
        entries.running()?.let { entries.stop(it.id, System.currentTimeMillis()) }
    }

    suspend fun stop(id: Long) = entries.stop(id, System.currentTimeMillis())

    suspend fun delete(entry: TimeEntryEntity) = entries.delete(entry)

    suspend fun sessions(from: LocalDate, to: LocalDate): List<TimeSession> =
        entries.listBetween(from, to).map {
            TimeSession(
                id = it.id,
                startedAt = it.startedAt,
                endedAt = it.endedAt,
                projectId = it.projectId,
                taskId = it.taskId
            )
        }

    suspend fun minutesToday(today: LocalDate): Int =
        TimeAggregator.minutesOn(sessions(today, today), today)

    suspend fun projectTotals(from: LocalDate, to: LocalDate): Map<Long, Int> =
        TimeAggregator.perProject(sessions(from, to), System.currentTimeMillis())

    /** Which cycle step today is, from the first active cycle rule. */
    suspend fun cycleDay(today: LocalDate): Pair<String, CycleDay>? {
        val rule = rules.activeRules().firstOrNull { it.toSpec().isCycle } ?: return null
        val spec = rule.toSpec()
        val stored = cycles.byRule(rule.id)
        val state = CycleState(
            currentStepIndex = stored?.currentStepIndex ?: 0,
            startedAt = stored?.startedAt ?: rule.anchorDate ?: today
        )
        val day = CycleToday.describe(spec, state, today) ?: return null
        return rule.title to day
    }
}
