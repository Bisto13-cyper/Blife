package com.blife_os.bisto.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BandColor
import com.blife_os.bisto.core.ColorBand
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.core.SheetType
import com.blife_os.bisto.data.entity.SheetEntity
import com.blife_os.bisto.data.entity.SheetRowEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.rememberImagePicker
import com.blife_os.bisto.ui.components.UriImage

private fun bandColor(color: BandColor): Color = when (color) {
    BandColor.RED -> Color(0xFFE4574F)
    BandColor.AMBER -> Color(0xFFE7B24B)
    BandColor.BLUE -> Color(0xFF5B8DEF)
    BandColor.GREEN -> Color(0xFF4CB782)
    BandColor.PURPLE -> Color(0xFF9B7BE0)
    BandColor.TEAL -> Color(0xFF3FB3A6)
}

@Composable
fun SheetEditorScreen(
    sheetId: Long,
    onBack: () -> Unit,
    viewModel: SheetEditorViewModel = viewModel()
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val preferences = (context.applicationContext as com.blife_os.bisto.BlifeApplication).preferences
    val features by preferences.features.collectAsStateWithLifecycle()
    val sheet by viewModel.sheet.collectAsStateWithLifecycle()
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    var editingBands by remember { mutableStateOf(false) }
    var addingColumn by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }

    LaunchedEffect(sheetId) { viewModel.load(sheetId) }

    val current = sheet
    val columns = SheetCodec.decodeStrings(current?.columnsJson)
    val bands = SheetCodec.decodeBands(current?.bandsJson)
    val pickCover = rememberImagePicker { uri -> viewModel.setCover(uri) }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = current?.title?.ifBlank { stringResource(R.string.sheets_title) }
                    ?: stringResource(R.string.sheets_title),
                subtitle = current?.let { typeLabel(it.type) },
                onBack = onBack,
                extraActions = {
                    if (current?.type == SheetType.EXAMES) {
                        IconButton(onClick = { editingBands = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.sheet_band_settings))
                        }
                    }
                    IconButton(onClick = { confirmingDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.sheet_delete))
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (current != null) {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.addRow() },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.sheet_add_row)) }
                )
            }
        }
    ) { padding ->
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp
            )
        ) {
            item {
                SheetHeader(
                    sheet = current,
                    onTitle = viewModel::setTitle,
                    onNote = viewModel::setNote,
                    onPickCover = pickCover,
                    onClearCover = { viewModel.setCover(null) }
                )
            }
            if (current.type == SheetType.EXAMES) {
                item {
                    BandLegend(bands = bands, onEdit = { editingBands = true })
                    if (features[com.blife_os.bisto.core.Feature.SHEET_EXAM_AVERAGE] == true) {
                        val average = SheetMath.average(
                            rows.map { SheetMath.percent(cellValue(it, 2), cellValue(it, 3)) }
                        )
                        Text(
                            text = stringResource(R.string.sheet_exam_average, SheetMath.formatPercent(average)),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.sheet_columns).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { addingColumn = true }) {
                        Text(stringResource(R.string.sheet_add_column))
                    }
                }
                Text(
                    text = columns.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(items = rows, key = { it.id }) { row ->
                when (current.type) {
                    SheetType.SIMPLE -> SimpleRow(row = row, columns = columns, onCell = viewModel::setCell, onDelete = viewModel::deleteRow)
                    SheetType.EXAMES -> ExamesRow(row = row, columns = columns, bands = bands, onCell = viewModel::setCell, onDelete = viewModel::deleteRow)
                    SheetType.BER -> BerRow(
                        row = row,
                        columns = columns,
                        total = totalOf(rows, columns),
                        highlight = features[com.blife_os.bisto.core.Feature.SHEET_BER_TOP] == true &&
                            cellValue(row, 1) != null &&
                            cellValue(row, 1) == rows.mapNotNull { cellValue(it, 1) }.maxOrNull(),
                        onCell = viewModel::setCell,
                        onDelete = viewModel::deleteRow
                    )
                }
            }
            if (current.type == SheetType.BER && rows.isNotEmpty()) {
                item {
                    BerTotalRow(total = totalOf(rows, columns), count = rows.count { cellValue(it, 1) != null })
                }
            }
            if (rows.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.sheet_no_rows),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }
    }

    if (editingBands && current != null) {
        BandDialog(
            bands = bands,
            onDismiss = { editingBands = false },
            onSave = { viewModel.setBands(it); editingBands = false }
        )
    }
    if (addingColumn && current != null) {
        AddColumnDialog(
            onDismiss = { addingColumn = false },
            onAdd = { name ->
                if (name.isNotBlank()) viewModel.setColumns(columns + name.trim())
                addingColumn = false
            }
        )
    }
    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.sheet_delete)) },
            text = { Text(stringResource(R.string.sheet_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    viewModel.deleteSheet(onDone = onBack)
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

private fun cellValue(row: SheetRowEntity, index: Int): Double? =
    SheetMath.parseNumber(SheetCodec.decodeStrings(row.cellsJson).getOrNull(index))

private fun totalOf(rows: List<SheetRowEntity>, columns: List<String>): Double {
    if (columns.size < 2) return 0.0
    return SheetMath.total(rows.map { cellValue(it, 1) })
}

@Composable
private fun SheetHeader(
    sheet: SheetEntity,
    onTitle: (String) -> Unit,
    onNote: (String) -> Unit,
    onPickCover: () -> Unit,
    onClearCover: () -> Unit
) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            if (sheet.coverUri != null) {
                UriImage(uri = sheet.coverUri, contentDescription = null, modifier = Modifier.fillMaxSize())
            }
            TextButton(onClick = onPickCover) {
                Text(
                    if (sheet.coverUri == null) stringResource(R.string.sheet_cover_pick)
                    else stringResource(R.string.sheet_cover_change)
                )
            }
        }
        if (sheet.coverUri != null) {
            TextButton(onClick = onClearCover) { Text(stringResource(R.string.sheet_cover_remove)) }
        }
        OutlinedTextField(
            value = sheet.title,
            onValueChange = onTitle,
            label = { Text(stringResource(R.string.sheet_title_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.size(8.dp))
        OutlinedTextField(
            value = sheet.note,
            onValueChange = onNote,
            label = { Text(stringResource(R.string.sheet_note)) },
            minLines = 1,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun BandLegend(bands: List<ColorBand>, onEdit: () -> Unit) {
    Column(modifier = Modifier.padding(top = 10.dp)) {
        Text(
            text = stringResource(R.string.sheet_band_settings).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            bands.sortedByDescending { it.minPercent }.forEach { band ->
                Row(
                    modifier = Modifier
                        .padding(end = 10.dp, top = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(bandColor(band.color).copy(alpha = 0.22f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${SheetMath.formatNumber(band.minPercent)}+",
                        style = MaterialTheme.typography.labelSmall,
                        color = bandColor(band.color)
                    )
                }
            }
            TextButton(onClick = onEdit) { Text(stringResource(R.string.sheet_band_edit)) }
        }
    }
}

@Composable
private fun SimpleRow(
    row: SheetRowEntity,
    columns: List<String>,
    onCell: (Long, Int, String) -> Unit,
    onDelete: (Long) -> Unit
) {
    val cells = SheetCodec.decodeStrings(row.cellsJson)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        columns.indices.forEach { index ->
            OutlinedTextField(
                value = cells.getOrNull(index) ?: "",
                onValueChange = { onCell(row.id, index, it) },
                label = { Text(columns[index], style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                modifier = Modifier.weight(1f).padding(end = 4.dp)
            )
        }
        IconButton(onClick = { onDelete(row.id) }) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_delete))
        }
    }
}

@Composable
private fun ExamesRow(
    row: SheetRowEntity,
    columns: List<String>,
    bands: List<ColorBand>,
    onCell: (Long, Int, String) -> Unit,
    onDelete: (Long) -> Unit
) {
    val cells = SheetCodec.decodeStrings(row.cellsJson)
    val score = SheetMath.parseNumber(cells.getOrNull(2))
    val max = SheetMath.parseNumber(cells.getOrNull(3))
    val percent = SheetMath.percent(score, max)
    val color = SheetMath.band(percent, bands)?.let { bandColor(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = cells.getOrNull(0) ?: "",
                onValueChange = { onCell(row.id, 0, it) },
                label = { Text(columns.getOrNull(0) ?: "", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                modifier = Modifier.weight(1f).padding(end = 6.dp)
            )
            OutlinedTextField(
                value = cells.getOrNull(1) ?: "",
                onValueChange = { onCell(row.id, 1, it) },
                label = { Text(columns.getOrNull(1) ?: "", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            OutlinedTextField(
                value = cells.getOrNull(2) ?: "",
                onValueChange = { onCell(row.id, 2, it) },
                label = { Text(columns.getOrNull(2) ?: "", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                modifier = Modifier.weight(1f).padding(end = 6.dp)
            )
            OutlinedTextField(
                value = cells.getOrNull(3) ?: "",
                onValueChange = { onCell(row.id, 3, it) },
                label = { Text(columns.getOrNull(3) ?: "", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                modifier = Modifier.weight(1f).padding(end = 6.dp)
            )
            Text(
                text = SheetMath.formatPercent(percent),
                style = MaterialTheme.typography.titleMedium,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = { onDelete(row.id) }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_delete))
            }
        }
        if (columns.size > 4) {
            Row(modifier = Modifier.padding(top = 6.dp)) {
                (4 until columns.size).forEach { index ->
                    OutlinedTextField(
                        value = cells.getOrNull(index) ?: "",
                        onValueChange = { onCell(row.id, index, it) },
                        label = { Text(columns[index], style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BerRow(
    row: SheetRowEntity,
    columns: List<String>,
    total: Double,
    highlight: Boolean = false,
    onCell: (Long, Int, String) -> Unit,
    onDelete: (Long) -> Unit
) {
    val cells = SheetCodec.decodeStrings(row.cellsJson)
    val value = SheetMath.parseNumber(cells.getOrNull(1))
    val share = SheetMath.share(value, total)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (highlight) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = cells.getOrNull(0) ?: "",
            onValueChange = { onCell(row.id, 0, it) },
            label = { Text(columns.getOrNull(0) ?: "", style = MaterialTheme.typography.labelSmall) },
            singleLine = true,
            modifier = Modifier.weight(1.2f).padding(end = 6.dp)
        )
        OutlinedTextField(
            value = cells.getOrNull(1) ?: "",
            onValueChange = { onCell(row.id, 1, it) },
            label = { Text(columns.getOrNull(1) ?: "", style = MaterialTheme.typography.labelSmall) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f).padding(end = 6.dp)
        )
        Text(
            text = SheetMath.formatPercent(share),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(0.7f)
        )
        IconButton(onClick = { onDelete(row.id) }) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_delete))
        }
    }
}

@Composable
private fun BerTotalRow(total: Double, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.sheet_total),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f)
        )
        Text(text = "$count", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(12.dp))
        Text(
            text = SheetMath.formatNumber(total),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.size(12.dp))
        Text(text = "100%", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun BandDialog(
    bands: List<ColorBand>,
    onDismiss: () -> Unit,
    onSave: (List<ColorBand>) -> Unit
) {
    var draft by remember { mutableStateOf(bands.sortedByDescending { it.minPercent }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_band_settings)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.sheet_band_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                draft.forEachIndexed { index, band ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        OutlinedTextField(
                            value = SheetMath.formatNumber(band.minPercent).removeSuffix("%"),
                            onValueChange = { text ->
                                val parsed = SheetMath.parseNumber(text) ?: return@OutlinedTextField
                                draft = draft.toMutableList().also { it[index] = band.copy(minPercent = parsed) }
                            },
                            label = { Text(stringResource(R.string.sheet_band_from), style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        BandColor.entries.forEach { color ->
                            Box(
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (color == band.color) bandColor(color)
                                        else bandColor(color).copy(alpha = 0.3f)
                                    )
                                    .clickableNoRipple {
                                        draft = draft.toMutableList().also { it[index] = band.copy(color = color) }
                                    }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

private fun Modifier.clickableNoRipple(block: () -> Unit): Modifier =
    this.clickable(
        interactionSource = MutableInteractionSource(),
        indication = null
    ) { block() }

@Composable
private fun AddColumnDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_add_column)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.sheet_column_name)) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name) }) { Text(stringResource(R.string.common_add)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
