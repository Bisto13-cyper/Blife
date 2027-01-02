package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/** A group of things to memorise, with the cards inside it. */
@Entity(tableName = "mem_groups")
data class MemGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val note: String = "",
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * One thing to memorise: how much there is, and how much is in. Both are real numbers, because
 * "40 of 120 pages" is a normal way to talk about this and a whole number would lose it.
 */
@Entity(tableName = "mem_cards", indices = [Index("groupId")])
data class MemCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val title: String,
    val required: Double = 0.0,
    val done: Double = 0.0,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** A group of things being ranked, with the rows inside it. */
@Entity(tableName = "rank_groups")
data class RankGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val note: String = "",
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "rank_rows", indices = [Index("groupId")])
data class RankRowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val title: String,
    val score: Double = 0.0,
    val pros: String = "",
    val cons: String = "",
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/** A page or a thing worth keeping: a title, the thing itself, and how important it is. */
@Entity(tableName = "important_cards")
data class ImportantCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val body: String = "",
    val weight: Double = 50.0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** A debt, in one direction. [direction] is OWED_TO_ME or I_OWE. */
@Entity(tableName = "debts", indices = [Index("personId")])
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val personId: Long? = null,
    val personName: String,
    val amountMinor: Long = 0L,
    val currency: String = "EGP",
    val direction: String = "OWED_TO_ME",
    val note: String = "",
    val date: LocalDate,
    val settled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
