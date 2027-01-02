package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sheet views: one set of rows read four ways. A view filters, sorts, groups
 * and picks columns, but it never owns or rewrites a row, so these tests pin
 * the ordering rules and that the very same row objects come back out.
 */
class SheetViewsTest {

    private fun text(value: String) = TypedCell(CellType.TEXT, value)
    private fun number(value: String) = TypedCell(CellType.NUMBER, value)
    private fun select(value: String) = TypedCell(CellType.SELECT, value)
    private fun date(value: String) = TypedCell(CellType.DATE, value)

    private fun row(id: Long, vararg cells: TypedCell) =
        SheetRowData(id = id, position = id.toInt(), cells = cells.toList())

    private val name = SheetColumn("Name", id = "name", type = CellType.TEXT)
    private val score = SheetColumn("Score", id = "score", type = CellType.NUMBER)
    private val status = SheetColumn(
        "Status", id = "status", type = CellType.SELECT,
        choices = listOf("To do", "In progress", "Done")
    )
    private val due = SheetColumn("Due", id = "due", type = CellType.DATE)

    private fun ids(rows: List<SheetRowData>) = rows.map { it.id }

    // ---- Config storage -------------------------------------------------

    @Test
    fun a_config_round_trips_through_its_json() {
        val config = SheetViewConfig(
            sort = listOf(SortKey("score", ascending = false), SortKey("name")),
            filters = listOf(ColumnFilter("status", "in prog")),
            groupByColumnId = "status",
            visibleColumnIds = listOf("name", "due"),
            titleColumnId = "name",
            dateColumnId = "due"
        )
        val encoded = SheetViews.encodeConfig(config)
        assertTrue(encoded.contains("\"v\":2"))
        assertEquals(config, SheetViews.decodeConfig(encoded))
        assertEquals(SheetViewConfig(), SheetViews.decodeConfig(SheetViews.encodeConfig(SheetViewConfig())))
    }

    @Test
    fun a_blank_or_corrupt_config_decodes_to_the_default() {
        assertEquals(SheetViewConfig(), SheetViews.decodeConfig(null))
        assertEquals(SheetViewConfig(), SheetViews.decodeConfig(""))
        assertEquals(SheetViewConfig(), SheetViews.decodeConfig("   "))
        assertEquals(SheetViewConfig(), SheetViews.decodeConfig("{not json"))
        assertEquals(SheetViewConfig(), SheetViews.decodeConfig("[1,2]"))
        assertEquals(SheetViewConfig(), SheetViews.decodeConfig("\"grid\""))
    }

    @Test
    fun unknown_fields_and_malformed_entries_are_ignored_not_fatal() {
        val decoded = SheetViews.decodeConfig(
            """
            {"v":99,"futureField":{"x":1},"groupByColumnId":"status",
             "sort":[{"columnId":"score","ascending":false},{"ascending":true},"junk"],
             "filters":[{"columnId":"name","query":"a"},{"query":"no column"}],
             "visibleColumnIds":["name",7,null,"due"],
             "titleColumnId":42}
            """.trimIndent()
        )
        assertEquals(
            SheetViewConfig(
                sort = listOf(SortKey("score", ascending = false)),
                filters = listOf(ColumnFilter("name", "a")),
                groupByColumnId = "status",
                visibleColumnIds = listOf("name", "due"),
                titleColumnId = "",
                dateColumnId = ""
            ),
            decoded
        )
    }

    @Test
    fun a_view_kind_reads_case_insensitively_and_unknown_kinds_stay_unknown() {
        assertEquals(ViewKind.GRID, SheetViews.kindFromWire("GRID"))
        assertEquals(ViewKind.BOARD, SheetViews.kindFromWire("board"))
        assertEquals(ViewKind.TIMELINE, SheetViews.kindFromWire(" Timeline "))
        assertNull(SheetViews.kindFromWire("kanban"))
        assertNull(SheetViews.kindFromWire(""))
        // The definition keeps an unknown name verbatim for a newer build.
        assertEquals("kanban", SheetViewDef(unknownKind = "kanban").unknownKind)
        assertEquals(ViewKind.GRID, SheetViewDef().kind)
    }

    // ---- Filtering and sorting ------------------------------------------

