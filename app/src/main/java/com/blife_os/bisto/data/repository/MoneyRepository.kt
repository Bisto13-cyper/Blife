package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.BudgetMath
import com.blife_os.bisto.core.PotLine
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.BudgetEntity
import com.blife_os.bisto.data.entity.ExpenseEntity
import com.blife_os.bisto.data.entity.PotEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

data class MonthSummary(
    val month: String,
    val totalMinor: Long,
    val spentMinor: Long,
    val lines: List<PotLine>,
    val byCategory: List<Triple<String, Long, Int>>,
    val entries: List<ExpenseEntity> = emptyList()
) {
    val remainingMinor: Long get() = totalMinor - spentMinor
    val hasBudget: Boolean get() = totalMinor > 0
}

class MoneyRepository(private val db: BlifeDatabase) {

    private val expenses = db.expenseDao()
    private val pots = db.potDao()
    private val budgets = db.budgetDao()

    fun observeExpenses(month: YearMonth): Flow<List<ExpenseEntity>> =
        expenses.observeBetween(month.atDay(1), month.atEndOfMonth())

    fun observePots(month: String): Flow<List<PotEntity>> = pots.observeForMonth(month)

    fun observeBudget(month: String): Flow<BudgetEntity?> = budgets.observeMonth(month)

    suspend fun addExpense(
        amountMinor: Long,
        category: String,
        potId: Long?,
        note: String,
        date: LocalDate
    ): Long {
        if (amountMinor <= 0) return 0L
        return expenses.insert(
            ExpenseEntity(
                amountMinor = amountMinor,
                category = category.trim().ifEmpty { "Other" },
                potId = potId,
                note = note.trim(),
                date = date
            )
        )
    }

    suspend fun deleteExpense(expense: ExpenseEntity) = expenses.delete(expense)

    suspend fun setBudget(month: String, totalMinor: Long) =
        budgets.upsert(BudgetEntity(month = month, totalMinor = totalMinor))

    suspend fun setPot(name: String, percent: Double, month: String, existing: PotEntity? = null) =
        db.withTransaction {
            if (existing == null) {
                pots.insert(PotEntity(name = name.trim(), percent = percent, month = month))
            } else {
                pots.update(existing.copy(name = name.trim(), percent = percent))
            }
        }

    suspend fun deletePot(pot: PotEntity) = pots.delete(pot)

    /** Everything the expenses screen needs for one month, in one read. */
    suspend fun summary(month: YearMonth): MonthSummary {
        val key = month.toString()
        val rows = expenses.listBetween(month.atDay(1), month.atEndOfMonth())
        val potRows = pots.listForMonth(key)
        val total = budgets.byMonth(key)?.totalMinor ?: 0L

        val spentByPot = rows.mapNotNull { row -> row.potId?.let { it to row.amountMinor } }
            .groupBy({ it.first }, { it.second })
            .mapValues { entry -> entry.value.sum() }
        val spentByCategory = rows.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amountMinor } }

        return MonthSummary(
            month = key,
            totalMinor = total,
            spentMinor = rows.sumOf { it.amountMinor },
            lines = BudgetMath.lines(total, potRows.map { Triple(it.id, it.name, it.percent) }, spentByPot),
            byCategory = BudgetMath.breakdown(spentByCategory),
            entries = rows
        )
    }
}
