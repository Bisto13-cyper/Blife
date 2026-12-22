package com.blife_os.bisto.ui.sheets

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BandColor
import com.blife_os.bisto.core.ColorBand
import com.blife_os.bisto.core.ColumnKind
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.core.SheetColumn
import com.blife_os.bisto.core.SheetGrid
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.core.SheetType
import com.blife_os.bisto.data.entity.SheetEntity
import com.blife_os.bisto.data.entity.SheetRowEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.rememberImagePicker
import com.blife_os.bisto.ui.components.UriImage

private val ROW_HEIGHT = 44.dp
private val ROW_NUMBER_WIDTH = 46.dp
private val TEXT_CELL_WIDTH = 140.dp
private val NUMBER_CELL_WIDTH = 104.dp
private val ROW_ACTION_WIDTH = 40.dp

private fun bandColor(color: BandColor): Color = when (color) {
    BandColor.RED -> Color(0xFFE4574F)
    BandColor.AMBER -> Color(0xFFE7B24B)
    BandColor.BLUE -> Color(0xFF5B8DEF)
    BandColor.GREEN -> Color(0xFF4CB782)
    BandColor.PURPLE -> Color(0xFF9B7BE0)
    BandColor.TEAL -> Color(0xFF3FB3A6)
}

private fun widthFor(column: SheetColumn): Dp =
    if (column.kind == ColumnKind.TEXT) TEXT_CELL_WIDTH else NUMBER_CELL_WIDTH

