package com.blife_os.bisto.data.repository

import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.AchievementEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class AchievementsRepository(private val db: BlifeDatabase) {

    private val achievements = db.achievementDao()

    fun observeAll(): Flow<List<AchievementEntity>> = achievements.observeAll()

    suspend fun add(
        title: String,
        note: String,
        date: LocalDate,
        sourceType: String? = null,
        sourceId: Long? = null
    ): Long {
        if (title.isBlank()) return 0L
        return achievements.insert(
            AchievementEntity(
                title = title.trim(),
                note = note.trim(),
                date = date,
                sourceType = sourceType,
                sourceId = sourceId
            )
        )
    }

    suspend fun update(achievement: AchievementEntity) = achievements.update(achievement)

    suspend fun delete(achievement: AchievementEntity) = achievements.delete(achievement)
}
