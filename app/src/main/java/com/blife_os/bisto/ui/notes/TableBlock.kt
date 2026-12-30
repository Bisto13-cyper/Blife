package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BlifeColor
import com.blife_os.bisto.core.TableMerge
import com.blife_os.bisto.core.Tables
import kotlin.math.roundToInt

/**
 * A table on the page, drawn and edited as a table: a real grid of independent
 * cells with visible row/column separation, never the pipe text it is stored as.
 *
 * Storage is unchanged — the block still holds Markdown pipe lines, so backup,
 * Markdown export/import and old data round-trip exactly, and a pipe table
 * written by an older build (or imported) simply renders as this grid. Every
 * cell edit, row/column change and alignment change is written back through
 * [Tables], which escapes bars inside cells and keeps the separator line (with
 * its alignment colons) under the header. Column widths are layout only and
 * live in the block's data field beside an image's width.
 *
 * Tapping a cell focuses that cell and typing goes into it; the keyboard's
 * Next key walks the cells. There is no persistent editing toolbar: a
 * long-press (or the TalkBack custom action, or the menu button shown
 * when long-press editing is off) selects the table and only then do
 * the controls under the grid appear, acting on the focused cell's
 * row/column. Dragging a header cell's right edge resizes that column.
 * While a finger is on the grid, [onTouchActive] tells the canvas not to turn
 * the page, so scrolling a wide table or resizing a column cannot flip pages.
 *
 * Merged cells (TableMerge) are spans in the block data: the anchor cell
 * is drawn across its region and covered cells are not drawn, but their
 * words stay in the pipe text and unmerging brings them back. Rows have
 * a uniform height (cells are single-line), which is what lets a
 * row-spanning anchor line up with the rows beside it. While reading,
 * tapping a cell toggles its session-only temporary highlight instead
 * of editing it.
 */
