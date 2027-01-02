package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.ClockAlarmEntity
import com.blife_os.bisto.data.entity.ClockTimerEntity
import kotlinx.coroutines.flow.Flow

/** Clock persistence (G11). Rules live in ClockRepository/engine. */
@Dao
interface ClockDao {

    @Query("SELECT * FROM clock_alarms ORDER BY hour ASC, minute ASC, createdAt ASC")
    fun observeAlarms(): Flow<List<ClockAlarmEntity>>

    @Query("SELECT * FROM clock_alarms WHERE enabled = 1 ORDER BY hour ASC, minute ASC")
    fun observeEnabledAlarms(): Flow<List<ClockAlarmEntity>>

    @Query("SELECT * FROM clock_alarms ORDER BY hour ASC, minute ASC, createdAt ASC")
    suspend fun listAlarms(): List<ClockAlarmEntity>

    @Query("SELECT * FROM clock_alarms WHERE id = :id")
    suspend fun alarmById(id: String): ClockAlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlarm(alarm: ClockAlarmEntity)

    @Update
    suspend fun updateAlarm(alarm: ClockAlarmEntity)

    @Query("DELETE FROM clock_alarms WHERE id = :id")
    suspend fun deleteAlarm(id: String)

    @Query("SELECT * FROM clock_timers ORDER BY position ASC, createdAt ASC")
    fun observeTimers(): Flow<List<ClockTimerEntity>>

    @Query("SELECT * FROM clock_timers ORDER BY position ASC, createdAt ASC")
    suspend fun listTimers(): List<ClockTimerEntity>

    @Query("SELECT * FROM clock_timers WHERE id = :id")
    suspend fun timerById(id: String): ClockTimerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimer(timer: ClockTimerEntity)

    @Update
    suspend fun updateTimer(timer: ClockTimerEntity)

    @Query("DELETE FROM clock_timers WHERE id = :id")
    suspend fun deleteTimer(id: String)
}
