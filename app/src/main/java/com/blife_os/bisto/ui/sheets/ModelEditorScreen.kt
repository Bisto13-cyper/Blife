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
    onSave: (SheetModel, (com.blife_os.bisto.core.SheetModels.SaveResult) -> Unit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember(start.id) { mutableStateOf(start.name) }
    var description by remember(start.id) { mutableStateOf(start.description) }
    var columns by remember(start.id) {
        mutableStateOf(com.blife_os.bisto.core.SheetCodec.ensureIds(start.columns))
    }
    var rules by remember(start.id) { mutableStateOf(start.rules) }
    var rulesOpen by remember { mutableStateOf(false) }
    var specials by remember(start.id) { mutableStateOf(start.specialRows) }
    var theme by remember(start.id) { mutableStateOf(start.theme) }
    var type by remember(start.id) { mutableStateOf(start.type) }
    var restrict by remember(start.id) { mutableStateOf(start.restrictScores) }
    var bands by remember(start.id) { mutableStateOf(start.bands) }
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
                onSave(
                    start.copy(
                        name = name.trim(),
                        description = description.trim(),
                        type = type,
                        columns = columns,
                        bands = bands,
                        restrictScores = restrict,
                        specialRows = specials.map { special ->
                            special.copy(
                                expression = com.blife_os.bisto.core.Formula
                                    .toStored(special.expression, columns),
                                formula = com.blife_os.bisto.core.Formula
                                    .toStored(special.formula, columns),
                                columnIds = special.columns.mapNotNull {
                                    columns.getOrNull(it)?.id
                                }
                            )
                        },
                        theme = theme,
                        rules = rules
                    )
                ) { result ->
                    answer = when (result) {
                        is com.blife_os.bisto.core.SheetModels.SaveResult.Saved -> null
                        is com.blife_os.bisto.core.SheetModels.SaveResult.NeedsOverwrite ->
                            "a saved model already has that name"
                        is com.blife_os.bisto.core.SheetModels.SaveResult.Refused -> when (result.reason) {
                            com.blife_os.bisto.core.SheetModels.Refusal.EMPTY -> "the model needs a name"
                            com.blife_os.bisto.core.SheetModels.Refusal.TOO_LONG -> "that name is too long"
                            com.blife_os.bisto.core.SheetModels.Refusal.DUPLICATE ->
                                "another model already has that name"
                            com.blife_os.bisto.core.SheetModels.Refusal.NO_COLUMNS,
                            com.blife_os.bisto.core.SheetModels.Refusal.EMPTY_SHEET ->
                                "a model needs at least one column"
                            com.blife_os.bisto.core.SheetModels.Refusal.TOO_MANY_COLUMNS ->
                                "a model can hold at most 20 columns"
                            com.blife_os.bisto.core.SheetModels.Refusal.SAME_SHAPE ->
                                "an identical model already exists"
                        }
                    }
                }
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

        Text(stringResource(R.string.model_type), style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SheetType.entries.forEach { option ->
                FilterChip(
                    selected = type == option,
                    onClick = { type = option },
                    label = { Text(option.name.lowercase()) }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.sheet_restrict_title),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            androidx.compose.material3.Switch(checked = restrict, onCheckedChange = { restrict = it })
        }
        Text(stringResource(R.string.sheet_band_settings), style = MaterialTheme.typography.titleSmall)
        BandEditor(bands = bands, onBands = { bands = it })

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
                            columns = columns.toMutableList().also { if (index in it.indices) it[index] = column.copy(name = typed) }
                        },
                        label = { Text(stringResource(R.string.sheet_column_name)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = index > 0,
                        onClick = {
                            val (moved, movedSpecials) = com.blife_os.bisto.core.SheetModelOps
                                .moveColumnRefs(columns, specials, index, index - 1)
                            columns = moved; specials = movedSpecials
                        }
                    ) { Text("↑") }
                    TextButton(
                        enabled = index < columns.lastIndex,
                        onClick = {
                            val (moved, movedSpecials) = com.blife_os.bisto.core.SheetModelOps
                                .moveColumnRefs(columns, specials, index, index + 1)
                            columns = moved; specials = movedSpecials
                        }
                    ) { Text("↓") }
                    TextButton(onClick = {
                        val deleted = com.blife_os.bisto.core.SheetModelOps.deleteColumn(
                            columns, emptyList(), specials, index
                        )
                        if (deleted != null) {
                            columns = deleted.first; specials = deleted.third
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
                                columns = columns.toMutableList().also { if (index in it.indices) it[index] = column.copy(kind = kind, unknownKind = "") }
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
                                columns = columns.toMutableList().also {
                                    if (index in it.indices) it[index] = column.copy(rule = rule, unknownRule = "")
                                }
                            },
                            label = { Text(rule.name.lowercase()) }
                        )
                    }
                }
                if (column.rule == ColumnRule.CHOICES) {
                    OutlinedTextField(
                        value = column.choices.joinToString(", "),
                        onValueChange = { typed ->
                            columns = columns.toMutableList().also {
                                if (index in it.indices) it[index] = column.copy(
                                    choices = typed.split(",").map { part -> part.trim() }
                                        .filter { part -> part.isNotEmpty() }
                                )
                            }
                        },
                        label = { Text(stringResource(R.string.sheet_column_choices)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (column.kind == ColumnKind.FORMULA) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        com.blife_os.bisto.core.FormulaOp.entries.forEach { op ->
                            FilterChip(
                                selected = column.formulaOp == op,
                                onClick = {
                                    columns = columns.toMutableList().also {
                                        if (index in it.indices) it[index] = column.copy(formulaOp = op, unknownOp = "")
                                    }
                                },
                                label = { Text(op.name.lowercase()) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        columns.forEachIndexed { sourceIndex, source ->
                            if (sourceIndex != index) {
                                FilterChip(
                                    selected = sourceIndex in column.formula,
                                    onClick = {
                                        val next = if (sourceIndex in column.formula) {
                                            column.formula - sourceIndex
                                        } else {
                                            column.formula + sourceIndex
                                        }
                                        columns = columns.toMutableList().also {
                                            if (index in it.indices) it[index] = column.copy(formula = next.sorted())
                                        }
                                    },
                                    label = { Text(source.name.ifBlank { "#" + (sourceIndex + 1) }) }
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = column.wordRule?.min?.toString().orEmpty(),
                        onValueChange = { typed ->
                            val min = typed.toDoubleOrNull()?.takeIf { it.isFinite() }
                            columns = columns.toMutableList().also {
                                if (index in it.indices) it[index] = column.copy(
                                    wordRule = if (min != null && column.wordRule?.word.orEmpty().isNotBlank()) {
                                        com.blife_os.bisto.core.WordRule(min, column.wordRule?.word.orEmpty())
                                    } else if (min != null) {
                                        com.blife_os.bisto.core.WordRule(min, "")
                                    } else {
                                        null
                                    }
                                )
                            }
                        },
                        label = { Text(stringResource(R.string.model_word_rule)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = column.wordRule?.word.orEmpty(),
                        onValueChange = { typed ->
                            columns = columns.toMutableList().also {
                                if (index in it.indices) it[index] = column.copy(
                                    wordRule = if (typed.isBlank()) null else com.blife_os.bisto.core.WordRule(
                                        column.wordRule?.min ?: 0.0, typed
                                    )
                                )
                            }
                        },
                        label = { Text(stringResource(R.string.model_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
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
        SpecialRowsEditor(specials = specials, columns = columns, onChange = { specials = it })
        TextButton(onClick = { rulesOpen = true }) {
            Text(stringResource(R.string.sheet_rules))
        }
        if (rulesOpen) {
            SheetRulesDialog(
                rules = rules,
                columns = columns,
                onChange = { rules = it },
                onDismiss = { rulesOpen = false }
            )
        }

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
                    val value = SpecialRows.value(row, table, columns)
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