@Composable
fun TableBlock(
    /** The block's shown text (separator blank lines already stripped). */
    text: String,
    /** The block's data field, where column widths live. */
    data: String,
    textColor: Color,
    fontSp: Float,
    lettering: FontFamily,
    readOnly: Boolean,
    onTextChange: (String) -> Unit,
    onDataChange: (String) -> Unit,
    onFocused: () -> Unit = {},
    onTouchActive: (Boolean) -> Unit = {},
    /** Contextual editing (Phase 4): this table is the selected object. */
    selected: Boolean = false,
    longPressEnabled: Boolean = true,
    onSelectRequest: () -> Unit = {},
    /** Long-press selection, gated by the Interactions setting upstream. */
    onLongPressSelect: () -> Unit = onSelectRequest,
    onDelete: () -> Unit = {},
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    /** Cell focus/typing started, for dismiss-on-edit. */
    onEditStart: () -> Unit = {},
    /** Custom long-press hold time, or null for the system timeout. */
    longPressDurationMs: Long? = null,
    /**
     * Text and data changed together (add/remove row/column also
     * moves merge spans and widths): one callback so the editor
     * records one undo step, not two.
     */
    onTextAndDataChange: (String, String) -> Unit = { text, nextData ->
        onDataChange(nextData)
        onTextChange(text)
    },
    /** Reading Mood: this table's session-only cell highlights. */
    readingCellHighlights: List<com.blife_os.bisto.core.TempCellHighlight> =
        emptyList(),
    /**
     * Reading Mood: tapping a cell toggles its temporary highlight.
     * Null when not reading (or highlighting is off), and cells then
     * behave exactly as before.
     */
    onReadingCellTap: ((Int, Int) -> Unit)? = null
) {
    val table = remember(text) { Tables.tables(text).firstOrNull() }
    if (table == null) {
        // Not actually a table (should not happen: the caller checked). Show the
        // words rather than nothing, so no content is ever hidden.
        Text(text = text, color = textColor, fontSize = fontSp.sp, fontFamily = lettering)
        return
    }
    val columns = table.columns.coerceAtLeast(1)
    val rowCount = table.rowCount.coerceAtLeast(1)
    var focusedRow by remember { mutableStateOf(0) }
    var focusedColumn by remember { mutableStateOf(0) }
    // Widths being dragged live here; the stored widths catch up on release, so
    // a resize is one data write, not one per pixel.
    var dragWidths by remember(data, columns) {
        mutableStateOf<List<Int>?>(null)
    }
    val widths = dragWidths ?: Tables.parseWidths(data, columns)
    // Merged regions, sanitised against the real table size: a stale
    // or hand-edited span can lose a merge, never break the grid.
    val spans = remember(data, rowCount, columns) {
        TableMerge.sanitise(TableMerge.parse(data), rowCount, columns)
    }
    // Uniform row height (cells are single-line), tall enough for the
    // font: this is the grid pitch merged anchors span across.
    val cellHeightDp = maxOf(44f, fontSp * 1.6f + 20f)
    val focusManager = LocalFocusManager.current
    val cellRequesters = remember { mutableMapOf<Pair<Int, Int>, FocusRequester>() }
    // Table colours (spec §6 + Phase 3), stored in the block's data beside
    // the widths. Each target is independent; unset keeps the theme's. A
    // table with no colours of its own paints with the Settings default
    // style; the first colour edit copies that style into the block, so
    // the table then owns its look and later default changes leave it be.
    val context = LocalContext.current
    val prefs = remember(context) {
        (context.applicationContext as com.blife_os.bisto.BlifeApplication).preferences
    }
    val defaultStyle by prefs.tableDefaultStyle.collectAsState()
    val ownColors = remember(data) { Tables.parseColors(data) }
    val tableColors = if (ownColors.any) ownColors else defaultStyle
    fun colorOf(hex: String?) =
        com.blife_os.bisto.ui.components.blifeColorOrNull(hex)
    val outline = colorOf(tableColors.border) ?: MaterialTheme.colorScheme.outline
    val headerGround = colorOf(tableColors.header)
        ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val tableGround = colorOf(tableColors.background)
    val cellGround = colorOf(tableColors.cellBackground) ?: tableGround
    val alternateGround = colorOf(tableColors.alternateRow)
    val cellTextColor = colorOf(tableColors.text) ?: textColor
    val headerTextColor = colorOf(tableColors.headerText) ?: cellTextColor
    val focusedGround = colorOf(tableColors.selectedCell)
        ?: MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)

    // Lines around the table inside the same block (rare, hand-written): kept in
    // storage by every edit and shown, never silently swallowed by the grid.
    val allLines = text.split("\n")
    val before = allLines.take(table.startLine).joinToString("\n").trim()
    val after = allLines.drop(table.endLine + 1).joinToString("\n").trim()

    Box(Modifier.fillMaxWidth()) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .then(
                if (selected && !readOnly) {
                    Modifier.border(
                        2.dp, objectSelectionColor(), RoundedCornerShape(8.dp)
                    ).padding(2.dp)
                } else {
                    Modifier
                }
            )
            .objectLongPress(
                enabled = !readOnly && longPressEnabled,
                durationMs = longPressDurationMs
            ) {
                focusManager.clearFocus()
                onLongPressSelect()
            }
            .then(
                if (readOnly) {
                    Modifier
                } else {
                    Modifier.objectEditAction(
                        label = objectEditLabel(isTable = true),
                        selectedLabel = if (selected) {
                            stringResource(R.string.object_table_selected)
                        } else {
                            null
                        },
                        onSelect = onSelectRequest
                    )
                }
            )
            .then(
                if (readOnly) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                onTouchActive(event.changes.any { it.pressed })
                            }
                        }
                    }
                }
            )
    ) {
        if (before.isNotEmpty()) {
            Text(
                text = before,
                color = textColor,
                fontSize = fontSp.sp,
                fontFamily = lettering,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            // Absolute grid on a uniform pitch: a merged anchor is one
            // box across its whole region, covered cells are not drawn
            // (their words stay stored), and rows beside a row-spanning
            // anchor stack at their own pitch.
            val totalWidthDp = (0 until columns).sumOf { column ->
                widths.getOrElse(column) { Tables.DEFAULT_COLUMN_WIDTH_DP }
            }
            Box(
                modifier = Modifier
                    .width(totalWidthDp.dp)
                    .height((cellHeightDp * rowCount).dp)
                    .border(1.dp, outline)
                    .then(
                        if (tableGround != null) {
                            Modifier.background(tableGround)
                        } else {
                            Modifier
                        }
                    )
            ) {
                for (row in 0 until rowCount) {
                    for (column in 0 until columns) {
                        if (TableMerge.isCovered(spans, row, column)) continue
                        val span = TableMerge.anchorAt(spans, row, column)
                        val spanRows = span?.rowSpan ?: 1
                        val spanColumns = span?.columnSpan ?: 1
                        val cell = table.cell(row, column)
                        val align = table.alignment(column)
                        val isFocusedCell = !readOnly &&
                            (span?.contains(focusedRow, focusedColumn)
                                ?: (row == focusedRow && column == focusedColumn))
                        val cellHighlight = readingCellHighlights.firstOrNull {
                            it.row == row && it.column == column
                        }
                        val highlightColor = cellHighlight?.let {
                            com.blife_os.bisto.ui.components
                                .blifeColorOrNull(it.color)
                        }
                        val xDp = (0 until column).sumOf { before ->
                            widths.getOrElse(before) {
                                Tables.DEFAULT_COLUMN_WIDTH_DP
                            }
                        }
                        val widthDp = (column until column + spanColumns)
                            .sumOf { inside ->
                                widths.getOrElse(inside) {
                                    Tables.DEFAULT_COLUMN_WIDTH_DP
                                }
                            }
                        Box(
                            modifier = Modifier
                                .offset(x = xDp.dp, y = (cellHeightDp * row).dp)
                                .width(widthDp.dp)
                                .height((cellHeightDp * spanRows).dp)
                                .border(
                                    if (highlightColor != null) 2.dp else 0.5.dp,
                                    highlightColor ?: outline.copy(alpha = 0.65f)
                                )
                                .background(
                                    when {
                                        highlightColor != null ->
                                            highlightColor.copy(alpha = 0.45f)
                                        isFocusedCell -> focusedGround
                                        row == 0 -> headerGround
                                        // Alternate rows: every second body row.
                                        row % 2 == 0 && alternateGround != null ->
                                            alternateGround
                                        else -> cellGround ?: Color.Transparent
                                    }
                                )
                        ) {
                            TableCell(
                                value = cell,
                                row = row,
                                column = column,
                                align = align,
                                header = row == 0,
                                textColor = if (row == 0) headerTextColor else cellTextColor,
                                fontSp = fontSp,
                                lettering = lettering,
                                readOnly = readOnly,
                                requester = cellRequesters.getOrPut(row to column) {
                                    FocusRequester()
                                },
                                onFocused = {
                                    focusedRow = row
                                    focusedColumn = column
                                    onFocused()
                                    onEditStart()
                                },
                                onValueChange = { typed ->
                                    onEditStart()
                                    Tables.setCell(text, table, row, column, typed)
                                        ?.let { onTextChange(it.text) }
                                },
                                onNext = {
                                    val (nextRow, nextColumn) =
                                        TableMerge.nextVisibleCell(
                                            spans, rowCount, columns,
                                            row, column, forward = true
                                        )
                                    cellRequesters[nextRow to nextColumn]
                                        ?.let { runCatching { it.requestFocus() } }
                                },
                                onDone = { focusManager.clearFocus() },
                                mergedLabel = if (span != null) {
                                    stringResource(
                                        R.string.table_merged_cell_label,
                                        row + 1, column + 1,
                                        span.rowSpan, span.columnSpan
                                    )
                                } else {
                                    null
                                }
                            )
                            if (row == 0 && !readOnly) {
                                // The handle resizes the span's last
                                // column; inner columns of a merged
                                // header resize after unmerging.
                                val handleColumn = column + spanColumns - 1
                                ColumnResizeHandle(
                                    column = handleColumn,
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                    onDrag = { deltaDp ->
                                        val current = dragWidths
                                            ?: Tables.parseWidths(data, columns)
                                        dragWidths = current.mapIndexed { index, width ->
                                            if (index == handleColumn) {
                                                (width + deltaDp).coerceIn(
                                                    Tables.MIN_COLUMN_WIDTH_DP,
                                                    Tables.MAX_COLUMN_WIDTH_DP
                                                )
                                            } else {
                                                width
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        dragWidths?.let { settled ->
                                            onDataChange(
                                                Tables.encodeWidths(data, settled)
                                            )
                                        }
                                        dragWidths = null
                                    }
                                )
                            }
                            if (onReadingCellTap != null) {
                                // Reading: tapping the cell toggles its
                                // session-only highlight. The overlay
                                // takes the tap (the read-only field
                                // under it never focuses); scrolling
                                // still passes as a drag, not a tap.
                                val tapLabel = stringResource(
                                    if (cellHighlight != null) {
                                        R.string.reading_cell_highlight_remove
                                    } else {
                                        R.string.reading_cell_highlight
                                    },
                                    row + 1, column + 1
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .semantics {
                                            contentDescription = tapLabel
                                        }
                                        .clickable {
                                            onReadingCellTap(row, column)
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }
        if (after.isNotEmpty()) {
            Text(
                text = after,
                color = textColor,
                fontSize = fontSp.sp,
                fontFamily = lettering,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (!readOnly && selected) {
            val align = table.alignment(focusedColumn)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                // Structure changes move merge spans (and widths) with
                // their cells, in the same combined callback so the
                // whole change is one undo step.
                TextButton(onClick = {
                    val insertedAt = (focusedRow + 1).coerceIn(1, rowCount)
                    onTextAndDataChange(
                        Tables.addRow(text, table, focusedRow).text,
                        TableMerge.encode(
                            data, TableMerge.afterAddRow(spans, insertedAt)
                        )
                    )
                }) { Text(stringResource(R.string.table_add_row)) }
                TextButton(onClick = {
                    val withWidths = Tables.encodeWidths(
                        data,
                        Tables.widthsAfterAdd(
                            Tables.parseWidths(data, columns), focusedColumn + 1
                        )
                    )
                    onTextAndDataChange(
                        Tables.addColumn(text, table, focusedColumn).text,
                        TableMerge.encode(
                            withWidths,
                            TableMerge.afterAddColumn(spans, focusedColumn + 1)
                        )
                    )
                }) { Text(stringResource(R.string.table_add_column)) }
                TextButton(
                    enabled = rowCount > 1 && focusedRow > 0,
                    onClick = {
                        Tables.removeRow(text, table, focusedRow)?.let { edit ->
                            onTextAndDataChange(
                                edit.text,
                                TableMerge.encode(
                                    data,
                                    TableMerge.afterRemoveRow(spans, focusedRow)
                                )
                            )
                        }
                        focusedRow = (focusedRow - 1).coerceAtLeast(0)
                    }
                ) { Text(stringResource(R.string.table_remove_row)) }
                TextButton(
                    enabled = columns > 1,
                    onClick = {
                        val withWidths = Tables.encodeWidths(
                            data,
                            Tables.widthsAfterRemove(
                                Tables.parseWidths(data, columns), focusedColumn
                            )
                        )
                        Tables.removeColumn(text, table, focusedColumn)
                            ?.let { edit ->
                                onTextAndDataChange(
                                    edit.text,
                                    TableMerge.encode(
                                        withWidths,
                                        TableMerge.afterRemoveColumn(
                                            spans, focusedColumn
                                        )
                                    )
                                )
                            }
                        focusedColumn = (focusedColumn - 1).coerceAtLeast(0)
                    }
                ) { Text(stringResource(R.string.table_remove_column)) }
                // Merge the focused cell (or its region) one step
                // right/down; disabled when there is nothing to absorb
                // or the step would steal half of another region.
                // Covered words stay stored and unmerge restores them.
                TextButton(
                    enabled = TableMerge.canMergeRight(
                        spans, focusedRow, focusedColumn, rowCount, columns
                    ),
                    onClick = {
                        TableMerge.mergeRight(
                            spans, focusedRow, focusedColumn, rowCount, columns
                        )?.let { merged ->
                            val anchor = TableMerge.covering(
                                merged, focusedRow, focusedColumn
                            )
                            if (anchor != null) {
                                focusedRow = anchor.row
                                focusedColumn = anchor.column
                            }
                            onDataChange(TableMerge.encode(data, merged))
                        }
                    }
                ) { Text(stringResource(R.string.table_merge_right)) }
                TextButton(
                    enabled = TableMerge.canMergeDown(
                        spans, focusedRow, focusedColumn, rowCount, columns
                    ),
                    onClick = {
                        TableMerge.mergeDown(
                            spans, focusedRow, focusedColumn, rowCount, columns
                        )?.let { merged ->
                            val anchor = TableMerge.covering(
                                merged, focusedRow, focusedColumn
                            )
                            if (anchor != null) {
                                focusedRow = anchor.row
                                focusedColumn = anchor.column
                            }
                            onDataChange(TableMerge.encode(data, merged))
                        }
                    }
                ) { Text(stringResource(R.string.table_merge_down)) }
                TextButton(
                    enabled = TableMerge.covering(
                        spans, focusedRow, focusedColumn
                    ) != null,
                    onClick = {
                        TableMerge.unmerge(
                            spans, focusedRow, focusedColumn, rowCount, columns
                        )?.let { split ->
                            onDataChange(TableMerge.encode(data, split))
                        }
                    }
                ) { Text(stringResource(R.string.table_unmerge)) }
                TextButton(onClick = {
                    Tables.setAlignment(
                        text, table, focusedColumn, Tables.nextAlignment(align)
                    )?.let { onTextChange(it.text) }
                }) {
                    Text(
                        stringResource(
                            R.string.table_align_column,
                            focusedColumn + 1,
                            stringResource(
                                when (align) {
                                    Tables.ColumnAlign.DEFAULT -> R.string.table_align_default
                                    Tables.ColumnAlign.LEFT -> R.string.table_align_left
                                    Tables.ColumnAlign.CENTER -> R.string.table_align_center
                                    Tables.ColumnAlign.RIGHT -> R.string.table_align_right
                                }
                            )
                        )
                    )
                }
                TableColorControls(
                    colors = tableColors,
                    onColors = { next ->
                        onDataChange(Tables.encodeColors(data, next))
                    }
                )
                TextButton(onClick = onMoveUp) {
                    Text(stringResource(R.string.a11y_move_up))
                }
                TextButton(onClick = onMoveDown) {
                    Text(stringResource(R.string.a11y_move_down))
                }
                TextButton(onClick = onDelete) {
                    Text(
                        stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            com.blife_os.bisto.ui.settings.TableContrastNote(colors = tableColors)
        }
    }
    if (!readOnly && !longPressEnabled && !selected) {
        ObjectMenuButton(
            label = objectEditLabel(isTable = true),
            onClick = onSelectRequest,
            modifier = Modifier.align(Alignment.TopEnd)
        )
    }
    }
}

/**
 * Table colour (spec §6 + Phase 3) as a floated list: tapping the control
 * opens a [androidx.compose.material3.DropdownMenu] anchored to it, floating
 * above the editor — never a full page and never an inline expansion that
 * pushes the table around. The list offers style presets and saved styles
 * (apply whole, editable after), the eight colour targets (table/header/
 * cell backgrounds, header/cell text, border, alternate row, selected
 * cell) each opening a floated swatch list, plus save-style, use-as-default
 * and reset. "Custom colour" is the one route into the shared Color Picker
 * dialog, with the pair's contrast context. Content, dimensions and
 * editing state are untouched throughout; every change writes only the
 * block's data field.
 */
@Composable
private fun TableColorControls(
    colors: Tables.TableColors,
    onColors: (Tables.TableColors) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        (context.applicationContext as com.blife_os.bisto.BlifeApplication).preferences
    }
    val savedStyles by prefs.savedTableStyles.collectAsState()
    var menu by remember { mutableStateOf(false) }
    // The target whose floated swatch list is open, if any.
    var listing by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf<String?>(null) }
    var namingStyle by remember { mutableStateOf(false) }

    fun currentOf(target: String): String? = when (target) {
        "header" -> colors.header
        "headerText" -> colors.headerText
        "cellBackground" -> colors.cellBackground
        "border" -> colors.border
        "text" -> colors.text
        "alternateRow" -> colors.alternateRow
        "selectedCell" -> colors.selectedCell
        else -> colors.background
    }

    fun apply(target: String, chosen: String?) {
        onColors(
            when (target) {
                "header" -> colors.copy(header = chosen)
                "headerText" -> colors.copy(headerText = chosen)
                "cellBackground" -> colors.copy(cellBackground = chosen)
                "border" -> colors.copy(border = chosen)
                "text" -> colors.copy(text = chosen)
                "alternateRow" -> colors.copy(alternateRow = chosen)
                "selectedCell" -> colors.copy(selectedCell = chosen)
                else -> colors.copy(background = chosen)
            }
        )
    }

    val targets = listOf(
        "background" to R.string.table_color_background,
        "header" to R.string.table_color_header,
        "headerText" to R.string.table_color_header_text,
        "cellBackground" to R.string.table_color_cell_background,
        "text" to R.string.table_color_cell_text,
        "border" to R.string.table_color_border,
        "alternateRow" to R.string.table_color_alternate_row,
        "selectedCell" to R.string.table_color_selected_cell
    )
    Box {
        TextButton(onClick = { menu = true }) {
            Text(stringResource(R.string.table_color))
        }
        androidx.compose.material3.DropdownMenu(
            expanded = menu,
            onDismissRequest = { menu = false }
        ) {
            androidx.compose.material3.DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.table_style_presets),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                enabled = false,
                onClick = {}
            )
            Tables.TableStylePreset.entries.forEach { preset ->
                androidx.compose.material3.DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                com.blife_os.bisto.ui.settings
                                    .tablePresetLabel(preset)
                            )
                        )
                    },
                    leadingIcon = { TableColorSwatch(preset.colors.header) },
                    onClick = {
                        menu = false
                        onColors(preset.colors)
                    }
                )
            }
            if (savedStyles.isNotEmpty()) {
                androidx.compose.material3.DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(R.string.table_style_saved),
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    enabled = false,
                    onClick = {}
                )
                savedStyles.forEach { style ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(style.name) },
                        leadingIcon = { TableColorSwatch(style.colors.header) },
                        onClick = {
                            menu = false
                            onColors(style.colors)
                        }
                    )
                }
            }
            targets.forEach { (target, label) ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    leadingIcon = { TableColorSwatch(currentOf(target)) },
                    onClick = {
                        menu = false
                        listing = target
                    }
                )
            }
            if (colors.any) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.table_style_save)) },
                    onClick = {
                        menu = false
                        namingStyle = true
                    }
                )
                androidx.compose.material3.DropdownMenuItem(
                    text = {
                        Text(stringResource(R.string.table_style_apply_default))
                    },
                    onClick = {
                        menu = false
                        prefs.setTableDefaultStyle(colors)
                    }
                )
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.table_style_reset)) },
                    onClick = {
                        menu = false
                        // Clears this table's own colours; the Settings
                        // default style (or theme) takes over again.
                        onColors(Tables.TableColors())
                    }
                )
            }
        }
        // The floated swatch list for one target, anchored to the same control
        // and floating above the editor: presets apply immediately, so the
        // common case never opens a dialog over the whole page.
        val listed = listing
        androidx.compose.material3.DropdownMenu(
            expanded = listed != null,
            onDismissRequest = { listing = null }
        ) {
            if (listed != null) {
                val label = targets.first { it.first == listed }.second
                androidx.compose.material3.DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(label),
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    leadingIcon = { TableColorSwatch(currentOf(listed)) },
                    enabled = false,
                    onClick = {}
                )
                // Pale shades for grounds, saturated for borders/text, from the
                // shared picker's own swatch grid so presets and custom agree.
                val grounds = setOf(
                    "background", "header", "cellBackground",
                    "alternateRow", "selectedCell"
                )
                val shade = if (listed in grounds) 1 else 5
                val presets = BlifeColor.swatchRows().drop(1)
                    .mapNotNull { row -> row.getOrNull(shade) }
                presets.chunked(6).forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        row.forEach { hex ->
                            val chosen = BlifeColor.normalize(currentOf(listed)) == hex
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        com.blife_os.bisto.ui.components
                                            .blifeColorOrNull(hex) ?: Color.Transparent
                                    )
                                    .border(
                                        if (chosen) 2.dp else 0.5.dp,
                                        if (chosen) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        CircleShape
                                    )
                                    .semantics { contentDescription = hex }
                                    .clickable {
                                        listing = null
                                        apply(listed, hex)
                                    }
                            )
                        }
                    }
                }
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.color_custom)) },
                    onClick = {
                        listing = null
                        picking = listed
                    }
                )
                if (currentOf(listed) != null) {
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(stringResource(R.string.color_clear_value)) },
                        onClick = {
                            listing = null
                            apply(listed, null)
                        }
                    )
                }
            }
        }
    }
    picking?.let { target ->
        val label = targets.first { it.first == target }.second
        // Pair-aware contrast: text targets check against their ground,
        // ground targets against their ink (ratio is symmetric).
        val (ground, contrastContext) = when (target) {
            "headerText" -> colors.header to
                com.blife_os.bisto.core.Contrast.Context.HEADER_TEXT_ON_HEADER
            "header" -> colors.headerInk to
                com.blife_os.bisto.core.Contrast.Context.HEADER_TEXT_ON_HEADER
            "text" -> colors.cellGround to
                com.blife_os.bisto.core.Contrast.Context.TABLE_TEXT_ON_CELL
            "cellBackground", "alternateRow", "background" -> colors.text to
                com.blife_os.bisto.core.Contrast.Context.TABLE_TEXT_ON_CELL
            "border" -> colors.background to
                com.blife_os.bisto.core.Contrast.Context.BORDER_ON_BACKGROUND
            "selectedCell" -> colors.cellGround to
                com.blife_os.bisto.core.Contrast.Context.SELECTION_ON_BACKGROUND
            else -> null to com.blife_os.bisto.core.Contrast.Context.TEXT_ON_BACKGROUND
        }
        com.blife_os.bisto.ui.components.BlifeColorPickerDialog(
            title = stringResource(label),
            initial = currentOf(target),
            allowClear = true,
            contrastGround = ground,
            contrastContext = contrastContext,
            sampleColors = listOfNotNull(
                colors.background, colors.header, colors.border, colors.text,
                colors.headerText, colors.cellBackground, colors.alternateRow,
                colors.selectedCell
            ),
            onDismiss = { picking = null },
            onDone = { chosen ->
                picking = null
                apply(target, chosen)
            }
        )
    }
    if (namingStyle) {
        var name by remember { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { namingStyle = false },
            title = { Text(stringResource(R.string.table_style_save)) },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.table_style_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.setSavedTableStyles(
                        Tables.withSavedTableStyle(
                            savedStyles,
                            Tables.SavedTableStyle(name, colors)
                        )
                    )
                    namingStyle = false
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { namingStyle = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

/** A target's current colour in the floated list; an empty ring when unset. */
@Composable
private fun TableColorSwatch(hex: String?) {
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(
                com.blife_os.bisto.ui.components.blifeColorOrNull(hex)
                    ?: Color.Transparent
            )
            .border(0.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
    )
}

@Composable
private fun TableCell(
    value: String,
    row: Int,
    column: Int,
    align: Tables.ColumnAlign,
    header: Boolean,
    textColor: Color,
    fontSp: Float,
    lettering: FontFamily,
    readOnly: Boolean,
    requester: FocusRequester,
    onFocused: () -> Unit,
    onValueChange: (String) -> Unit,
    onNext: () -> Unit,
    onDone: () -> Unit,
    /** TalkBack label for a merged anchor; null for a plain cell. */
    mergedLabel: String? = null
) {
    // The draft is what is shown while this cell is being typed in, so storage
    // trimming/escaping a cell never moves the caret or eats a trailing space
    // mid-word. Outside focus the stored cell is the truth.
    var focused by remember(row, column) { mutableStateOf(false) }
    var draft by remember(row, column) { mutableStateOf(value) }
    var lastEmitted by remember(row, column) { mutableStateOf(value) }
    LaunchedEffect(value) {
        // Our own typing echo (trimmed/escaped in storage) must not move the
        // caret; a genuinely external change (undo, sheet edit) replaces the draft.
        if (!focused || value != lastEmitted.trim()) draft = value
    }
    val label = mergedLabel
        ?: stringResource(R.string.table_cell_label, row + 1, column + 1)
    BasicTextField(
        value = if (focused) draft else value,
        onValueChange = { typed ->
            // One line per cell: a line break would break the stored row apart.
            val oneLine = typed.replace("\n", " ").replace("\r", " ")
            draft = oneLine
            lastEmitted = oneLine
            onValueChange(oneLine)
        },
        readOnly = readOnly,
        singleLine = true,
        textStyle = TextStyle(
            color = textColor,
            fontFamily = lettering,
            fontSize = fontSp.sp,
            fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = when (align) {
                Tables.ColumnAlign.DEFAULT -> TextAlign.Start
                Tables.ColumnAlign.LEFT -> TextAlign.Left
                Tables.ColumnAlign.CENTER -> TextAlign.Center
                Tables.ColumnAlign.RIGHT -> TextAlign.Right
            }
        ),
        cursorBrush = SolidColor(textColor),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(
            onNext = { onNext() },
            onDone = { onDone() }
        ),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .semantics { contentDescription = label }
            .focusRequester(requester)
            .onFocusChanged { state ->
                focused = state.isFocused
                if (state.isFocused) {
                    draft = value
                    onFocused()
                }
            }
    )
}

/** The grabbable right edge of a header cell: drag to resize that column. */
@Composable
private fun ColumnResizeHandle(
    column: Int,
    modifier: Modifier = Modifier,
    onDrag: (Int) -> Unit,
    onDragEnd: () -> Unit
) {
    val density = LocalDensity.current
    val label = stringResource(R.string.table_resize_column, column + 1)
    // The detector below is keyed only by column, so it outlives the data it
    // was first composed with: capturing onDrag/onDragEnd directly kept the
    // first composition's `data`, and the second resize of a column started
    // from the widths before the first resize (every column jumping back).
    // Read the callbacks through rememberUpdatedState, as PageCanvasGestures
    // does for the same reason.
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    Box(
        modifier = modifier
            .width(16.dp)
            .height(44.dp)
            .semantics { contentDescription = label }
            .pointerInput(column) {
                var remainder = 0f
                detectHorizontalDragGestures(
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragEnd() },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        // Whole dp steps, keeping the remainder so slow drags count.
                        remainder += with(density) { dragAmount.toDp().value }
                        val whole = remainder.roundToInt()
                        if (whole != 0) {
                            remainder -= whole
                            latestOnDrag(whole)
                        }
                    }
                )
            }
    )
}
