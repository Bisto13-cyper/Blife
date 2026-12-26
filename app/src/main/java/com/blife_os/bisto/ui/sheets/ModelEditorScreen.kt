package com.blife_os.bisto.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.core.ColumnKind
import com.blife_os.bisto.core.ColumnRule
import com.blife_os.bisto.core.Formula
import com.blife_os.bisto.core.SheetColumn
import com.blife_os.bisto.core.SheetModel
import com.blife_os.bisto.core.SheetTheme
import com.blife_os.bisto.core.SpecialKind
import com.blife_os.bisto.core.SpecialRow
import com.blife_os.bisto.core.SpecialRows
import com.blife_os.bisto.core.SheetType

/**
 * A model, opened as a model: its columns and what each one carries, its special rows, and the
 * colours a table built from it starts with.
 *
 * Nothing here is a table of rows. A model stores the shape and the conditions only, so this screen
 * has no grid to type in; the random data that comes later is preview only and never saved.
 */
@Composable
fun ModelEditorScreen(
    start: SheetModel,
    savedThemes: List<SheetTheme> = emptyList(),
    onSave: (SheetModel) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember(start.id) { mutableStateOf(start.name) }
    var description by remember(start.id) { mutableStateOf(start.description) }
    var columns by remember(start.id) { mutableStateOf(start.columns) }
    var specials by remember(start.id) { mutableStateOf(start.specialRows) }
    var theme by remember(start.id) { mutableStateOf(start.theme) }
    var answer by remember { mutableStateOf<String?>(null) }
    var helpOpen by remember { mutableStateOf(false) }
    // Preview data lives here and nowhere else: it is never saved, and leaving the screen loses it.
    var preview by remember { mutableStateOf<List<List<String>>?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 32.dp)
    ) {
        BlifeTopBar(
            title = stringResource(R.string.model_editor_title),
            onBack = onBack,
            extraActions = {
                TextButton(onClick = {
                if (name.isBlank()) {
                    answer = "the model needs a name"
                    return@TextButton
                }
                onSave(
                    start.copy(
                        name = name.trim(),
                        description = description.trim(),
                        columns = columns,
                        specialRows = specials,
                        theme = theme
                    )
                )
                }) { Text(stringResource(R.string.common_save)) }
            }
        )
        answer?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.sheet_model_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(stringResource(R.string.model_description)) },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
        )

        HorizontalDivider(Modifier.padding(vertical = 10.dp))

        // ---------- columns ----------
        Text(stringResource(R.string.model_columns), style = MaterialTheme.typography.titleSmall)
        columns.forEachIndexed { index, column ->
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
                        value = column.name,
                        onValueChange = { typed ->
                            columns = columns.toMutableList().also { it[index] = column.copy(name = typed) }
                        },
                        label = { Text(stringResource(R.string.sheet_column_name)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        columns = columns.filterIndexed { at, _ -> at != index }
                        // A special row that pointed at a column that is gone loses that column.
                        specials = specials.map { row ->
                            row.copy(columns = row.columns.filter { it != index }.map { if (it > index) it - 1 else it })
                        }
                    }) { Text("\u2715", color = MaterialTheme.colorScheme.error) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ColumnKind.entries.forEach { kind ->
                        FilterChip(
                            selected = column.kind == kind,
                            onClick = {
                                columns = columns.toMutableList().also { it[index] = column.copy(kind = kind) }
                            },
                            label = { Text(kind.name.lowercase()) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ColumnRule.entries.forEach { rule ->
                        FilterChip(
                            selected = column.rule == rule,
                            onClick = {
                                columns = columns.toMutableList().also { it[index] = column.copy(rule = rule) }
                            },
                            label = { Text(rule.name.lowercase()) }
                        )
                    }
                }
            }
        }
        TextButton(
            enabled = columns.size < com.blife_os.bisto.core.SheetModels.MAX_COLUMNS,
            onClick = {
                if (columns.size < com.blife_os.bisto.core.SheetModels.MAX_COLUMNS) {
                    columns = columns + SheetColumn(
                        name = "Column " + (columns.size + 1),
                        kind = ColumnKind.TEXT,
                        rule = ColumnRule.ANY
                    )
                }
            }
        ) {
            Text(
                stringResource(R.string.model_add_column) +
                    " (" + columns.size + "/" + com.blife_os.bisto.core.SheetModels.MAX_COLUMNS + ")"
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 10.dp))

        // ---------- special rows ----------
        Text(stringResource(R.string.model_special_rows), style = MaterialTheme.typography.titleSmall)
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
                    Text(
                        text = SpecialRows.label(row),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        specials = specials.filterIndexed { at, _ -> at != index }
                    }) { Text("\u2715", color = MaterialTheme.colorScheme.error) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpecialKind.entries.forEach { kind ->
                        FilterChip(
                            selected = row.kind == kind,
                            onClick = {
                                // A shortcut fills the expression in; it never locks the row. If he
                                // has already written his own expression it is left alone.
                                val wasTemplate = row.expression.isBlank() ||
                                    row.expression == SpecialRows.template(row.kind, row.columns.firstOrNull()?.plus(1) ?: 1)
                                specials = specials.toMutableList().also {
                                    it[index] = row.copy(
                                        kind = kind,
                                        expression = if (wasTemplate) {
                                            SpecialRows.template(kind, row.columns.firstOrNull()?.plus(1) ?: 1)
                                        } else {
                                            row.expression
                                        }
                                    )
                                }
                            },
                            label = { Text(kind.name.lowercase()) }
                        )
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
                                specials = specials.toMutableList().also {
                                    it[index] = row.copy(columns = next.sorted())
                                }
                            },
                            label = { Text(column.name.ifBlank { "#" + (columnIndex + 1) }) }
                        )
                    }
                }
                run {
                    // Every row shows its expression, whatever shortcut made it: a Sum row is a
                    // SUM(...) he can open, read and edit, not a hidden operation.
                    // The caret matters: he writes a formula and then jumps back into the middle of
                    // it, so the menu has to follow the slash nearest the cursor, not the last one.
                    var field by remember(index, row.formula, row.expression) {
                        mutableStateOf(
                            androidx.compose.ui.text.input.TextFieldValue(
                                if (row.formula.isNotBlank()) row.formula else row.expression,
                                androidx.compose.ui.text.TextRange(row.formula.length)
                            )
                        )
                    }
                    val check = Formula.check(row.formula, columns.map { it.name })
                    OutlinedTextField(
                        value = field,
                        onValueChange = { typed ->
                            field = typed
                            specials = specials.toMutableList().also {
                                it[index] = row.copy(formula = typed.text)
                            }
                        },
                        label = { Text(stringResource(R.string.model_formula)) },
                        placeholder = { Text("{Column} + 2") },
                        singleLine = true,
                        isError = check !is Formula.Check.Ok,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    )
                    // A slash offers the columns and the functions, narrowed by what is typed
                    // between it and the caret.
                    val caret = field.selection.start.coerceIn(0, field.text.length)
                    val slash = field.text.lastIndexOf('/', (caret - 1).coerceAtLeast(0))
                    val typed = if (slash >= 0) field.text.substring(slash + 1, caret) else ""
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
                                            field.text,
                                            caret,
                                            suggestion
                                        )
                                        field = androidx.compose.ui.text.input.TextFieldValue(
                                            edit.text,
                                            androidx.compose.ui.text.TextRange(edit.selectionStart)
                                        )
                                        specials = specials.toMutableList().also {
                                            it[index] = row.copy(formula = edit.text, expression = edit.text)
                                        }
                                    }) { Text(suggestion) }
                                }
                        }
                    }
                    if (check is Formula.Check.Problem) {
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
            specials = specials + SpecialRow(
                kind = SpecialKind.SUM,
                columns = emptyList(),
                expression = SpecialRows.template(SpecialKind.SUM, 1)
            )
        }) { Text(stringResource(R.string.model_add_special)) }

        HorizontalDivider(Modifier.padding(vertical = 10.dp))

        Text(stringResource(R.string.sheet_theme_title), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.size(4.dp))
        SheetThemeEditor(
            theme = theme,
            saved = savedThemes,
            onTheme = { theme = it },
            onApplySaved = { theme = it }
        )

        HorizontalDivider(Modifier.padding(vertical = 10.dp))

        // ---------- preview ----------
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.model_preview),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { preview = randomTable(columns) }) {
                Text(stringResource(R.string.model_preview_make))
            }
            if (preview != null) {
                TextButton(onClick = { preview = null }) {
                    Text(stringResource(R.string.model_preview_clear))
                }
            }
        }
        Text(
            text = stringResource(R.string.model_preview_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        preview?.let { table ->
            Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    columns.forEach { column ->
                        Text(
                            text = column.name.ifBlank { "-" },
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                table.forEach { cells ->
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        cells.forEach { cell ->
                            Text(
                                text = cell,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                specials.forEach { row ->
                    val value = SpecialRows.value(row, table)
                    if (value.isNotBlank()) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                            Text(
                                text = SpecialRows.label(row) + ": " + value,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        TextButton(onClick = { helpOpen = true }) {
            Text(stringResource(R.string.formula_help_title))
        }
    }

    if (helpOpen) {
        FormulaHelpDialog(onDismiss = { helpOpen = false })
    }
}

/**
 * Temporary numbers to look at, made up on the spot and thrown away when the screen closes.
 * Nothing here is written anywhere: a model stores the shape, never rows.
 */
private fun randomTable(columns: List<SheetColumn>): List<List<String>> {
    val random = java.util.Random()
    return List(5) {
        columns.map { column ->
            when (column.kind) {
                ColumnKind.NUMBER, ColumnKind.WEIGHT -> (random.nextInt(101)).toString()
                ColumnKind.TEXT -> listOf("A", "B", "C", "D", "E")[random.nextInt(5)]
                else -> (random.nextInt(101)).toString()
            }
        }
    }
}