    @Test
    fun every_filter_must_match() {
        val columns = listOf(name, status, score)
        val rows = listOf(
            row(1, text("Alpha"), select("Done"), number("10")),
            row(2, text("Alpine"), select("To do"), number("10")),
            row(3, text("Beta"), select("Done"), number("10"))
        )
        val config = SheetViewConfig(
            filters = listOf(ColumnFilter("name", "alp"), ColumnFilter("status", "done"))
        )
        assertEquals(listOf(1L), ids(SheetViews.apply(rows, columns, config)))
    }

    @Test
    fun a_filter_on_a_deleted_column_is_ignored_instead_of_blanking_the_view() {
        val columns = listOf(name)
        val rows = listOf(row(1, text("Alpha")), row(2, text("Beta")))
        val config = SheetViewConfig(
            filters = listOf(ColumnFilter("gone", "nothing matches this")),
            sort = listOf(SortKey("also-gone"))
        )
        assertEquals(listOf(1L, 2L), ids(SheetViews.apply(rows, columns, config)))
    }

    @Test
    fun sort_keys_apply_in_priority_order_with_their_own_directions() {
        val columns = listOf(name, status, score)
        val rows = listOf(
            row(1, text("a"), select("Done"), number("5")),
            row(2, text("b"), select("Done"), number("9")),
            row(3, text("c"), select("To do"), number("1")),
            row(4, text("d"), select("Done"), number("9"))
        )
        val config = SheetViewConfig(
            sort = listOf(SortKey("status"), SortKey("score", ascending = false))
        )
        // "Done" before "To do"; inside Done, higher score first, 2 before 4 on the tie.
        assertEquals(listOf(2L, 4L, 1L, 3L), ids(SheetViews.apply(rows, columns, config)))
    }

    @Test
    fun numbers_sort_by_value_not_by_their_text() {
        val columns = listOf(score)
        val rows = listOf(row(1, number("10")), row(2, number("2")), row(3, number("30")))
        val config = SheetViewConfig(sort = listOf(SortKey("score")))
        assertEquals(listOf(2L, 1L, 3L), ids(SheetViews.apply(rows, columns, config)))
    }

    @Test
    fun empty_cells_sort_last_in_both_directions() {
        val columns = listOf(name, score)
        val rows = listOf(
            row(1, text("a"), number("")),
            row(2, text("b"), number("3")),
            row(3, text("c")), // A short row: the missing cell is empty too.
            row(4, text("d"), number("1"))
        )
        val ascending = SheetViewConfig(sort = listOf(SortKey("score")))
        val descending = SheetViewConfig(sort = listOf(SortKey("score", ascending = false)))
        assertEquals(listOf(4L, 2L, 1L, 3L), ids(SheetViews.apply(rows, columns, ascending)))
        assertEquals(listOf(2L, 4L, 1L, 3L), ids(SheetViews.apply(rows, columns, descending)))
    }

    @Test
    fun the_next_key_decides_between_rows_empty_at_the_first() {
        val columns = listOf(name, score)
        val rows = listOf(
            row(1, text("b"), number("")),
            row(2, text("a"), number("")),
            row(3, text("c"), number("1"))
        )
        val config = SheetViewConfig(sort = listOf(SortKey("score"), SortKey("name")))
        assertEquals(listOf(3L, 2L, 1L), ids(SheetViews.apply(rows, columns, config)))
    }

    @Test
    fun full_ties_and_no_sort_keys_keep_the_original_order() {
        val columns = listOf(status)
        val rows = listOf(
            row(1, select("Done")),
            row(2, select("Done")),
            row(3, select("Done"))
        )
        assertEquals(
            listOf(1L, 2L, 3L),
            ids(SheetViews.apply(rows, columns, SheetViewConfig(sort = listOf(SortKey("status")))))
        )
        assertEquals(listOf(1L, 2L, 3L), ids(SheetViews.apply(rows, columns, SheetViewConfig())))
    }

    @Test
    fun sorting_by_a_created_time_column_uses_the_row_timestamp() {
        val created = SheetColumn("Created", id = "created", type = CellType.CREATED_TIME)
        val columns = listOf(name, created)
        val rows = listOf(
            SheetRowData(1, 0, listOf(text("newer")), createdAt = 1_700_000_100_000L),
            SheetRowData(2, 1, listOf(text("older")), createdAt = 1_700_000_000_000L),
            SheetRowData(3, 2, listOf(text("unknown")), createdAt = 0L)
        )
        val config = SheetViewConfig(sort = listOf(SortKey("created")))
        assertEquals(listOf(2L, 1L, 3L), ids(SheetViews.apply(rows, columns, config)))
    }

