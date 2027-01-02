package com.blife_os.bisto.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Formula
import com.blife_os.bisto.core.PercentMode
import com.blife_os.bisto.core.SheetColumn
import com.blife_os.bisto.core.SpecialKind
import com.blife_os.bisto.core.SpecialRow
import com.blife_os.bisto.core.SpecialRows

/**
 * The special-rows editor, shared by the model editor and a sheet's own settings so a
 * row behaves identically wherever it is edited. The expression is the row: shortcuts
 * only fill it in, and typing edits both fields together so what is shown is what is
 * saved and worked out.
 */
@Composable
internal fun SpecialRowsEditor(
    specials: List<SpecialRow>,
    columns: List<SheetColumn>,
    onChange: (List<SpecialRow>) -> Unit
) {
    specials.forEachIndexed { index, row ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = row.label,
                    onValueChange = { typed ->
                        onChange(specials.toMutableList().also { if (index in it.indices) it[index] = row.copy(label = typed) })
                    },
                    label = { Text(stringResource(R.string.model_label)) },
                    placeholder = { Text(SpecialRows.defaultLabel(row.kind)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    onChange(specials.filterIndexed { at, _ -> at != index })
                }) { Text("✕", color = MaterialTheme.colorScheme.error) }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SpecialKind.entries.forEach { kind ->
                    FilterChip(
                        selected = row.kind == kind,
                        onClick = {
                            val firstName = columns.getOrNull(
                                row.columns.firstOrNull() ?: 0
                            )?.name ?: "Column"
                            val wasTemplate = row.expression.isBlank() ||
                                row.expression == SpecialRows.template(row.kind, firstName) ||
                                row.expression == SpecialRows.template(
                                    row.kind, row.columns.firstOrNull()?.plus(1) ?: 1
                                )
                            onChange(specials.toMutableList().also {
                                if (index in it.indices) it[index] = row.copy(
                                    kind = kind,
                                    unknownKind = "",
                                    expression = if (wasTemplate) {
                                        SpecialRows.template(kind, firstName)
                                    } else {
                                        row.expression
                                    }
                                )
                            })
                        },
                        label = { Text(kind.name.lowercase()) }
                    )
                }
            }
            if (row.kind == SpecialKind.PERCENT) {
                Text(
                    text = stringResource(R.string.model_percent_mode),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PercentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = row.percentMode == mode,
                            onClick = {
                                onChange(specials.toMutableList().also {
                                    if (index in it.indices) it[index] = row.copy(percentMode = mode)
                                })
                            },
                            label = { Text(mode.name.lowercase()) }
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.model_columns_it_reads),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                columns.forEachIndexed { columnIndex, column ->
                    FilterChip(
                        selected = columnIndex in row.columns,
                        onClick = {
                            val next = if (columnIndex in row.columns) row.columns - columnIndex
                            else row.columns + columnIndex
                            onChange(specials.toMutableList().also {
                                if (index in it.indices) it[index] = row.copy(columns = next.sorted())
                            })
                        },
                        label = { Text(column.name.ifBlank { "#" + (columnIndex + 1) }) }
                    )
                }
            }
            run {
                var field by remember(index) {
                    val shown = Formula.toDisplay(
                        row.expression.ifBlank { row.formula }, columns
                    )
                    mutableStateOf(TextFieldValue(shown, TextRange(shown.length)))
                }
                val check = Formula.checkColumns(field.text, columns)
                OutlinedTextField(
                    value = field,
                    onValueChange = { typed ->
                        field = typed
                        onChange(specials.toMutableList().also {
                            if (index in it.indices) it[index] = row.copy(formula = typed.text, expression = typed.text)
                        })
                    },
                    label = { Text(stringResource(R.string.model_formula)) },
                    placeholder = { Text("{Column} + 2") },
                    singleLine = true,
                    isError = check !is Formula.Check.Ok,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )
                val caret = field.selection.start.coerceIn(0, field.text.length)
                val slash = if (caret == 0) -1
                    else field.text.lastIndexOf('/', caret - 1)
                val typed = if (slash in 0 until caret) {
                    field.text.substring(slash + 1, caret)
                } else {
                    ""
                }
                if (slash >= 0 && !typed.contains(' ')) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        com.blife_os.bisto.core.FormulaHelp
                            .suggestions(typed, columns.map { it.name })
                            .take(8)
                            .forEach { suggestion ->
                                TextButton(onClick = {
                                    val edit = com.blife_os.bisto.core.FormulaHelp.replaceSlash(
                                        field.text, caret, suggestion
                                    )
                                    field = TextFieldValue(edit.text, TextRange(edit.selectionStart))
                                    onChange(specials.toMutableList().also {
                                        if (index in it.indices) it[index] = row.copy(formula = edit.text, expression = edit.text)
                                    })
                                }) { Text(suggestion) }
                            }
                    }
                }
                if (check is Formula.Check.Problem &&
                    !(check.reason == Formula.Issue.EMPTY && row.kind != SpecialKind.FORMULA)
                ) {
                    Text(
                        text = when (check.reason) {
                            Formula.Issue.UNKNOWN_COLUMN -> "column " + check.detail + " does not exist"
                            Formula.Issue.MISSING_BRACKET -> "a bracket is missing"
                            Formula.Issue.UNKNOWN_FUNCTION -> "there is no function called " + check.detail
                            Formula.Issue.EMPTY -> "write a formula first"
                            else -> "this formula cannot be worked out"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
    TextButton(onClick = {
        onChange(
            specials + SpecialRow(
                kind = SpecialKind.SUM,
                columns = if (columns.isEmpty()) emptyList() else listOf(0),
                expression = SpecialRows.template(
                    SpecialKind.SUM, columns.firstOrNull()?.name ?: "Column"
                )
            )
        )
    }) { Text(stringResource(R.string.model_add_special)) }
}
