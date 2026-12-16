package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "sleep_logs", indices = [Index("date")])
data class SleepLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sleepAt: Long,
    val wakeAt: Long? = null,
    val date: LocalDate,
    val note: String = ""
)

@Entity(tableName = "expenses", indices = [Index("date"), Index("potId")])
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amountMinor: Long,
    val currency: String = "EGP",
    val potId: Long? = null,
    val category: String = "",
    val note: String = "",
    val date: LocalDate
)

@Entity(tableName = "pots", indices = [Index("month")])
data class PotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val percent: Double = 0.0,
    val month: String,
    val sortOrder: Int = 0
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val month: String,
    val totalMinor: Long = 0L,
    val currency: String = "EGP"
)

/** A tracked work session. Cycles and repeats live on the rule that produced the task. */
@Entity(tableName = "time_entries", indices = [Index("taskId"), Index("projectId"), Index("date")])
data class TimeEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskId: Long? = null,
    val projectId: Long? = null,
    val label: String = "",
    val startedAt: Long,
    val endedAt: Long? = null,
    val date: LocalDate,
    val note: String = ""
)

@Entity(tableName = "achievements", indices = [Index("date")])
data class AchievementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val note: String = "",
    val category: String = "",
    val date: LocalDate,
    /** What earned it: "project" or "task", with its id. Optional. */
    val sourceType: String? = null,
    val sourceId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Table only in this phase. The vault screen stays disabled until the encryption layer
 * (Android Keystore + AES-GCM) ships, and the secret column holds ciphertext, never plain text.
 */
@Entity(tableName = "vault_entries")
data class VaultEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val username: String = "",
    val url: String = "",
    val category: String = "",
    val notesCipher: ByteArray? = null,
    val secretCipher: ByteArray? = null,
    val iv: ByteArray? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = id.hashCode()
}