    // ---- Grouping --------------------------------------------------------

    @Test
    fun groups_keep_first_appearance_order_with_the_blank_group_last() {
        val columns = listOf(name, status)
        val rows = listOf(
            row(1, text("a"), select("")),
            row(2, text("b"), select("Done")),
            row(3, text("c"), select("To do")),
            row(4, text("d"), select("Done")),
            row(5, text("e"), select(""))
        )
        val groups = SheetViews.group(
            rows, columns, SheetViewConfig(groupByColumnId = "status")
        )
        assertEquals(listOf("Done", "To do", ""), groups.keys.toList())
        assertEquals(listOf(2L, 4L), ids(groups.getValue("Done")))
        assertEquals(listOf(3L), ids(groups.getValue("To do")))
        assertEquals(listOf(1L, 5L), ids(groups.getValue("")))
    }

    @Test
    fun grouping_applies_filters_and_sort_first() {
        val columns = listOf(name, status, score)
        val rows = listOf(
            row(1, text("a"), select("Done"), number("1")),
            row(2, text("b"), select("Done"), number("9")),
            row(3, text("c"), select("To do"), number("5"))
        )
        val config = SheetViewConfig(
            filters = listOf(ColumnFilter("status", "done")),
            sort = listOf(SortKey("score", ascending = false)),
            groupByColumnId = "status"
        )
        val groups = SheetViews.group(rows, columns, config)
        assertEquals(listOf("Done"), groups.keys.toList())
        assertEquals(listOf(2L, 1L), ids(groups.getValue("Done")))
    }

    @Test
    fun no_group_by_column_means_one_blank_group_with_every_row() {
        val columns = listOf(name, status)
        val rows = listOf(row(1, text("a"), select("Done")), row(2, text("b"), select("")))
        for (config in listOf(
            SheetViewConfig(),
            SheetViewConfig(groupByColumnId = "deleted-column")
        )) {
            val groups = SheetViews.group(rows, columns, config)
            assertEquals(listOf(""), groups.keys.toList())
            assertEquals(listOf(1L, 2L), ids(groups.getValue("")))
        }
        // A real group-by column over no rows has no groups; no group-by still
        // reports its single group, empty.
        assertTrue(
            SheetViews.group(emptyList(), columns, SheetViewConfig(groupByColumnId = "status"))
                .isEmpty()
        )
        assertEquals(
            listOf(""),
            SheetViews.group(emptyList(), columns, SheetViewConfig()).keys.toList()
        )
    }

    // ---- Timeline --------------------------------------------------------

    @Test
    fun a_timeline_orders_by_date_with_undated_rows_last() {
        val columns = listOf(name, due)
        val rows = listOf(
            row(1, text("later"), date("2027-01-05")),
            row(2, text("undated"), date("")),
            row(3, text("earliest"), date("2026-12-01")),
            row(4, text("unparseable"), date("next week")),
            row(5, text("middle"), date("2026-12-20"))
        )
        assertEquals(
            listOf(3L, 5L, 1L, 2L, 4L),
            ids(SheetViews.timeline(rows, columns, SheetViewConfig()))
        )
    }

    @Test
    fun a_timeline_applies_filters_but_not_sort_keys() {
        val columns = listOf(name, due, score)
        val rows = listOf(
            row(1, text("keep-late"), date("2027-02-01"), number("1")),
            row(2, text("keep-early"), date("2027-01-01"), number("9")),
            row(3, text("drop"), date("2026-01-01"), number("5"))
        )
        val config = SheetViewConfig(
            filters = listOf(ColumnFilter("name", "keep")),
            sort = listOf(SortKey("score", ascending = false))
        )
        // Date order wins over the score sort; the filtered row stays out.
        assertEquals(listOf(2L, 1L), ids(SheetViews.timeline(rows, columns, config)))
    }

    @Test
    fun a_timeline_without_a_date_column_falls_back_to_the_applied_order() {
        val columns = listOf(name, score)
        val rows = listOf(
            row(1, text("a"), number("1")),
            row(2, text("b"), number("9"))
        )
        val config = SheetViewConfig(sort = listOf(SortKey("score", ascending = false)))
        assertEquals(listOf(2L, 1L), ids(SheetViews.timeline(rows, columns, config)))
    }

