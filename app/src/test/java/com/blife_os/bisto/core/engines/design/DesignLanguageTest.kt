package com.blife_os.bisto.core.engines.design

import com.blife_os.bisto.core.BlifeColor
import com.blife_os.bisto.core.Contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DesignLanguageTest {

    @Test
    fun typeScaleIsSaneAndKeepsShippedSizes() {
        assertEquals(emptyList<String>(), TypeScale.problems())
        // Roles that already shipped keep their exact metrics.
        assertEquals(22f, TypeScale.token("headlineSmall")!!.sizeSp)
        assertEquals(16f, TypeScale.token("titleMedium")!!.sizeSp)
        assertEquals(15f, TypeScale.token("bodyLarge")!!.sizeSp)
        assertEquals(14f, TypeScale.token("bodyMedium")!!.sizeSp)
        assertEquals(13f, TypeScale.token("labelLarge")!!.sizeSp)
        assertEquals(11f, TypeScale.token("labelSmall")!!.sizeSp)
    }

    @Test
    fun arabicLinesAreTallerAndNumbersTabular() {
        val body = TypeScale.token("bodyMedium")!!
        assertTrue(body.lineHeightFor(arabic = true) > body.lineHeightFor(false))
        assertEquals(body.sizeSp, 14f)
        listOf("numericLarge", "numericMedium", "numericSmall").forEach {
            assertTrue(TypeScale.token(it)!!.tabular)
        }
    }

    @Test
    fun darkLightOledParityHolds() {
        assertEquals(emptyList<String>(), ColorRoles.parityProblems())
        assertEquals(
            "#000000",
            ColorRoles.defaults(DesignMode.OLED)[ColorRole.BACKGROUND]
        )
        // Current colours kept: dark defaults are the shipped palette.
        assertEquals(
            "#0A0B0D",
            ColorRoles.defaults(DesignMode.DARK)[ColorRole.BACKGROUND]
        )
        assertEquals(
            "#7AA2FF",
            ColorRoles.defaults(DesignMode.DARK)[ColorRole.ACCENT]
        )
    }

    @Test
    fun roleRulesRoundTripAndDropGarbage() {
        val rules = mapOf(
            ColorRole.ACCENT to "#FF0000",
            ColorRole.TEXT to "#EEEEEE"
        )
        assertEquals(rules, ColorRoleRules.decode(ColorRoleRules.encode(rules)))
        assertEquals(
            mapOf(ColorRole.ACCENT to "#FF0000"),
            ColorRoleRules.decode("accent=#ff0000;nope=#00FF00;broken;text=zz")
        )
        assertEquals(emptyMap<ColorRole, String>(), ColorRoleRules.decode(null))
        assertEquals(emptyMap<ColorRole, String>(), ColorRoleRules.decode(""))
    }

    @Test
    fun groundRulesApplyAsChosenTextRulesStayReadable() {
        val resolved = ColorRoleRules.resolve(
            DesignMode.DARK,
            mapOf(
                ColorRole.BACKGROUND to "#101010",
                ColorRole.ACCENT to "#FF0000",
                // Same as the ground: unreadable, must be adjusted
                // and reported, never applied as-is.
                ColorRole.TEXT to "#101010"
            )
        )
        assertEquals("#101010", resolved.colors[ColorRole.BACKGROUND])
        assertEquals("#FF0000", resolved.colors[ColorRole.ACCENT])
        val text = resolved.colors.getValue(ColorRole.TEXT)
        assertTrue(
            Contrast.ratio(
                BlifeColor.argb(text)!!, BlifeColor.argb("#101010")!!
            ) >= Contrast.BODY
        )
        assertTrue(resolved.warnings.any { it.contains("text") })
    }

    @Test
    fun readableTextRuleIsUntouched() {
        val resolved = ColorRoleRules.resolve(
            DesignMode.DARK,
            mapOf(ColorRole.TEXT to "#FFFFFF")
        )
        assertEquals("#FFFFFF", resolved.colors[ColorRole.TEXT])
        assertEquals(emptyList<String>(), resolved.warnings)
    }

    @Test
    fun recoveryReportsSplitSavedAndLostHonestly() {
        val failed = RecoveryReports.importFailed(
            title = "t", savedSentence = "kept", lostSentence = "none applied",
            detail = "boom"
        )
        assertEquals("kept", failed.saved)
        assertTrue(RecoveryAction.EXPORT in failed.actions)
        assertTrue(RecoveryAction.FIX in failed.actions)

        val partial = RecoveryReports.importPartial(
            title = "t", savedSentence = "10 rows",
            skippedTables = listOf("future_table"),
            warnings = listOf("file x missing"),
            lostPrefix = "Skipped:"
        )
        assertTrue(partial.lost.contains("future_table"))
        assertTrue(partial.lost.contains("file x missing"))
        assertTrue(!partial.saved.contains("future_table"))

        val before = RecoveryReports.beforeDestructive(
            "t", "snapshot kept", "current data replaced",
            undoAvailable = false
        )
        assertTrue(RecoveryAction.UNDO !in before.actions)
        assertTrue(RecoveryAction.EXPORT in before.actions)
    }

    @Test
    fun appTimeLogRecordsCapsPrunesAndTotals() {
        val today = LocalDate.of(2027, 1, 1)
        var log = AppTimeLog.record(emptyMap(), today, 600)
        log = AppTimeLog.record(log, today, 300)
        assertEquals(900L, AppTimeLog.secondsOn(log, today))
        // Left-open app is capped, not recorded whole.
        log = AppTimeLog.record(log, today, 100_000)
        assertEquals(
            900L + AppTimeLog.MAX_SESSION_SECONDS,
            AppTimeLog.secondsOn(log, today)
        )
        // Old days prune; future days drop.
        val old = today.minusDays(200)
        log = AppTimeLog.record(log + (old to 60L), today, 1)
        assertEquals(0L, AppTimeLog.secondsOn(log, old))
        assertEquals(
            log,
            AppTimeLog.decode(AppTimeLog.encode(log))
        )
        assertEquals(
            AppTimeLog.secondsOn(log, today),
            AppTimeLog.secondsBetween(log, today.minusDays(6), today)
        )
        assertEquals("2h 05m", AppTimeLog.format(7500))
        assertEquals("12m", AppTimeLog.format(720))
        assertEquals("40s", AppTimeLog.format(40))
        assertEquals(emptyMap<LocalDate, Long>(), AppTimeLog.decode("junk"))
    }
}
