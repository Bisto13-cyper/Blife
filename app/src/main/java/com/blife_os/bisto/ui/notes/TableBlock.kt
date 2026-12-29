package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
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
 * Next key walks the cells. The controls under the grid act on the focused
 * cell's row/column. Dragging a header cell's right edge resizes that column.
 * While a finger is on the grid, [onTouchActive] tells the canvas not to turn
 * the page, so scrolling a wide table or resizing a column cannot flip pages.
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
    onTouchActive: (Boolean) -> Unit = {}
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
    val focusManager = LocalFocusManager.current
    val cellRequesters = remember { mutableMapOf<Pair<Int, Int>, FocusRequester>() }
    // Table colours (spec §6), stored in the block's data beside the
    // widths. Each target is independent; unset keeps the theme's.
    val tableColors = remember(data) { Tables.parseColors(data) }
    val outline = com.blife_os.bisto.ui.components.blifeColorOrNull(tableColors.border)
        ?: MaterialTheme.colorScheme.outline
    val headerGround = com.blife_os.bisto.ui.components
        .blifeColorOrNull(tableColors.header)
        ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val bodyGround = com.blife_os.bisto.ui.components
        .blifeColorOrNull(tableColors.background)
    val cellTextColor = com.blife_os.bisto.ui.components
        .blifeColorOrNull(tableColors.text) ?: textColor
    val focusedGround = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)

    // Lines around the table inside the same block (rare, hand-written): kept in
    // storage by every edit and shown, never silently swallowed by the grid.
    val allLines = text.split("\n")
    val before = allLines.take(table.startLine).joinToString("\n").trim()
    val after = allLines.drop(table.endLine + 1).joinToString("\n").trim()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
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
            Column(
                modifier = Modifier.border(1.dp, outline)
            ) {
                for (row in 0 until rowCount) {
                    Row {
                        for (column in 0 until columns) {
                            val cell = table.cell(row, column)
                            val align = table.alignment(column)
                            val isFocusedCell = !readOnly &&
                                row == focusedRow && column == focusedColumn
                            Box(
                                modifier = Modifier
                                    .width((widths.getOrElse(column) {
                                        Tables.DEFAULT_COLUMN_WIDTH_DP
                                    }).dp)
                                    .heightIn(min = 44.dp)
                                    .border(0.5.dp, outline.copy(alpha = 0.65f))
                                    .background(
                                        when {
                                            isFocusedCell -> focusedGround
                                            row == 0 -> headerGround
                                            else -> bodyGround ?: Color.Transparent
                                        }
                                    )
                            ) {
                                TableCell(
                                    value = cell,
                                    row = row,
                                    column = column,
                                    align = align,
                                    header = row == 0,
                                    textColor = cellTextColor,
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
                                    },
                                    onValueChange = { typed ->
                                        Tables.setCell(text, table, row, column, typed)
                                            ?.let { onTextChange(it.text) }
                                    },
                                    onNext = {
                                        val (nextRow, nextColumn) =
                                            Tables.nextCell(table, row, column)
                                        cellRequesters[nextRow to nextColumn]
                                            ?.let { runCatching { it.requestFocus() } }
                                    },
                                    onDone = { focusManager.clearFocus() }
                                )
                                if (row == 0 && !readOnly) {
                                    ColumnResizeHandle(
                                        column = column,
                                        modifier = Modifier.align(Alignment.CenterEnd),
                                        onDrag = { deltaDp ->
                                            val current = dragWidths
                                                ?: Tables.parseWidths(data, columns)
                                            dragWidths = current.mapIndexed { index, width ->
                                                if (index == column) {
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
        if (!readOnly) {
            val align = table.alignment(focusedColumn)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                TextButton(onClick = {
                    onTextChange(Tables.addRow(text, table, focusedRow).text)
                }) { Text(stringResource(R.string.table_add_row)) }
                TextButton(onClick = {
                    onDataChange(
                        Tables.encodeWidths(
                            data,
                            Tables.widthsAfterAdd(
                                Tables.parseWidths(data, columns), focusedColumn + 1
                            )
                        )
                    )
                    onTextChange(Tables.addColumn(text, table, focusedColumn).text)
                }) { Text(stringResource(R.string.table_add_column)) }
                TextButton(
                    enabled = rowCount > 1 && focusedRow > 0,
                    onClick = {
                        Tables.removeRow(text, table, focusedRow)
                            ?.let { onTextChange(it.text) }
                        focusedRow = (focusedRow - 1).coerceAtLeast(0)
                    }
                ) { Text(stringResource(R.string.table_remove_row)) }
                TextButton(
                    enabled = columns > 1,
                    onClick = {
                        onDataChange(
                            Tables.encodeWidths(
                                data,
                                Tables.widthsAfterRemove(
                                    Tables.parseWidths(data, columns), focusedColumn
                                )
                            )
                        )
                        Tables.removeColumn(text, table, focusedColumn)
                            ?.let { onTextChange(it.text) }
                        focusedColumn = (focusedColumn - 1).coerceAtLeast(0)
                    }
                ) { Text(stringResource(R.string.table_remove_column)) }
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
            }
        }
    }
}

/**
 * Table colour (spec §6) as a floated list: tapping the control opens a
 * [androidx.compose.material3.DropdownMenu] anchored to it, floating above the
 * editor — never a full page and never an inline expansion that pushes the
 * table around. The first list names the target (background, header row,
 * borders, text) with its current colour as a swatch; choosing one opens a
 * second floated list, still anchored to the same control, where a preset
 * swatch applies to that target at once and only that target changes.
 * "Custom colour" is the one route into the shared Color Picker dialog, and
 * clearing a target (or all of them) is in the list too. Content, dimensions
 * and editing state are untouched throughout.
 */
@Composable
private fun TableColorControls(
    colors: Tables.TableColors,
    onColors: (Tables.TableColors) -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    // The target whose floated swatch list is open, if any.
    var listing by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf<String?>(null) }

    fun currentOf(target: String): String? = when (target) {
        "header" -> colors.header
        "border" -> colors.border
        "text" -> colors.text
        else -> colors.background
    }

    fun apply(target: String, chosen: String?) {
        onColors(
            when (target) {
                "header" -> colors.copy(header = chosen)
                "border" -> colors.copy(border = chosen)
                "text" -> colors.copy(text = chosen)
                else -> colors.copy(background = chosen)
            }
        )
    }

    val targets = listOf(
        "background" to R.string.table_color_background,
        "header" to R.string.table_color_header,
        "border" to R.string.table_color_border,
        "text" to R.string.table_color_text
    )
    Box {
        TextButton(onClick = { menu = true }) {
            Text(stringResource(R.string.table_color))
        }
        androidx.compose.material3.DropdownMenu(
            expanded = menu,
            onDismissRequest = { menu = false }
        ) {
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
                    text = { Text(stringResource(R.string.table_color_clear)) },
                    onClick = {
                        menu = false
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
                val shade = if (listed == "border" || listed == "text") 5 else 1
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
        val (titleRes, current) = when (target) {
            "header" -> R.string.table_color_header to colors.header
            "border" -> R.string.table_color_border to colors.border
            "text" -> R.string.table_color_text to colors.text
            else -> R.string.table_color_background to colors.background
        }
        com.blife_os.bisto.ui.components.BlifeColorPickerDialog(
            title = stringResource(titleRes),
            initial = current,
            allowClear = true,
            contrastGround = if (target == "text") {
                colors.background ?: colors.header
            } else {
                null
            },
            sampleColors = listOfNotNull(
                colors.background, colors.header, colors.border, colors.text
            ),
            onDismiss = { picking = null },
            onDone = { chosen ->
                picking = null
                apply(target, chosen)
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
    onDone: () -> Unit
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
    val label = stringResource(R.string.table_cell_label, row + 1, column + 1)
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
            .fillMaxWidth()
            .heightIn(min = 44.dp)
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
