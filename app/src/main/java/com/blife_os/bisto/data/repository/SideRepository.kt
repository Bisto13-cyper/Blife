package com.blife_os.bisto.data.repository

import com.blife_os.bisto.core.DebtDirection
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.DebtEntity
import com.blife_os.bisto.data.entity.ImportantCardEntity
import com.blife_os.bisto.core.Progress
import com.blife_os.bisto.data.entity.MemCardEntity
import com.blife_os.bisto.data.entity.MemGroupEntity
import com.blife_os.bisto.data.entity.RankGroupEntity
import com.blife_os.bisto.data.entity.RankRowEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Everything the side bar's own rooms keep: memorisation, rankings, important pages and debts. */
class SideRepository(private val db: BlifeDatabase) {

    // --- memorisation ---

    fun observeMemGroups(): Flow<List<MemGroupEntity>> = db.memGroupDao().observeAll()
    fun observeMemCards(): Flow<List<MemCardEntity>> = db.memCardDao().observeAll()

    suspend fun addMemGroup(name: String): Long {
        if (name.isBlank()) return 0L
        val position = db.memGroupDao().listAll().size
        return db.memGroupDao().insert(MemGroupEntity(name = name.trim(), position = position))
    }

    suspend fun updateMemGroup(group: MemGroupEntity) =
        db.memGroupDao().update(group.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteMemGroup(group: MemGroupEntity) {
        db.memCardDao().deleteForGroup(group.id)
        db.memGroupDao().delete(group)
    }

    suspend fun addMemCard(groupId: Long, title: String, required: Double, done: Double): Long {
        if (title.isBlank()) return 0L
        val position = db.memCardDao().forGroup(groupId).size
        // A completed amount can never be more than what was asked for, whichever screen wrote it.
        return db.memCardDao().insert(
            MemCardEntity(
                groupId = groupId,
                title = title.trim(),
                required = required,
                done = Progress.clampDone(required, done),
                position = position
            )
        )
    }

    suspend fun updateMemCard(card: MemCardEntity) =
        db.memCardDao().update(
            card.copy(
                done = Progress.clampDone(card.required, card.done),
                updatedAt = System.currentTimeMillis()
            )
        )

    suspend fun deleteMemCard(card: MemCardEntity) = db.memCardDao().delete(card)

    // --- ranking ---

    fun observeRankGroups(): Flow<List<RankGroupEntity>> = db.rankGroupDao().observeAll()
    fun observeRankRows(): Flow<List<RankRowEntity>> = db.rankRowDao().observeAll()

    suspend fun addRankGroup(name: String): Long {
        if (name.isBlank()) return 0L
        val position = db.rankGroupDao().listAll().size
        return db.rankGroupDao().insert(RankGroupEntity(name = name.trim(), position = position))
    }

    suspend fun deleteRankGroup(group: RankGroupEntity) {
        db.rankRowDao().deleteForGroup(group.id)
        db.rankGroupDao().delete(group)
    }

    suspend fun addRankRow(groupId: Long, title: String, score: Double): Long {
        if (title.isBlank()) return 0L
        val position = db.rankRowDao().forGroup(groupId).size
        return db.rankRowDao().insert(RankRowEntity(groupId = groupId, title = title.trim(), score = score, position = position))
    }

    suspend fun updateRankRow(row: RankRowEntity) = db.rankRowDao().update(row)

    suspend fun deleteRankRow(row: RankRowEntity) = db.rankRowDao().delete(row)

    // --- important ---

    fun observeImportant(): Flow<List<ImportantCardEntity>> = db.importantCardDao().observeAll()

    suspend fun addImportant(title: String, body: String, weight: Double): Long {
        if (title.isBlank()) return 0L
        return db.importantCardDao().insert(ImportantCardEntity(title = title.trim(), body = body, weight = weight))
    }

    suspend fun updateImportant(card: ImportantCardEntity) =
        db.importantCardDao().update(card.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteImportant(card: ImportantCardEntity) = db.importantCardDao().delete(card)

    // --- debts ---

    fun observeDebts(): Flow<List<DebtEntity>> = db.debtDao().observeAll()

    fun observePeople() = db.personDao().observeAll()

    suspend fun addDebt(
        personId: Long?,
        personName: String,
        amountMinor: Long,
        direction: DebtDirection,
        note: String,
        date: LocalDate = LocalDate.now()
    ): Long {
        if (personName.isBlank()) return 0L
        return db.debtDao().insert(
            DebtEntity(
                personId = personId,
                personName = personName.trim(),
                amountMinor = amountMinor,
                direction = direction.name,
                note = note.trim(),
                date = date
            )
        )
    }

    suspend fun updateDebt(debt: DebtEntity) = db.debtDao().update(debt)

    suspend fun deleteDebt(debt: DebtEntity) = db.debtDao().delete(debt)
}
