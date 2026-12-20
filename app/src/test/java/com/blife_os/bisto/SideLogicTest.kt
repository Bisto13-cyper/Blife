package com.blife_os.bisto

import com.blife_os.bisto.core.DebtDirection
import com.blife_os.bisto.core.DebtLedger
import com.blife_os.bisto.core.DebtLine
import com.blife_os.bisto.core.Progress
import com.blife_os.bisto.core.Ranking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SideLogicTest {

    @Test
    fun `a card shows how much of it is in`() {
        assertEquals(50.0, Progress.percent(120.0, 60.0)!!, 0.001)
        assertEquals(100.0, Progress.percent(10.0, 40.0)!!, 0.001)
        assertNull(Progress.percent(0.0, 5.0))
    }

    @Test
    fun `a group weighs its cards by what they ask for`() {
        assertEquals(50.0, Progress.groupPercent(listOf(100.0, 20.0), listOf(40.0, 20.0))!!, 0.001)
        assertNull(Progress.groupPercent(listOf(0.0), listOf(0.0)))
    }

    @Test
    fun `what is left never goes below zero`() {
        assertEquals(40.0, Progress.remaining(100.0, 60.0)!!, 0.001)
        assertEquals(0.0, Progress.remaining(10.0, 30.0)!!, 0.001)
    }

    @Test
    fun `a ranking puts the highest first and shares a place on a tie`() {
        val ranked = Ranking.rank(listOf("a" to 5.0, "b" to 9.0, "c" to 5.0, "d" to 2.0)) { it.second }
        assertEquals(listOf("b", "a", "c", "d"), ranked.map { it.item.first })
        assertEquals(listOf(1, 2, 2, 4), ranked.map { it.place })
    }

    @Test
    fun `a debt summary keeps the two directions apart`() {
        val summary = DebtLedger.summary(
            listOf(
                DebtLine("Ali", DebtDirection.OWED_TO_ME, 5000),
                DebtLine("Sara", DebtDirection.I_OWE, 2000),
                DebtLine("Ali", DebtDirection.I_OWE, 1000)
            )
        )
        assertEquals(5000L, summary.owedToMeMinor)
        assertEquals(3000L, summary.iOweMinor)
        assertEquals(2000L, summary.netMinor)
    }

    @Test
    fun `each person gets one running total`() {
        val totals = DebtLedger.perPerson(
            listOf(
                DebtLine("Ali", DebtDirection.OWED_TO_ME, 5000),
                DebtLine("Ali", DebtDirection.I_OWE, 1000),
                DebtLine("Sara", DebtDirection.I_OWE, 2000)
            )
        )
        assertEquals(4000L, totals["Ali"])
        assertEquals(-2000L, totals["Sara"])
    }

    @Test
    fun `money prints from minor units`() {
        assertEquals("50 EGP", DebtLedger.format(5000))
        assertEquals("12.50 EGP", DebtLedger.format(1250))
        assertEquals("-3.05 EGP", DebtLedger.format(-305))
    }
}
