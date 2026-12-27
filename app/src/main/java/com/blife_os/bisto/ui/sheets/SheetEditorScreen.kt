package com.blife_os.bisto.ui.sheets

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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

private fun bandColor(band: com.blife_os.bisto.core.ColorBand): Color =
    com.blife_os.bisto.core.SheetTints.parseHex(band.custom)?.let { Color(it) } ?: bandColor(band.color)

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
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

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
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val savedThemes by viewModel.savedThemes.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val hScroll = rememberScrollState()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val snackbarHost = remember { androidx.compose.material3.SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var dragRow by remember { mutableStateOf<Int?>(null) }
    var dragAccum by remember { mutableStateOf(0f) }
    var revealedRow by remember { mutableStateOf<Long?>(null) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val themeGround = MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL
    val themeInk = MaterialTheme.colorScheme.onBackground.toArgb().toLong() and 0xFFFFFFFFL
    val sheetTheme = remember(current?.themeJson) {
        com.blife_os.bisto.core.SheetThemes.decode(current?.themeJson)
    }
    val skin = remember(current?.tint, current?.themeJson, themeGround, themeInk) {
        com.blife_os.bisto.core.SheetTints.skinFor(sheetTheme, current?.tint, themeGround, themeInk)
    }
    val skinInk = Color(skin.ink)
    val exportContext = androidx.compose.ui.platform.LocalContext.current
    var exporting by remember { mutableStateOf<com.blife_os.bisto.core.SheetExchange.Kind?>(null) }
    val saveFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val kind = exporting
        val sheet = current
        if (uri != null && kind != null && sheet != null) {
            val payload = com.blife_os.bisto.core.SheetPayload(
                title = sheet.title.ifBlank { "sheet" },
                type = sheet.type,
                columns = columns,
                bands = bands,
                restrictScores = sheet.restrictScores,
                rows = rows.map { row -> SheetCodec.decodeStrings(row.cellsJson) },
                note = sheet.note
            )
            val text = when (kind) {
                com.blife_os.bisto.core.SheetExchange.Kind.CSV ->
                    com.blife_os.bisto.core.SheetExchange.toCsv(payload)
                com.blife_os.bisto.core.SheetExchange.Kind.BCSV ->
                    com.blife_os.bisto.core.SheetExchange.toBcsv(payload)
            }
            exportContext.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
        }
        exporting = null
    }

    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHost) },
        topBar = {
            BlifeTopBar(
                title = current?.title?.ifBlank { stringResource(R.string.sheets_title) }
                    ?: stringResource(R.string.sheets_title),
                subtitle = current?.let { typeLabel(it.type) },
                onBack = onBack,
                extraActions = {
                    IconButton(onClick = { viewModel.undo() }, enabled = canUndo) {
                        Text(
                            text = "\u21B6",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (canUndo) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.redo() }, enabled = canRedo) {
                        Text(
                            text = "\u21B7",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (canRedo) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" }) {
                        Text(
                            text = "\u2315",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { viewModel.addColumn() }) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.sheet_add_column))
                    }
                    // Named, not a bare gear: this is the settings of the sheet he has open, and he
                    // asked for it to be visible in the sheet itself, not only in the global hub.
                    androidx.compose.material3.TextButton(onClick = { settingsOpen = true }) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.sheet_settings),
                            style = MaterialTheme.typography.labelLarge
                        )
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(skin.ground))
        ) {
            // The header stays put while the rows scroll under it, and scrolls sideways with them.
            if (current.type != SheetType.SIMPLE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ROW_HEIGHT)
                        .background(Color(skin.headerGround))
                ) {
                    Box(modifier = Modifier.width(ROW_NUMBER_WIDTH).fillMaxSize())
                    Row(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
                        columns.forEachIndexed { index, column ->
                            HeaderCell(
                                column = column,
                                index = index,
                                ink = skinInk,
                                onMove = viewModel::moveColumn,
                                onTap = { renamingColumn = index }
                            )
                        }
                    }
                    Spacer(Modifier.width(ROW_ACTION_WIDTH))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(skinInk.copy(alpha = 0.28f))
                )
            }
            if (searchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(stringResource(R.string.sheet_search_inside)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            if (current.type == SheetType.WEIGHTED) {
                val weightIndex = columns.indexOfFirst { it.kind == ColumnKind.WEIGHT }
                val final = SheetMath.weightedFinal(
                    rows.map { row ->
                        val cells = SheetCodec.decodeStrings(row.cellsJson)
                        val percent = SheetGrid.computed(ColumnKind.PERCENT, cells, numbers, total)
                        val weight = if (weightIndex >= 0) SheetMath.parseNumber(cells.getOrNull(weightIndex)) else null
                        percent to weight
                    }
                )
                Text(
                    text = stringResource(R.string.sheet_weighted_final, SheetMath.formatPercent(final)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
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
            val shown = if (searchQuery.isBlank()) {
                rows
            } else {
                rows.filter { row -> SheetCodec.decodeStrings(row.cellsJson).any { it.contains(searchQuery, ignoreCase = true) } }
            }
            LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                itemsIndexed(items = shown, key = { _, row -> row.id }) { index, row ->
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
                            .background(
                                if (dragRow == index) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .height(ROW_HEIGHT)
                            .background(tint ?: Color.Transparent)
                            // A sheet is ruled: every row has a line under it, which is half of
                            // what makes it read as a table and not as a box you stuff things in.
                            .drawBehind {
                                drawLine(
                                    color = skinInk.copy(alpha = 0.16f),
                                    start = Offset(0f, size.height),
                                    end = Offset(size.width, size.height),
                                    strokeWidth = 1f
                                )
                            }
                    ) {
                        RowNumberCell(
                            number = index + 1,
                            index = index,
                            rowCount = rows.size,
                            ink = skinInk,
                            ground = Color(skin.headerGround),
                            onMove = viewModel::moveRow
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(skinInk.copy(alpha = 0.16f))
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(hScroll)
                                // A grid is a grid: a line between every pair of body cells too,
                                // drawn behind them at the columns' own widths.
                                .drawBehind {
                                    var x = 0f
                                    columns.forEach { column ->
                                        x += widthFor(column).toPx()
                                        drawLine(
                                            color = skinInk.copy(alpha = 0.14f),
                                            start = Offset(x, 0f),
                                            end = Offset(x, size.height),
                                            strokeWidth = 1f
                                        )
                                    }
                                }
                        ) {
                            columns.forEachIndexed { columnIndex, column ->
                                val width = widthFor(column)
                                when (column.kind) {
                                    ColumnKind.PERCENT -> ComputedCell(
                                        text = SheetMath.formatPercent(percent),
                                        width = width,
                                        color = SheetMath.band(percent, bands)
                                            ?.let { com.blife_os.bisto.core.Contrast.adjust(bandColor(it).toArgb().toLong() and 0xFFFFFFFFL, skin.ground) }
                                            ?.let { Color(it) }
                                            ?: skinInk,
                                        line = Color(skin.line)
                                    )
                                    ColumnKind.SHARE -> ComputedCell(
                                        text = SheetMath.formatPercent(share),
                                        width = width,
                                        color = skinInk,
                                        line = Color(skin.line)
                                    )
                                    else -> EditableCell(
                                        text = cells.getOrNull(columnIndex) ?: "",
                                        width = width,
                                        numeric = column.kind == ColumnKind.NUMBER ||
                                            column.rule == com.blife_os.bisto.core.ColumnRule.NUMBER,
                                        ink = skinInk,
                                        line = Color(skin.line),
                                        word = SheetMath.wordFor(
                                            SheetMath.parseNumber(cells.getOrNull(columnIndex)),
                                            column.wordRule
                                        ),
                                        onValueChange = { value -> viewModel.setCell(row.id, columnIndex, value) }
                                    )
                                }
                            }
                        }
                        RowHandle(
                            dragging = dragRow == index,
                            revealed = revealedRow == row.id,
                            onReveal = { revealedRow = if (revealedRow == row.id) null else row.id },
                            onDragStart = { dragRow = index; dragAccum = 0f; revealedRow = null },
                            onDrag = { dy ->
                                val from = dragRow ?: return@RowHandle
                                dragAccum += dy
                                val rowHeightPx = with(density) { ROW_HEIGHT.toPx() }
                                val steps = com.blife_os.bisto.core.SheetGrid.steps(dragAccum, rowHeightPx)
                                if (steps != 0) {
                                    val to = (from + steps).coerceIn(0, shown.lastIndex)
                                    if (to != from) {
                                        viewModel.moveRow(from, to)
                                        dragRow = to
                                    }
                                    dragAccum = 0f
                                } else if (dragAccum > rowHeightPx || dragAccum < -rowHeightPx) {
                                    // Dragging past the edge of the list scrolls it, so a row can be
                                    // taken further than the screen shows.
                                    scope.launch {
                                        listState.scrollBy(if (dragAccum > 0) rowHeightPx else -rowHeightPx)
                                    }
                                    dragAccum = 0f
                                }
                            },
                            onDragEnd = { dragRow = null; dragAccum = 0f },
                            onDelete = {
                                val number = index + 1
                                viewModel.deleteRow(row.id)
                                revealedRow = null
                                scope.launch {
                                    val answer = snackbarHost.showSnackbar(
                                        message = exportContext.getString(R.string.sheet_row_deleted, number),
                                        actionLabel = exportContext.getString(R.string.sheet_row_undo),
                                        withDismissAction = true
                                    )
                                    if (answer == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                        viewModel.undo()
                                    }
                                }
                            }
                        )
                    }
                }
                if (columns.any { it.footer }) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(ROW_HEIGHT)
                                .background(Color(skin.headerGround))
                        ) {
                            Spacer(Modifier.width(ROW_NUMBER_WIDTH))
                            Row(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
                                columns.forEachIndexed { columnIndex, column ->
                                    val width = widthFor(column)
                                    val value = when (column.kind) {
                                        ColumnKind.FORMULA -> SheetMath.formula(
                                            column.formula.map { index ->
                                                columns.getOrNull(index)?.let { source ->
                                                    SheetGrid.footer(
                                                        source,
                                                        rows.map { row ->
                                                            SheetCodec.decodeStrings(row.cellsJson).getOrNull(index).orEmpty()
                                                        }
                                                    )
                                                }
                                            },
                                            column.formulaOp
                                        )
                                        ColumnKind.SUM, ColumnKind.AVERAGE, ColumnKind.COUNT -> SheetGrid.footer(
                                            column,
                                            rows.map { row ->
                                                SheetCodec.decodeStrings(row.cellsJson).getOrNull(columnIndex).orEmpty()
                                            }
                                        )
                                        else -> null
                                    }
                                    if (column.footer) {
                                        ComputedCell(
                                            text = if (column.kind == ColumnKind.COUNT) {
                                                value?.toInt()?.toString() ?: "\u2013"
                                            } else {
                                                SheetMath.formatNumber(value)
                                            },
                                            width = width,
                                            color = skinInk,
                                            line = Color(skin.line)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .width(width)
                                                .fillMaxSize()
                                                .border(0.5.dp, Color(skin.line))
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(ROW_ACTION_WIDTH))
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
            onTint = viewModel::setTint,
            groups = groups,
            onGroup = viewModel::setGroup,
            onDelete = { settingsOpen = false; viewModel.deleteSheet(onDone = onBack) },
            onSaveAsModel = { name, done -> viewModel.saveAsModel(name, done) },
            savedThemes = savedThemes,
            onTheme = { theme -> viewModel.setTheme(theme) },
            onSaveTheme = { theme -> viewModel.saveThemeAs(theme) },
            onDeleteTheme = { name -> viewModel.deleteTheme(name) },
            onExport = { kind ->
                exporting = kind
                val name = current?.title?.ifBlank { "sheet" } ?: "sheet"
                saveFile.launch(if (kind == com.blife_os.bisto.core.SheetExchange.Kind.CSV) "$name.csv" else "$name.bcsv")
            }
        )
    }

    // A column is named where it is read: tap the header, type the name, done.
    val renaming = renamingColumn
    if (renaming != null) {
        val column = columns.getOrNull(renaming)
        if (column != null) {
            ColumnSettingsDialog(
                column = column,
                columnCount = columns.size,
                onSave = { updated -> viewModel.setColumn(renaming, updated); renamingColumn = null },
                onDismiss = { renamingColumn = null }
            )
        } else {
            renamingColumn = null
        }
    }
}

/**
 * Everything a column is: its name, what it does, what may be typed in it, and the word it shows
 * by itself. He sets it once while building the sheet; afterwards the sheet just shows the answers.
 */
@Composable
private fun ColumnSettingsDialog(
    column: SheetColumn,
    columnCount: Int,
    onSave: (SheetColumn) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(column.name) }
    var kind by remember { mutableStateOf(column.kind) }
    var rule by remember { mutableStateOf(column.rule) }
    var choices by remember { mutableStateOf(column.choices.joinToString(", ")) }
    var formula by remember { mutableStateOf(column.formula) }
    var op by remember { mutableStateOf(column.formulaOp) }
    var wordMin by remember { mutableStateOf(column.wordRule?.min?.let { SheetMath.formatNumber(it) } ?: "") }
    var word by remember { mutableStateOf(column.wordRule?.word.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_column_settings)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.sheet_column_name)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(10.dp))
                Text(stringResource(R.string.sheet_column_kind), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    kindChoices.forEach { (option, label) ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                Text(stringResource(R.string.sheet_column_rule), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ruleChoices.forEach { (option, label) ->
                        FilterChip(
                            selected = rule == option,
                            onClick = { rule = option },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
                if (rule == com.blife_os.bisto.core.ColumnRule.CHOICES) {
                    OutlinedTextField(
                        value = choices,
                        onValueChange = { choices = it },
                        label = { Text(stringResource(R.string.sheet_column_choices)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (kind == com.blife_os.bisto.core.ColumnKind.FORMULA) {
                    Spacer(Modifier.size(10.dp))
                    Text(stringResource(R.string.sheet_column_formula), style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (0 until columnCount).forEach { index ->
                            FilterChip(
                                selected = index in formula,
                                onClick = { formula = if (index in formula) formula - index else formula + index },
                                label = { Text("${index + 1}") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.blife_os.bisto.core.FormulaOp.entries.forEach { option ->
                            FilterChip(
                                selected = op == option,
                                onClick = { op = option },
                                label = { Text(formulaLabel(option)) }
                            )
                        }
                    }
                }
                Spacer(Modifier.size(10.dp))
                Text(stringResource(R.string.sheet_column_word), style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = wordMin,
                        onValueChange = { wordMin = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.sheet_column_word_min)) },
                        modifier = Modifier.width(110.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = word,
                        onValueChange = { word = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.sheet_column_word_text)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val min = SheetMath.parseNumber(wordMin)
                onSave(
                    column.copy(
                        name = name.ifBlank { column.name },
                        kind = kind,
                        rule = rule,
                        choices = choices.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                        formula = formula,
                        formulaOp = op,
                        wordRule = if (min != null && word.isNotBlank()) com.blife_os.bisto.core.WordRule(min, word) else null
                    )
                )
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

private val kindChoices = listOf(
    com.blife_os.bisto.core.ColumnKind.TEXT to R.string.sheet_kind_text,
    com.blife_os.bisto.core.ColumnKind.NUMBER to R.string.sheet_kind_number,
    com.blife_os.bisto.core.ColumnKind.PERCENT to R.string.sheet_kind_percent,
    com.blife_os.bisto.core.ColumnKind.SHARE to R.string.sheet_kind_share,
    com.blife_os.bisto.core.ColumnKind.SUM to R.string.sheet_kind_sum,
    com.blife_os.bisto.core.ColumnKind.AVERAGE to R.string.sheet_kind_average,
    com.blife_os.bisto.core.ColumnKind.COUNT to R.string.sheet_kind_count,
    com.blife_os.bisto.core.ColumnKind.FORMULA to R.string.sheet_kind_formula
)

private val ruleChoices = listOf(
    com.blife_os.bisto.core.ColumnRule.ANY to R.string.sheet_rule_any,
    com.blife_os.bisto.core.ColumnRule.NUMBER to R.string.sheet_rule_number,
    com.blife_os.bisto.core.ColumnRule.TEXT to R.string.sheet_rule_text,
    com.blife_os.bisto.core.ColumnRule.EMOJI to R.string.sheet_rule_emoji,
    com.blife_os.bisto.core.ColumnRule.PERCENT to R.string.sheet_rule_percent,
    com.blife_os.bisto.core.ColumnRule.CHOICES to R.string.sheet_rule_choices
)

private fun formulaLabel(op: com.blife_os.bisto.core.FormulaOp): String = when (op) {
    com.blife_os.bisto.core.FormulaOp.PLUS -> "+"
    com.blife_os.bisto.core.FormulaOp.MINUS -> "\u2212"
    com.blife_os.bisto.core.FormulaOp.TIMES -> "\u00D7"
    com.blife_os.bisto.core.FormulaOp.DIVIDE -> "\u00F7"
}

private fun cellText(row: SheetRowEntity, index: Int): String =
    if (index < 0) "" else SheetCodec.decodeStrings(row.cellsJson).getOrNull(index) ?: ""

@Composable
private fun HeaderCell(
    column: SheetColumn,
    index: Int,
    ink: Color,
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
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RowNumberCell(
    number: Int,
    index: Int,
    rowCount: Int,
    ink: Color,
    ground: Color,
    onMove: (Int, Int) -> Unit
) {
    var lifted by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .width(ROW_NUMBER_WIDTH)
            .fillMaxSize()
            .background(
                if (lifted) MaterialTheme.colorScheme.primaryContainer
                else ground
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
            color = ink
        )
    }
}

@Composable
private fun EditableCell(
    text: String,
    width: Dp,
    numeric: Boolean,
    ink: Color,
    line: Color,
    word: String? = null,
    onValueChange: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxSize()
            .border(0.5.dp, line)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = text,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = ink,
                    fontSize = 14.sp
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(ink),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text
                ),
                modifier = Modifier.weight(1f)
            )
            if (word != null) {
                Text(
                    text = word,
                    style = MaterialTheme.typography.labelSmall,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ComputedCell(text: String, width: Dp, color: Color, line: Color) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxSize()
            .border(0.5.dp, line)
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

/**
 * The handle at the end of a row. It no longer deletes on a single tap: a tap opens a short list,
 * and the row is moved by dragging its number, so a slip cannot wipe a row he meant to keep.
 */
@Composable
private fun RowHandle(
    dragging: Boolean,
    revealed: Boolean,
    onReveal: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.width(ROW_ACTION_WIDTH),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (revealed) {
            // A double tap is what shows the delete, so a slip while dragging cannot wipe a row.
            IconButton(onClick = onDelete) {
                Text(
                    text = "\u2715",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(ROW_ACTION_WIDTH)
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { onReveal() })
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { onDragStart() },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() }
                        ) { change: androidx.compose.ui.input.pointer.PointerInputChange,
                            amount: androidx.compose.ui.geometry.Offset ->
                            change.consume()
                            onDrag(amount.y)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "\u2261",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (dragging) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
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
    onTint: (String) -> Unit,
    groups: List<com.blife_os.bisto.data.entity.SheetGroupEntity>,
    onGroup: (Long) -> Unit,
    onDelete: () -> Unit,
    onSaveAsModel: (String, (com.blife_os.bisto.core.SheetModels.SaveResult) -> Unit) -> Unit,
    onExport: (com.blife_os.bisto.core.SheetExchange.Kind) -> Unit,
    savedThemes: List<com.blife_os.bisto.core.SheetTheme> = emptyList(),
    onTheme: (com.blife_os.bisto.core.SheetTheme) -> Unit = {},
    onSaveTheme: (com.blife_os.bisto.core.SheetTheme) -> Unit = {},
    onDeleteTheme: (String) -> Unit = {}
) {
    val pickCover = rememberImagePicker { uri -> onCover(uri) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var modelName by remember { mutableStateOf("") }
    var modelAnswer by remember { mutableStateOf<com.blife_os.bisto.core.SheetModels.SaveResult?>(null) }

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
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.sheet_theme_title),
                    style = MaterialTheme.typography.labelLarge
                )
                SheetThemeEditor(
                    theme = com.blife_os.bisto.core.SheetThemes.decode(sheet.themeJson),
                    saved = savedThemes,
                    onTheme = onTheme,
                    onSaveAs = { name -> onSaveTheme(com.blife_os.bisto.core.SheetThemes.decode(sheet.themeJson).copy(name = name)) },
                    onApplySaved = onTheme,
                    onDeleteSaved = onDeleteTheme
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
                    text = stringResource(R.string.sheet_group_move),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = sheet.groupId == 0L,
                        onClick = { onGroup(0L) },
                        label = { Text(stringResource(R.string.sheet_group_none)) }
                    )
                    groups.forEach { group ->
                        FilterChip(
                            selected = sheet.groupId == group.id,
                            onClick = { onGroup(group.id) },
                            label = { Text(group.name) }
                        )
                    }
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.sheet_tint),
                    style = MaterialTheme.typography.titleSmall
                )
                TintPicker(tint = sheet.tint, onTint = onTint)
                Spacer(Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.sheet_export),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.sheet_export_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    TextButton(onClick = { onExport(com.blife_os.bisto.core.SheetExchange.Kind.CSV) }) {
                        Text(stringResource(R.string.sheet_export_csv))
                    }
                    TextButton(onClick = { onExport(com.blife_os.bisto.core.SheetExchange.Kind.BCSV) }) {
                        Text(stringResource(R.string.sheet_export_bcsv))
                    }
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.sheet_make_model),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.sheet_make_model_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { naming = true; modelAnswer = null }) {
                    Text(stringResource(R.string.sheet_make_model))
                }
                modelAnswer?.let { answer ->
                    Text(
                        text = when (answer) {
                            is com.blife_os.bisto.core.SheetModels.SaveResult.Saved ->
                                stringResource(R.string.sheet_model_saved)
                            is com.blife_os.bisto.core.SheetModels.SaveResult.Refused -> stringResource(
                                when (answer.reason) {
                                    com.blife_os.bisto.core.SheetModels.Refusal.EMPTY -> R.string.sheet_model_refused_empty
                                    com.blife_os.bisto.core.SheetModels.Refusal.TOO_LONG -> R.string.sheet_model_refused_long
                                    com.blife_os.bisto.core.SheetModels.Refusal.DUPLICATE -> R.string.sheet_model_refused_duplicate
                                    com.blife_os.bisto.core.SheetModels.Refusal.EMPTY_SHEET -> R.string.sheet_model_refused_empty_sheet
                                    com.blife_os.bisto.core.SheetModels.Refusal.SAME_SHAPE -> R.string.sheet_model_refused_same_shape
                                }
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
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

    if (naming) {
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(stringResource(R.string.sheet_make_model)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text(stringResource(R.string.sheet_model_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    modelAnswer?.let { answer ->
                        Text(
                            text = when (answer) {
                                is com.blife_os.bisto.core.SheetModels.SaveResult.Saved ->
                                    stringResource(R.string.sheet_model_saved)
                                is com.blife_os.bisto.core.SheetModels.SaveResult.Refused -> stringResource(
                                    when (answer.reason) {
                                        com.blife_os.bisto.core.SheetModels.Refusal.EMPTY -> R.string.sheet_model_refused_empty
                                        com.blife_os.bisto.core.SheetModels.Refusal.TOO_LONG -> R.string.sheet_model_refused_long
                                        com.blife_os.bisto.core.SheetModels.Refusal.DUPLICATE -> R.string.sheet_model_refused_duplicate
                                        com.blife_os.bisto.core.SheetModels.Refusal.EMPTY_SHEET -> R.string.sheet_model_refused_empty_sheet
                                        com.blife_os.bisto.core.SheetModels.Refusal.SAME_SHAPE -> R.string.sheet_model_refused_same_shape
                                    }
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onSaveAsModel(modelName) { answer -> modelAnswer = answer } }) {
                    Text(stringResource(R.string.common_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { naming = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

/**
 * What the table is printed on: the app's own colours, glossy black, silver, gold, or a colour he
 * picks himself. Every look carries a readable ink, so the words never disappear into the table.
 */
@Composable
private fun TintPicker(tint: String, onTint: (String) -> Unit) {
    val kind = com.blife_os.bisto.core.SheetTints.kindOf(tint)
    var hex by remember(tint) { mutableStateOf(if (kind == com.blife_os.bisto.core.SheetTintKind.CUSTOM) tint else "") }
    var badHex by remember { mutableStateOf(false) }
    val options = listOf(
        com.blife_os.bisto.core.SheetTintKind.AUTO to R.string.sheet_tint_auto,
        com.blife_os.bisto.core.SheetTintKind.BLACK to R.string.sheet_tint_black,
        com.blife_os.bisto.core.SheetTintKind.SILVER to R.string.sheet_tint_silver,
        com.blife_os.bisto.core.SheetTintKind.GOLD to R.string.sheet_tint_gold
    )
    Column {
        options.forEach { (option, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTint(com.blife_os.bisto.core.SheetTints.key(option)) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = kind == option,
                    onClick = { onTint(com.blife_os.bisto.core.SheetTints.key(option)) }
                )
                Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.size(10.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Color(
                                com.blife_os.bisto.core.SheetTints.skin(
                                    com.blife_os.bisto.core.SheetTints.key(option),
                                    MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL,
                                    MaterialTheme.colorScheme.onBackground.toArgb().toLong() and 0xFFFFFFFFL
                                ).ground
                            )
                        )
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(
                selected = kind == com.blife_os.bisto.core.SheetTintKind.CUSTOM,
                onClick = { /* the field below is what turns it on */ }
            )
            OutlinedTextField(
                value = hex,
                onValueChange = { value ->
                    hex = value
                    val parsed = com.blife_os.bisto.core.SheetTints.parseHex(value)
                    badHex = value.isNotBlank() && parsed == null
                    if (parsed != null) onTint(com.blife_os.bisto.core.SheetTints.toHex(parsed))
                },
                label = { Text(stringResource(R.string.sheet_tint_custom)) },
                singleLine = true,
                isError = badHex,
                modifier = Modifier.weight(1f)
            )
        }
        if (badHex) {
            Text(
                text = stringResource(R.string.sheet_tint_bad_hex),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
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
                                    next[target] = band.copy(color = color, custom = null)
                                    onBands(next)
                                }
                            }
                    )
                }
                Spacer(Modifier.size(6.dp))
                var hex by remember(band.custom) { mutableStateOf(band.custom.orEmpty()) }
                OutlinedTextField(
                    value = hex,
                    onValueChange = { text ->
                        hex = text
                        val parsed = com.blife_os.bisto.core.SheetTints.parseHex(text) ?: return@OutlinedTextField
                        val next = bands.toMutableList()
                        val target = next.indexOfFirst { it.minPercent == band.minPercent && it.color == band.color }
                        if (target >= 0) {
                            next[target] = band.copy(custom = com.blife_os.bisto.core.SheetTints.toHex(parsed))
                            onBands(next)
                        }
                    },
                    label = { Text(stringResource(R.string.sheet_band_colour), style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    modifier = Modifier.width(110.dp)
                )
            }
        }
    }
}