    @Test
    fun a_timeline_can_place_rows_by_their_created_time() {
        val created = SheetColumn("Created", id = "created", type = CellType.CREATED_TIME)
        val columns = listOf(name, created)
        val rows = listOf(
            SheetRowData(1, 0, listOf(text("newer")), createdAt = 1_700_000_100_000L),
            SheetRowData(2, 1, listOf(text("older")), createdAt = 1_700_000_000_000L),
            SheetRowData(3, 2, listOf(text("unknown")), createdAt = 0L)
        )
        assertEquals(
            listOf(2L, 1L, 3L),
            ids(SheetViews.timeline(rows, columns, SheetViewConfig()))
        )
    }

    // ---- Column resolution -----------------------------------------------

    @Test
    fun visible_columns_follow_the_configured_order_and_skip_deleted_ones() {
        val columns = listOf(name, score, status, due)
        assertEquals(
            columns,
            SheetViews.visibleColumns(columns, SheetViewConfig())
        )
        assertEquals(
            listOf(due, name),
            SheetViews.visibleColumns(
                columns,
                SheetViewConfig(visibleColumnIds = listOf("due", "gone", "name", "due"))
            )
        )
        assertEquals(
            emptyList<SheetColumn>(),
            SheetViews.visibleColumns(columns, SheetViewConfig(visibleColumnIds = listOf("gone")))
        )
    }

    @Test
    fun the_title_column_prefers_the_config_then_a_text_like_column() {
        val columns = listOf(score, status, name)
        assertEquals(
            score,
            SheetViews.titleColumn(columns, SheetViewConfig(titleColumnId = "score"))
        )
        // A deleted configured column falls back instead of failing.
        assertEquals(
            status,
            SheetViews.titleColumn(columns, SheetViewConfig(titleColumnId = "gone"))
        )
        assertEquals(status, SheetViews.titleColumn(columns, SheetViewConfig()))
        assertEquals(
            score,
            SheetViews.titleColumn(listOf(score, due), SheetViewConfig())
        )
        assertNull(SheetViews.titleColumn(emptyList(), SheetViewConfig()))
    }

    @Test
    fun the_date_column_prefers_the_config_then_the_first_date_like_column() {
        val created = SheetColumn("Created", id = "created", type = CellType.CREATED_TIME)
        val modified = SheetColumn("Modified", id = "modified", type = CellType.LAST_MODIFIED)
        val moment = SheetColumn("Moment", id = "moment", type = CellType.DATETIME)
        // Sheet order decides among date-like columns, not type priority.
        assertEquals(
            created,
            SheetViews.dateColumn(listOf(name, created, due), SheetViewConfig())
        )
        assertEquals(
            moment,
            SheetViews.dateColumn(listOf(name, moment, due), SheetViewConfig())
        )
        assertEquals(
            due,
            SheetViews.dateColumn(
                listOf(name, created, due), SheetViewConfig(dateColumnId = "due")
            )
        )
        assertEquals(
            created,
            SheetViews.dateColumn(
                listOf(name, created, due), SheetViewConfig(dateColumnId = "gone")
            )
        )
        // Last-modified alone does not make a timeline.
        assertNull(SheetViews.dateColumn(listOf(name, modified), SheetViewConfig()))
        assertNull(SheetViews.dateColumn(emptyList(), SheetViewConfig()))
    }

    // ---- Identity ---------------------------------------------------------

    @Test
    fun views_return_the_same_row_objects_with_their_ids_unchanged() {
        val columns = listOf(name, status, due)
        val rows = listOf(
            row(10, text("b"), select("Done"), date("2027-01-02")),
            row(20, text("a"), select("To do"), date("2027-01-01"))
        )
        val config = SheetViewConfig(
            sort = listOf(SortKey("name")),
            groupByColumnId = "status"
        )
        val applied = SheetViews.apply(rows, columns, config)
        assertEquals(listOf(20L, 10L), ids(applied))
        assertSame(rows[1], applied[0])
        assertSame(rows[0], applied[1])

        val grouped = SheetViews.group(rows, columns, config).values.flatten()
        assertTrue(grouped.all { candidate -> rows.any { it === candidate } })

        val timeline = SheetViews.timeline(rows, columns, config)
        assertEquals(listOf(20L, 10L), ids(timeline))
        assertSame(rows[1], timeline[0])
        assertSame(rows[0], timeline[1])
    }
}
