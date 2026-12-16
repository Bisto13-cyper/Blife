package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.SleepNight
import com.blife_os.bisto.core.SleepStats
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.SleepLogEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * One tap to say you are going to sleep, one tap to say you woke up. Both are the same row: the
 * sleep time is written first with no wake time, and the wake tap fills it in.
 */
class SleepRepository(private val db: BlifeDatabase) {

    private val logs = db.sleepLogDao()

    fun observeRecent(days: Int = 30, today: LocalDate = LocalDate.now()): Flow<List<SleepLogEntity>> =
        logs.observeBetween(today.minusDays(days.toLong()), today.plusDays(1))

    suspend fun openNight(): SleepLogEntity? = logs.latest()?.takeIf { it.wakeAt == null }

    suspend fun latest(): SleepLogEntity? = logs.latest()

    suspend fun startSleep(nowMillis: Long = System.currentTimeMillis()): Long = db.withTransaction {
        logs.latest()?.takeIf { it.wakeAt == null }?.let { return@withTransaction it.id }
        logs.insert(
            SleepLogEntity(
                sleepAt = nowMillis,
                wakeAt = null,
                date = LocalDate.now()
            )
        )
    }

    suspend fun wakeUp(nowMillis: Long = System.currentTimeMillis()): Boolean = db.withTransaction {
        val open = logs.latest()?.takeIf { it.wakeAt == null } ?: return@withTransaction false
        val night = SleepStats.nightFor(open.sleepAt, nowMillis)
        logs.update(open.copy(wakeAt = nowMillis, date = night.date))
        true
    }

    suspend fun correct(id: Long, sleepAt: Long, wakeAt: Long?, note: String) = db.withTransaction {
        val existing = logs.latest()?.takeIf { it.id == id } ?: return@withTransaction
        val night = SleepStats.nightFor(sleepAt, wakeAt)
        logs.update(existing.copy(sleepAt = sleepAt, wakeAt = wakeAt, note = note, date = night.date))
    }

    suspend fun delete(log: SleepLogEntity) = logs.delete(log)

    fun nights(rows: List<SleepLogEntity>): List<SleepNight> = rows.map {
        SleepNight(date = it.date, sleepAt = it.sleepAt, wakeAt = it.wakeAt)
    }
}
