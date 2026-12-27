package com.blife_os.bisto.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One rule engine for bands, word rules and hand-written conditional formatting:
 * the codec round-trips (unknowns verbatim), migrated presets keep their old
 * precedence, and evaluation paints exactly the scope each rule names.
 */
class ConditionalRulesTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 27)

    private fun column(id: String, type: CellType = CellType.TEXT, wordRule: WordRule? = null) =
        SheetColumn(name = id, id = id, type = type, wordRule = wordRule)

    private val columns = listOf(
        column("name"),
        column("percent", CellType.PROGRESS),
        column("due", CellType.DATE),
        column("status", CellType.STATUS)
    )

    private fun row(
        name: String = "Maths",
        percent: String = "92",
        due: String = "2026-12-20",
        status: String = "Done"
    ) = listOf(
        TypedCell.text(name),
        TypedCell(CellType.PROGRESS, percent),
        TypedCell(CellType.DATE, due),
        TypedCell(CellType.STATUS, status)
    )

    // ------------------------------------------------------------------ codec

    @Test
    fun encode_decode_round_trips_every_field() {
        val rules = listOf(
            ConditionalRule(
                id = "r1", scope = RuleScope.RANGE, columnId = "percent",
                otherColumnId = "due", rangeStartRow = 2, rangeEndRow = 9,
                operator = RuleOperator.GTE, value = "85", textColor = "#111111",
                fillColor = "#222222", bold = true, enabled = false, priority = 7,
                preset = "band", word = "Great"
            ),
            ConditionalRule(id = "r2")
        )
        val encoded = ConditionalRules.encode(rules)
        assertTrue(encoded.startsWith("{\"v\":2,\"rules\":["))
        assertEquals(rules, ConditionalRules.decode(encoded))
    }

    @Test
    fun unknown_scope_and_operator_survive_a_round_trip_and_never_apply() {
        val json = """{"v":2,"rules":[{"id":"future","scope":"SHEET","columnId":"percent",""" +
            """"operator":"BETWEEN","value":"1","fillColor":"#FF0000"}]}"""
        val decoded = ConditionalRules.decode(json)
        assertEquals(1, decoded.size)
        assertEquals("SHEET", decoded[0].unknownScope)
        assertEquals("BETWEEN", decoded[0].unknownOperator)

        val reEncoded = ConditionalRules.encode(decoded)
        assertTrue(reEncoded.contains("\"scope\":\"SHEET\""))
        assertTrue(reEncoded.contains("\"operator\":\"BETWEEN\""))
        assertEquals(decoded, ConditionalRules.decode(reEncoded))

        val evaluation = ConditionalRules.evaluate(decoded, columns, 0, row(), today)
        assertEquals(RuleEvaluation(), evaluation)
    }

    @Test
    fun legacy_bare_array_decodes_and_non_objects_are_skipped() {
        val json = """[{"id":"a","scope":"ROW","columnId":"percent","operator":"GTE",""" +
            """"value":"50","fillColor":"#00FF00"}, 42, "junk", null, {"id":"b"}]"""
        val decoded = ConditionalRules.decode(json)
        assertEquals(listOf("a", "b"), decoded.map { it.id })
        assertEquals(RuleScope.ROW, decoded[0].scope)
        assertEquals(RuleOperator.GTE, decoded[0].operator)
        // Missing fields take defaults rather than dropping the rule.
        assertEquals(ConditionalRule(id = "b"), decoded[1])
    }

    @Test
    fun unreadable_json_decodes_as_no_rules() {
        assertEquals(emptyList<ConditionalRule>(), ConditionalRules.decode(null))
        assertEquals(emptyList<ConditionalRule>(), ConditionalRules.decode(""))
        assertEquals(emptyList<ConditionalRule>(), ConditionalRules.decode("not json"))
        assertEquals(emptyList<ConditionalRule>(), ConditionalRules.decode("{\"v\":2}"))
        assertEquals(emptyList<ConditionalRule>(), ConditionalRules.decode("42"))
    }

    // -------------------------------------------------------------- migration

    @Test
    fun bands_migrate_with_threshold_priority_so_the_highest_match_wins() {
        val rules = ConditionalRules.fromBands(SheetMath.defaultBands(), "percent")
        assertEquals(4, rules.size)
        assertTrue(rules.all { it.preset == "band" && it.scope == RuleScope.ROW })
        assertTrue(rules.all { it.operator == RuleOperator.GTE && it.columnId == "percent" })
        assertEquals(listOf("band-0", "band-50", "band-70", "band-85"), rules.map { it.id })
        assertEquals(rules.map { it.priority }.sorted(), rules.map { it.priority })

        fun fillFor(percent: String) =
            ConditionalRules.evaluate(rules, columns, 0, row(percent = percent), today).row.fillColor

        assertEquals("#4CB782", fillFor("92")) // green: 85 band wins over 70/50/0
        assertEquals("#4CB782", fillFor("85"))
        assertEquals("#5B8DEF", fillFor("70")) // blue
        assertEquals("#E7B24B", fillFor("60")) // amber
        assertEquals("#E7B24B", fillFor("50"))
        assertEquals("#E4574F", fillFor("49")) // red
        assertEquals("#E4574F", fillFor("0"))
    }

    @Test
    fun a_custom_band_colour_wins_over_the_named_one() {
        val rules = ConditionalRules.fromBands(
            listOf(ColorBand(10.0, BandColor.PURPLE, custom = "#123456")),
            "percent"
        )
        assertEquals("#123456", rules.single().fillColor)
        val named = ConditionalRules.fromBands(
            listOf(ColorBand(10.0, BandColor.TEAL), ColorBand(2.5, BandColor.PURPLE)),
            "percent"
        )
        assertEquals("#9B7BE0", named.first { it.id == "band-2.5" }.fillColor)
        assertEquals("#3FB3A6", named.first { it.id == "band-10" }.fillColor)
    }

    @Test
    fun word_rules_migrate_to_cell_rules_that_show_the_word() {
        val withWords = listOf(
            column("name"),
            column("percent", CellType.PROGRESS, WordRule(90.0, "Excellent")),
            column("due", CellType.DATE),
            column("status", CellType.STATUS, WordRule(1.0, ""))
        )
        val rules = ConditionalRules.fromWordRules(withWords)
        assertEquals(1, rules.size) // the blank word is not a rule
        val rule = rules.single()
        assertEquals("word", rule.preset)
        assertEquals(RuleScope.CELL, rule.scope)
        assertEquals("percent", rule.columnId)
        assertEquals(RuleOperator.GTE, rule.operator)
        assertEquals("90", rule.value)
        assertEquals("Excellent", rule.word)

        val high = ConditionalRules.evaluate(rules, withWords, 0, row(percent = "92"), today)
        assertEquals("Excellent", high.cells[1]?.word)
        val low = ConditionalRules.evaluate(rules, withWords, 0, row(percent = "80"), today)
        assertTrue(low.cells.isEmpty())
    }

    // ----------------------------------------------------------------- scopes

    @Test
    fun cell_scope_paints_only_the_condition_cell() {
        val rule = ConditionalRule(
            scope = RuleScope.CELL, columnId = "status",
            operator = RuleOperator.EQ, value = "done", fillColor = "#00FF00"
        )
        val evaluation = ConditionalRules.evaluate(listOf(rule), columns, 0, row(), today)
        assertEquals(setOf(3), evaluation.cells.keys)
        assertEquals("#00FF00", evaluation.cells[3]?.fillColor)
        assertEquals(RuleStyle(), evaluation.row)
    }

    @Test
    fun column_scope_paints_that_column_in_every_row_it_matches() {
        val rule = ConditionalRule(
            scope = RuleScope.COLUMN, columnId = "percent",
            operator = RuleOperator.LT, value = "50", textColor = "#FF0000", bold = true
        )
        val low = ConditionalRules.evaluate(listOf(rule), columns, 4, row(percent = "30"), today)
        assertEquals(setOf(1), low.cells.keys)
        assertEquals("#FF0000", low.cells[1]?.textColor)
        assertTrue(low.cells[1]?.bold == true)
        val high = ConditionalRules.evaluate(listOf(rule), columns, 5, row(percent = "80"), today)
        assertTrue(high.cells.isEmpty())
    }

    @Test
    fun row_scope_paints_the_row_and_every_cell() {
        val rule = ConditionalRule(
            scope = RuleScope.ROW, columnId = "status",
            operator = RuleOperator.EQ, value = "Done", fillColor = "#EEEEEE"
        )
        val evaluation = ConditionalRules.evaluate(listOf(rule), columns, 0, row(), today)
        assertEquals("#EEEEEE", evaluation.row.fillColor)
        assertEquals(setOf(0, 1, 2, 3), evaluation.cells.keys)
        assertTrue(evaluation.cells.values.all { it.fillColor == "#EEEEEE" })
    }

    @Test
    fun range_scope_respects_its_row_bounds() {
        val rule = ConditionalRule(
            scope = RuleScope.RANGE, columnId = "percent",
            rangeStartRow = 2, rangeEndRow = 4,
            operator = RuleOperator.GTE, value = "90", fillColor = "#00FF00"
        )
        for (rowIndex in listOf(2, 3, 4)) {
            val inside = ConditionalRules.evaluate(listOf(rule), columns, rowIndex, row(), today)
            assertEquals(setOf(1), inside.cells.keys)
        }
        for (rowIndex in listOf(0, 1, 5, 100)) {
            val outside = ConditionalRules.evaluate(listOf(rule), columns, rowIndex, row(), today)
            assertTrue("row $rowIndex must be outside", outside.cells.isEmpty())
        }
    }

    @Test
    fun range_with_open_ends_and_no_column_tests_every_cell() {
        val rule = ConditionalRule(
            scope = RuleScope.RANGE, columnId = "",
            rangeStartRow = -1, rangeEndRow = 0,
            operator = RuleOperator.CONTAINS, value = "math", bold = true
        )
        val first = ConditionalRules.evaluate(listOf(rule), columns, 0, row(), today)
        assertEquals(setOf(0), first.cells.keys)
        assertTrue(first.cells[0]?.bold == true)
        val later = ConditionalRules.evaluate(listOf(rule), columns, 1, row(), today)
        assertTrue(later.cells.isEmpty())
    }

    // -------------------------------------------------------------- precedence

    @Test
    fun later_rules_override_earlier_ones_per_property() {
        val base = ConditionalRule(
            id = "base", scope = RuleScope.CELL, columnId = "percent",
            operator = RuleOperator.GTE, value = "50",
            textColor = "#111111", fillColor = "#AAAAAA", bold = true, priority = 1
        )
        val override = ConditionalRule(
            id = "over", scope = RuleScope.CELL, columnId = "percent",
            operator = RuleOperator.GTE, value = "90",
            fillColor = "#BBBBBB", word = "Top", priority = 2
        )
        // Listed out of order on purpose: priority, not list order, decides.
        val evaluation = ConditionalRules.evaluate(listOf(override, base), columns, 0, row(), today)
        val style = evaluation.cells[1]!!
        assertEquals("#BBBBBB", style.fillColor) // overridden
        assertEquals("#111111", style.textColor) // kept from the earlier rule
        assertTrue(style.bold) // bold only ever adds
        assertEquals("Top", style.word)
    }

    @Test
    fun disabled_rules_never_apply() {
        val rule = ConditionalRule(
            scope = RuleScope.ROW, columnId = "percent",
            operator = RuleOperator.GTE, value = "0",
            fillColor = "#FF0000", enabled = false
        )
        assertEquals(
            RuleEvaluation(),
            ConditionalRules.evaluate(listOf(rule), columns, 0, row(), today)
        )
    }

    // --------------------------------------------------------------- operators

    @Test
    fun overdue_is_a_date_or_datetime_strictly_before_today() {
        val rule = ConditionalRule(
            scope = RuleScope.CELL, columnId = "due",
            operator = RuleOperator.OVERDUE, textColor = "#FF0000"
        )
        fun applies(due: String, type: CellType = CellType.DATE): Boolean {
            val cells = row().toMutableList().also { it[2] = TypedCell(type, due) }
            return ConditionalRules.evaluate(listOf(rule), columns, 0, cells, today)
                .cells.containsKey(2)
        }
        assertTrue(applies("2026-12-26"))
        assertFalse(applies("2026-12-27")) // today is not overdue
        assertFalse(applies("2026-12-28"))
        assertFalse(applies(""))
        assertTrue(applies("2026-12-26T23:59", CellType.DATETIME))
        assertFalse(applies("2026-12-27T00:01", CellType.DATETIME))
        assertFalse(applies("2026-12-01", CellType.TEXT)) // only date/datetime cells
    }

    @Test
    fun matches_column_compares_displays_and_needs_both_sides() {
        val rule = ConditionalRule(
            scope = RuleScope.CELL, columnId = "name", otherColumnId = "status",
            operator = RuleOperator.MATCHES_COLUMN, fillColor = "#00FF00"
        )
        val same = ConditionalRules.evaluate(
            listOf(rule), columns, 0, row(name = "Done", status = "Done"), today
        )
        assertEquals(setOf(0), same.cells.keys)
        val different = ConditionalRules.evaluate(listOf(rule), columns, 0, row(), today)
        assertTrue(different.cells.isEmpty())
        val bothBlank = ConditionalRules.evaluate(
            listOf(rule), columns, 0, row(name = "", status = ""), today
        )
        assertTrue(bothBlank.cells.isEmpty())
    }

    @Test
    fun contains_and_text_equality_ignore_case() {
        val contains = ConditionalRule(
            scope = RuleScope.CELL, columnId = "name",
            operator = RuleOperator.CONTAINS, value = "ATH", bold = true
        )
        assertTrue(
            ConditionalRules.evaluate(listOf(contains), columns, 0, row(), today)
                .cells.containsKey(0)
        )
        val eq = contains.copy(operator = RuleOperator.EQ, value = "maths")
        assertTrue(
            ConditionalRules.evaluate(listOf(eq), columns, 0, row(), today).cells.containsKey(0)
        )
        val neq = contains.copy(operator = RuleOperator.NEQ, value = "maths")
        assertTrue(
            ConditionalRules.evaluate(listOf(neq), columns, 0, row(), today).cells.isEmpty()
        )
    }

    @Test
    fun equality_and_ordering_are_numeric_when_both_sides_are_numbers() {
        fun applies(operator: RuleOperator, value: String, percent: String = "92"): Boolean {
            val rule = ConditionalRule(
                scope = RuleScope.CELL, columnId = "percent",
                operator = operator, value = value, bold = true
            )
            return ConditionalRules.evaluate(
                listOf(rule), columns, 0, row(percent = percent), today
            ).cells.containsKey(1)
        }
        assertTrue(applies(RuleOperator.EQ, "92.0")) // numeric, not text, equality
        assertTrue(applies(RuleOperator.EQ, "92%"))
        assertFalse(applies(RuleOperator.EQ, "9"))
        assertTrue(applies(RuleOperator.NEQ, "90"))
        assertTrue(applies(RuleOperator.GT, "90"))
        assertTrue(applies(RuleOperator.GTE, "92"))
        assertFalse(applies(RuleOperator.LT, "92"))
        assertTrue(applies(RuleOperator.LTE, "92"))
        // "100" > "92" numerically even though it sorts before it as text.
        assertTrue(applies(RuleOperator.GT, "92", percent = "100"))
    }

    @Test
    fun ordering_falls_back_to_dates_and_otherwise_does_not_match() {
        fun applies(operator: RuleOperator, value: String): Boolean {
            val rule = ConditionalRule(
                scope = RuleScope.CELL, columnId = "due",
                operator = operator, value = value, bold = true
            )
            return ConditionalRules.evaluate(listOf(rule), columns, 0, row(), today)
                .cells.containsKey(2)
        }
        assertTrue(applies(RuleOperator.LT, "2026-12-27")) // due 2026-12-20
        assertTrue(applies(RuleOperator.GTE, "2026-12-20"))
        assertFalse(applies(RuleOperator.GT, "2026-12-20"))
        assertFalse(applies(RuleOperator.GT, "soon")) // not a number, not a date

        val textRule = ConditionalRule(
            scope = RuleScope.CELL, columnId = "name",
            operator = RuleOperator.GT, value = "Algebra", bold = true
        )
        assertTrue(
            ConditionalRules.evaluate(listOf(textRule), columns, 0, row(), today).cells.isEmpty()
        )
    }

    @Test
    fun empty_and_not_empty_read_cell_emptiness() {
        val empty = ConditionalRule(
            scope = RuleScope.CELL, columnId = "name",
            operator = RuleOperator.EMPTY, fillColor = "#FFFF00"
        )
        assertTrue(
            ConditionalRules.evaluate(listOf(empty), columns, 0, row(name = ""), today)
                .cells.containsKey(0)
        )
        assertTrue(
            ConditionalRules.evaluate(listOf(empty), columns, 0, row(), today).cells.isEmpty()
        )
        val notEmpty = empty.copy(operator = RuleOperator.NOT_EMPTY)
        assertTrue(
            ConditionalRules.evaluate(listOf(notEmpty), columns, 0, row(), today)
                .cells.containsKey(0)
        )
    }

    @Test
    fun a_missing_column_never_matches_and_never_crashes() {
        val rules = listOf(
            ConditionalRule(scope = RuleScope.CELL, columnId = "ghost", fillColor = "#FF0000"),
            ConditionalRule(scope = RuleScope.COLUMN, columnId = "ghost", fillColor = "#FF0000"),
            ConditionalRule(scope = RuleScope.ROW, columnId = "ghost", fillColor = "#FF0000"),
            ConditionalRule(scope = RuleScope.RANGE, columnId = "ghost", fillColor = "#FF0000"),
            ConditionalRule(
                scope = RuleScope.CELL, columnId = "name", otherColumnId = "ghost",
                operator = RuleOperator.MATCHES_COLUMN, fillColor = "#FF0000"
            ),
            ConditionalRule(scope = RuleScope.CELL, columnId = "", fillColor = "#FF0000")
        )
        assertEquals(
            RuleEvaluation(),
            ConditionalRules.evaluate(rules, columns, 0, row(), today)
        )
        // Short rows and no columns at all are equally safe.
        assertEquals(
            RuleEvaluation(),
            ConditionalRules.evaluate(rules, emptyList(), 0, emptyList(), today)
        )
    }
}
