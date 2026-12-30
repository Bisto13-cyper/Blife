package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Tables
import com.blife_os.bisto.core.TextEdit

/**
 * The table, opened as a table.
 *
 * A bar between words is a fine thing to store and a bad thing to type on a phone, so the sheet
 * gives every cell a field of its own: tapping a cell edits it, the keyboard's next key walks the
 * cells in reading order, and rows and columns are added or taken away with buttons instead of by
 * counting pipes. Every change is written back into the page as Markdown straight away, so the
 * table on the page and the table here are never two different things.
 *
 * With the caret outside any table the sheet asks for a size and writes a new one.
 *
 * Merged cells are edited here as the stored cells they are (a covered
 * cell's words are visible and editable in the sheet); merging itself
 * lives in the table's contextual toolbar. Structure changes here move
 * the merge spans with their cells via [onTableData], exactly like the
 * grid's own toolbar, so a sheet edit can never leave spans pointing
 * at the wrong cells.
 */
@Composable
fun TableEditorContent(
    text: String,
    caret: Int,
    onEdit: (TextEdit, Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** The table block's data (merge spans, widths, colours). */
    tableData: String = "",
    /** Structure changed: the block data with spans moved to match. */
    onTableData: (String) -> Unit = {}
) {
    val table = Tables.tableAt(text, caret)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        if (table == null) {
            NewTable(
                onCreate = { rows, columns ->
                    onEdit(Tables.create(text, caret, rows, columns), true)
                },
                onDismiss = onDismiss
            )
            return@Column
        }

        val focusManager = LocalFocusManager.current
        // Which cell the finger is in, and what has been typed into it. The draft is shown while
        // the cell is focused so the caret never jumps to the end on every letter.
        var focusedCell by remember { mutableStateOf(-1) }
        var draft by remember { mutableStateOf("") }
        val columns = table.columns
        val rowCount = table.rowCount
        val spans = com.blife_os.bisto.core.TableMerge.sanitise(
            com.blife_os.bisto.core.TableMerge.parse(tableData),
            rowCount, columns
        )
        fun moveSpans(next: List<com.blife_os.bisto.core.CellSpan>) {
            if (next != spans) {
                onTableData(
                    com.blife_os.bisto.core.TableMerge.encode(tableData, next)
                )
            }
        }
        // Row/column controls act on the cell being edited, not always the last one.
        val focusedRow = if (focusedCell >= 0 && columns > 0) {
            (focusedCell / columns).coerceIn(0, (rowCount - 1).coerceAtLeast(0))
        } else {
            rowCount - 1
        }
        val focusedColumn = if (focusedCell >= 0 && columns > 0) {
            (focusedCell % columns).coerceIn(0, columns - 1)
        } else {
            columns - 1
        }

        Text(
            text = stringResource(R.string.table_edit_title),
            style = MaterialTheme.typography.titleMedium
        )
        // One horizontal scroller for the whole grid, so every row moves together and the
        // columns stay lined up on a narrow screen instead of each row scrolling alone.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(top = 6.dp)
        ) {
            for (row in 0 until rowCount) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (column in 0 until columns) {
                        val index = row * columns + column
                        val cell = table.cell(row, column)
                        val shown = if (focusedCell == index) draft else cell
                        OutlinedTextField(
                            value = shown,
                            onValueChange = { typed ->
                                draft = typed
                                focusedCell = index
                                Tables.setCell(text, table, row, column, typed)?.let { onEdit(it, false) }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                textAlign = when (table.alignment(column)) {
                                    Tables.ColumnAlign.DEFAULT -> TextAlign.Start
                                    Tables.ColumnAlign.LEFT -> TextAlign.Left
                                    Tables.ColumnAlign.CENTER -> TextAlign.Center
                                    Tables.ColumnAlign.RIGHT -> TextAlign.Right
                                }
                            ),
                            label = {
                                Text(
                                    text = if (row == 0) stringResource(R.string.table_column_label, column + 1)
                                    else "${row + 1}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Next) },
                                onDone = { focusManager.clearFocus() }
                            ),
                            modifier = Modifier
                                .width(150.dp)
                                .onFocusChanged { state ->
                                    if (state.isFocused) {
                                        focusedCell = index
                                        draft = cell
                                    } else if (focusedCell == index) {
                                        focusedCell = -1
                                    }
                                }
                        )
                    }
                }
            }
        }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextButton(onClick = {
                focusedCell = -1
                focusManager.clearFocus()
                onEdit(Tables.addRow(text, table, focusedRow), true)
                moveSpans(
                    com.blife_os.bisto.core.TableMerge.afterAddRow(
                        spans, (focusedRow + 1).coerceIn(1, rowCount)
                    )
                )
            }) { Text(stringResource(R.string.table_add_row)) }
            TextButton(onClick = {
                focusedCell = -1
                focusManager.clearFocus()
                onEdit(Tables.addColumn(text, table, focusedColumn), true)
                moveSpans(
                    com.blife_os.bisto.core.TableMerge.afterAddColumn(
                        spans, focusedColumn + 1
                    )
                )
            }) { Text(stringResource(R.string.table_add_column)) }
            TextButton(
                enabled = rowCount > 1 && focusedRow > 0,
                onClick = {
                    focusedCell = -1
                    focusManager.clearFocus()
                    Tables.removeRow(text, table, focusedRow)?.let {
                        onEdit(it, true)
                        moveSpans(
                            com.blife_os.bisto.core.TableMerge
                                .afterRemoveRow(spans, focusedRow)
                        )
                    }
                }
            ) { Text(stringResource(R.string.table_remove_row)) }
            TextButton(
                enabled = columns > 1,
                onClick = {
                    focusedCell = -1
                    focusManager.clearFocus()
                    Tables.removeColumn(text, table, focusedColumn)?.let {
                        onEdit(it, true)
                        moveSpans(
                            com.blife_os.bisto.core.TableMerge
                                .afterRemoveColumn(spans, focusedColumn)
                        )
                    }
                }
            ) { Text(stringResource(R.string.table_remove_column)) }
            TextButton(onClick = {
                val align = table.alignment(focusedColumn)
                Tables.setAlignment(
                    text, table, focusedColumn, Tables.nextAlignment(align)
                )?.let { onEdit(it, true) }
            }) {
                Text(
                    stringResource(
                        R.string.table_align_column,
                        focusedColumn + 1,
                        stringResource(
                            when (table.alignment(focusedColumn)) {
                                Tables.ColumnAlign.DEFAULT -> R.string.table_align_default
                                Tables.ColumnAlign.LEFT -> R.string.table_align_left
                                Tables.ColumnAlign.CENTER -> R.string.table_align_center
                                Tables.ColumnAlign.RIGHT -> R.string.table_align_right
                            }
                        )
                    )
                )
            }
        }
        TextButton(onClick = {
            focusManager.clearFocus()
            onDismiss()
        }) { Text(stringResource(R.string.table_done)) }
    }
}

@Composable
private fun NewTable(onCreate: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    var rows by remember { mutableStateOf(3) }
    var columns by remember { mutableStateOf(2) }
    Text(
        text = stringResource(R.string.table_new_title),
        style = MaterialTheme.typography.titleMedium
    )
    Text(
        text = stringResource(R.string.table_new_body),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
    )
    Text(stringResource(R.string.table_rows), style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..8).forEach { count ->
            FilterChip(
                selected = rows == count,
                onClick = { rows = count },
                label = { Text("$count") }
            )
        }
    }
    Text(
        text = stringResource(R.string.table_columns),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 8.dp)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..6).forEach { count ->
            FilterChip(
                selected = columns == count,
                onClick = { columns = count },
                label = { Text("$count") }
            )
        }
    }
    Row(modifier = Modifier.padding(top = 12.dp)) {
        TextButton(onClick = { onCreate(rows, columns) }) {
            Text(stringResource(R.string.table_create))
        }
        TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.common_cancel))
        }
    }
}