/**
 * The sheet as a grid: a frozen header row, row numbers down the left, columns that scroll
 * sideways together, ten rows to start with, an add-row bar at the bottom, and drag on a row
 * number or a column header to move it. Settings live behind the gear, not above the grid.
 */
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
    var settingsOpen by remember { mutableStateOf(false) }
    // The column whose header was tapped, so its name can be typed on the page itself.
    var renamingColumn by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(sheetId) { viewModel.load(sheetId) }

    val current = sheet
    val columns = remember(current?.columnsJson) { SheetCodec.decodeColumns(current?.columnsJson) }
    val bands = remember(current?.bandsJson) { SheetCodec.decodeBands(current?.bandsJson) }
    val numbers = remember(columns) {
        columns.mapIndexedNotNull { index, column -> if (column.kind == ColumnKind.NUMBER) index else null }
    }
    val percentIndex = remember(columns) { columns.indexOfFirst { it.kind == ColumnKind.PERCENT } }
    val shareIndex = remember(columns) { columns.indexOfFirst { it.kind == ColumnKind.SHARE } }
    val total = remember(rows, columns) {
        if (shareIndex < 0) 0.0
        else SheetMath.total(rows.map { row -> SheetMath.parseNumber(cellText(row, numbers.firstOrNull() ?: -1)) })
    }
    val hScroll = rememberScrollState()

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = current?.title?.ifBlank { stringResource(R.string.sheets_title) }
                    ?: stringResource(R.string.sheets_title),
                subtitle = current?.let { typeLabel(it.type) },
                onBack = onBack,
                extraActions = {
                    IconButton(onClick = { viewModel.addColumn() }) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.sheet_add_column))
                    }
                    IconButton(onClick = { settingsOpen = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.sheet_settings))
                    }
                }
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // The header stays put while the rows scroll under it, and scrolls sideways with them.
            if (current.type != SheetType.SIMPLE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ROW_HEIGHT)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(modifier = Modifier.width(ROW_NUMBER_WIDTH).fillMaxSize())
                    Row(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
                        columns.forEachIndexed { index, column ->
                            HeaderCell(
                                column = column,
                                index = index,
                                onMove = viewModel::moveColumn,
                                onTap = { renamingColumn = index }
                            )
                        }
                    }
                    Spacer(Modifier.width(ROW_ACTION_WIDTH))
                }
            }
            if (current.type == SheetType.EXAMES &&
                features[com.blife_os.bisto.core.Feature.SHEET_EXAM_AVERAGE] == true
            ) {
                val average = SheetMath.average(
                    rows.map { row ->
                        SheetGrid.computed(
                            ColumnKind.PERCENT,
                            SheetCodec.decodeStrings(row.cellsJson),
                            numbers,
                            total
                        )
                    }
                )
                Text(
                    text = stringResource(R.string.sheet_exam_average, SheetMath.formatPercent(average)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            LazyColumn(modifier = Modifier.weight(1f)) {
                itemsIndexed(items = rows, key = { _, row -> row.id }) { index, row ->
                    val cells = SheetCodec.decodeStrings(row.cellsJson)
                    val percent = if (percentIndex >= 0) {
                        SheetGrid.computed(ColumnKind.PERCENT, cells, numbers, total)
                    } else null
                    val share = if (shareIndex >= 0) {
                        SheetGrid.computed(ColumnKind.SHARE, cells, numbers, total)
                    } else null
                    val tint = SheetMath.band(percent, bands)?.let { bandColor(it).copy(alpha = 0.20f) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ROW_HEIGHT)
                            .background(tint ?: Color.Transparent)
                    ) {
                        RowNumberCell(
                            number = index + 1,
                            index = index,
                            rowCount = rows.size,
                            onMove = viewModel::moveRow
                        )
                        Row(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
                            columns.forEachIndexed { columnIndex, column ->
                                val width = widthFor(column)
                                when (column.kind) {
                                    ColumnKind.PERCENT -> ComputedCell(
                                        text = SheetMath.formatPercent(percent),
                                        width = width,
                                        color = SheetMath.band(percent, bands)?.let { bandColor(it) }
                                            ?: MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    ColumnKind.SHARE -> ComputedCell(
                                        text = SheetMath.formatPercent(share),
                                        width = width,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    else -> EditableCell(
                                        text = cells.getOrNull(columnIndex) ?: "",
                                        width = width,
                                        numeric = column.kind == ColumnKind.NUMBER,
                                        onValueChange = { value -> viewModel.setCell(row.id, columnIndex, value) }
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { viewModel.deleteRow(row.id) },
                            modifier = Modifier.width(ROW_ACTION_WIDTH)
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.sheet_delete_row),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                item {
                    AddRowBar(onClick = viewModel::addRow)
                }
                if (current.type == SheetType.BER && rows.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.sheet_total),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = SheetMath.formatNumber(total),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = "100%",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (settingsOpen && current != null) {
        SheetSettingsDialog(
            sheet = current,
            columns = columns,
            bands = bands,
            onDismiss = { settingsOpen = false },
            onTitle = viewModel::setTitle,
            onNote = viewModel::setNote,
            onCover = viewModel::setCover,
            onBands = viewModel::setBands,
            onRestrictScores = viewModel::setRestrictScores,
            onDelete = { settingsOpen = false; viewModel.deleteSheet(onDone = onBack) }
        )
    }

    // A column is named where it is read: tap the header, type the name, done.
    val renaming = renamingColumn
    if (renaming != null) {
        val column = columns.getOrNull(renaming)
        if (column != null) {
            ColumnNameDialog(
                name = column.name,
                onName = { viewModel.setColumnName(renaming, it) },
                onDismiss = { renamingColumn = null }
            )
        } else {
            renamingColumn = null
        }
    }
}

/** The small dialog a tapped header opens: the column's name, and nothing else. */
@Composable
private fun ColumnNameDialog(
    name: String,
    onName: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_column_name)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(stringResource(R.string.sheet_column_name)) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onName(text); onDismiss() }) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

private fun cellText(row: SheetRowEntity, index: Int): String =
    if (index < 0) "" else SheetCodec.decodeStrings(row.cellsJson).getOrNull(index) ?: ""

@Composable
private fun HeaderCell(
    column: SheetColumn,
    index: Int,
    onMove: (Int, Int) -> Unit,
    onTap: () -> Unit = {}
) {
    var lifted by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .width(widthFor(column))
            .fillMaxSize()
            .clickable { onTap() }
            .background(
                if (lifted) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .pointerInput(column, index) {
                var dragged = 0f
                val step = widthFor(column).toPx()
                detectDragGesturesAfterLongPress(
                    onDragStart = { lifted = true },
                    onDragEnd = { lifted = false; dragged = 0f },
                    onDragCancel = { lifted = false; dragged = 0f },
                    onDrag = { change, amount ->
                        change.consume()
                        dragged += amount.x
                        val steps = SheetGrid.steps(dragged, step)
                        if (steps != 0) {
                            onMove(index, index + steps)
                            // Keep whatever is left of the drag, so the next step needs less travel.
                            dragged -= steps * step * SheetGrid.STEP_FRACTION
                        }
                    }
                )
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = column.name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RowNumberCell(number: Int, index: Int, rowCount: Int, onMove: (Int, Int) -> Unit) {
    var lifted by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .width(ROW_NUMBER_WIDTH)
            .fillMaxSize()
            .background(
                if (lifted) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface
            )
            .pointerInput(index, rowCount) {
                var dragged = 0f
                val step = ROW_HEIGHT.toPx()
                detectDragGesturesAfterLongPress(
                    onDragStart = { lifted = true },
                    onDragEnd = { lifted = false; dragged = 0f },
                    onDragCancel = { lifted = false; dragged = 0f },
                    onDrag = { change, amount ->
                        change.consume()
                        dragged += amount.y
                        val steps = SheetGrid.steps(dragged, step)
                        if (steps != 0) {
                            onMove(index, index + steps)
                            // Keep whatever is left of the drag, so the next step needs less travel.
                            dragged -= steps * step * SheetGrid.STEP_FRACTION
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EditableCell(
    text: String,
    width: Dp,
    numeric: Boolean,
    onValueChange: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxSize()
            .border(0.5.dp, MaterialTheme.colorScheme.outline)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            value = text,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ComputedCell(text: String, width: Dp, color: Color) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxSize()
            .border(0.5.dp, MaterialTheme.colorScheme.outline)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
            textAlign = TextAlign.End,
            maxLines = 1
        )
    }
}

@Composable
private fun AddRowBar(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.sheet_add_row),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SheetSettingsDialog(
    sheet: SheetEntity,
    columns: List<SheetColumn>,
    bands: List<ColorBand>,
    onDismiss: () -> Unit,
    onTitle: (String) -> Unit,
    onNote: (String) -> Unit,
    onCover: (String?) -> Unit,
    onBands: (List<ColorBand>) -> Unit,
    onRestrictScores: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val pickCover = rememberImagePicker { uri -> onCover(uri) }
    var confirmingDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_settings)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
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
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sheet.coverUri != null) {
                        UriImage(
                            uri = sheet.coverUri,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                    TextButton(onClick = pickCover) {
                        Text(
                            stringResource(
                                if (sheet.coverUri == null) R.string.sheet_cover_pick
                                else R.string.sheet_cover_change
                            )
                        )
                    }
                    if (sheet.coverUri != null) {
                        TextButton(onClick = { onCover(null) }) {
                            Text(stringResource(R.string.sheet_cover_remove))
                        }
                    }
                }
                if (sheet.type == SheetType.EXAMES) {
                    Spacer(Modifier.size(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.sheet_restrict_title),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = stringResource(R.string.sheet_restrict_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = sheet.restrictScores,
                            onCheckedChange = onRestrictScores
                        )
                    }
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.sheet_band_settings),
                        style = MaterialTheme.typography.labelMedium
                    )
                    BandEditor(bands = bands, onBands = onBands)
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.sheet_drag_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(10.dp))
                if (confirmingDelete) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.sheet_delete_body),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDelete) {
                            Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
                } else {
                    TextButton(onClick = { confirmingDelete = true }) {
                        Text(stringResource(R.string.sheet_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_save)) }
        }
    )
}

@Composable
private fun BandEditor(bands: List<ColorBand>, onBands: (List<ColorBand>) -> Unit) {
    Column {
        bands.sortedByDescending { it.minPercent }.forEachIndexed { index, band ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                OutlinedTextField(
                    value = SheetMath.formatNumber(band.minPercent).removeSuffix("%"),
                    onValueChange = { text ->
                        val parsed = SheetMath.parseNumber(text) ?: return@OutlinedTextField
                        val next = bands.toMutableList()
                        val target = next.indexOfFirst { it.minPercent == band.minPercent && it.color == band.color }
                        if (target >= 0) {
                            next[target] = band.copy(minPercent = parsed)
                            onBands(next)
                        }
                    },
                    label = { Text(stringResource(R.string.sheet_band_from), style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(110.dp)
                )
                Spacer(Modifier.size(8.dp))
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
                            .clickable {
                                val next = bands.toMutableList()
                                val target = next.indexOfFirst { it.minPercent == band.minPercent && it.color == band.color }
                                if (target >= 0) {
                                    next[target] = band.copy(color = color)
                                    onBands(next)
                                }
                            }
                    )
                }
            }
        }
    }
}
