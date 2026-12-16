package com.blife_os.bisto.core

/** One budget pot: what was allocated to it this month and what has actually gone out of it. */
data class PotLine(
    val potId: Long,
    val name: String,
    val percent: Double,
    val allocatedMinor: Long,
    val spentMinor: Long
) {
    val remainingMinor: Long get() = allocatedMinor - spentMinor
    val usedPercent: Int
        get() = if (allocatedMinor <= 0) 0 else ((spentMinor * 100) / allocatedMinor).toInt()
    val overspent: Boolean get() = spentMinor > allocatedMinor
}

object BudgetMath {

    /**
     * Splits a total by percentages without losing or inventing a single piastre: every pot gets its
     * floor, then the leftover minor units go to the pots with the largest remainders.
     */
    fun allocate(totalMinor: Long, pots: List<Pair<Long, Double>>): Map<Long, Long> {
        if (totalMinor <= 0 || pots.isEmpty()) return pots.associate { it.first to 0L }
        val positive = pots.filter { it.second > 0 }
        val sumPercent = positive.sumOf { it.second }
        if (sumPercent <= 0) return pots.associate { it.first to 0L }

        val exact = positive.map { (id, percent) ->
            val value = totalMinor * (percent / sumPercent)
            id to value
        }
        val floors = exact.associate { (id, value) -> id to value.toLong() }
        var leftover = totalMinor - floors.values.sum()
        val order = exact.sortedByDescending { (it.second - it.second.toLong()) }
        val result = floors.toMutableMap()
        var index = 0
        while (leftover > 0 && order.isNotEmpty()) {
            val id = order[index % order.size].first
            result[id] = (result[id] ?: 0L) + 1
            leftover--
            index++
        }
        return pots.associate { (id, _) -> id to (result[id] ?: 0L) }
    }

    fun lines(
        totalMinor: Long,
        pots: List<Triple<Long, String, Double>>,
        spentByPot: Map<Long, Long>
    ): List<PotLine> {
        val allocated = allocate(totalMinor, pots.map { it.first to it.third })
        return pots.map { (id, name, percent) ->
            PotLine(
                potId = id,
                name = name,
                percent = percent,
                allocatedMinor = allocated[id] ?: 0L,
                spentMinor = spentByPot[id] ?: 0L
            )
        }
    }

    /** Actual spending by category, biggest first, with each category's share of the total. */
    fun breakdown(spentByCategory: Map<String, Long>): List<Triple<String, Long, Int>> {
        val total = spentByCategory.values.sum()
        if (total <= 0) return emptyList()
        return spentByCategory.entries
            .sortedByDescending { it.value }
            .map { Triple(it.key, it.value, ((it.value * 100) / total).toInt()) }
    }

    fun formatMoney(minor: Long, currency: String = "EGP"): String {
        val sign = if (minor < 0) "-" else ""
        val absolute = kotlin.math.abs(minor)
        val whole = absolute / 100
        val cents = absolute % 100
        return "$sign$whole.${cents.toString().padStart(2, '0')} $currency"
    }
}
