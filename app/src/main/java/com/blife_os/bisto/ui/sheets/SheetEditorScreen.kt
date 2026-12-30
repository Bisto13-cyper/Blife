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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.RadioButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow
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

private val PICKER_TYPES = setOf(
    com.blife_os.bisto.core.CellType.BOOLEAN,
    com.blife_os.bisto.core.CellType.CHECKBOX,
    com.blife_os.bisto.core.CellType.SELECT,
    com.blife_os.bisto.core.CellType.MULTI_SELECT,
    com.blife_os.bisto.core.CellType.STATUS,
    com.blife_os.bisto.core.CellType.PERSON,
    com.blife_os.bisto.core.CellType.RELATION,
    com.blife_os.bisto.core.CellType.IMAGE,
    com.blife_os.bisto.core.CellType.FILE,
    com.blife_os.bisto.core.CellType.DATE,
    com.blife_os.bisto.core.CellType.TIME,
    com.blife_os.bisto.core.CellType.DATETIME,
    com.blife_os.bisto.core.CellType.PROGRESS,
    com.blife_os.bisto.core.CellType.RATING,
    com.blife_os.bisto.core.CellType.URL,
    com.blife_os.bisto.core.CellType.EMAIL,
    com.blife_os.bisto.core.CellType.PHONE
)

@Composable
private fun TypedDisplayCell(
    text: String,
    word: String,
    width: Dp,
    ink: Color,
    fill: Color?,
    bold: Boolean,
    line: Color,
    imagePath: String?,
    onTap: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxSize()
            .background(fill ?: Color.Transparent)
            .border(0.5.dp, line)
            .clickable { onTap() }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!imagePath.isNullOrBlank()) {
                UriImage(
                    uri = imagePath,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(6.dp))
                )
                Spacer(Modifier.size(6.dp))
            }
            Text(
                text = if (word.isBlank()) text else "$text $word",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun widthFor(column: SheetColumn): Dp =
    if (column.kind == ColumnKind.TEXT) TEXT_CELL_WIDTH else NUMBER_CELL_WIDTH

/**
 * The sheet as a grid: a frozen header row, row numbers down the left, columns that scroll
 * sideways together, ten rows to start with, an add-row bar at the bottom, and drag on a row
 * number or a column header to move it. Settings live behind the gear, not above the grid.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SheetEditorScreen(
    sheetId: Long,
    onBack: () -> Unit,
    onOpenRelated: ((com.blife_os.bisto.core.EntityRef) -> Unit)? = null,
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
    val sheetViews by viewModel.views.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val referenceTargets by viewModel.referenceTargets.collectAsStateWithLifecycle()
    var relatedOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var rowRelatedStableId by remember { mutableStateOf<String?>(null) }
    var activeViewId by remember { mutableStateOf<Long?>(null) }
    var editingView by remember { mutableStateOf<com.blife_os.bisto.core.SheetViewDef?>(null) }
    var rulesOpen by remember { mutableStateOf(false) }
    var typedCellTarget by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var exportWarning by remember { mutableStateOf<com.blife_os.bisto.core.SheetExchange.Kind?>(null) }

    LaunchedEffect(sheetId) { viewModel.load(sheetId) }
    // Leaving the sheet saves a version, per the shared history policy
    // (identical states are deduped, so this costs nothing when idle).
    androidx.compose.runtime.DisposableEffect(sheetId) {
        onDispose { viewModel.captureHistoryOnClose() }
    }

    val current = sheet
    val columns = remember(current?.columnsJson) { SheetCodec.decodeColumns(current?.columnsJson) }
    val bands = remember(current?.bandsJson) { SheetCodec.decodeBands(current?.bandsJson) }
    val rules = remember(current?.rulesJson) {
        com.blife_os.bisto.core.ConditionalRules.decode(current?.rulesJson)
    }
    val activeView = sheetViews.firstOrNull { it.id == activeViewId }
    val activeConfig = remember(activeView?.id, activeView?.configJson) {
        activeView?.let {
            com.blife_os.bisto.core.SheetViews.decodeConfig(it.configJson)
        } ?: com.blife_os.bisto.core.SheetViewConfig()
    }
    val activeKind = activeView?.let {
        com.blife_os.bisto.core.SheetViews.kindFromWire(it.kind)
    } ?: com.blife_os.bisto.core.ViewKind.GRID
    val visibleIndices = remember(columns, activeConfig) {
        val visible = com.blife_os.bisto.core.SheetViews.visibleColumns(columns, activeConfig)
        columns.mapIndexedNotNull { index, column ->
            if (column in visible) index else null
        }.ifEmpty { columns.indices.toList() }
    }
    val numbers = remember(columns) {
        columns.mapIndexedNotNull { index, column -> if (column.kind == ColumnKind.NUMBER) index else null }
    }
    val percentIndex = remember(columns) { columns.indexOfFirst { it.kind == ColumnKind.PERCENT } }
    val shareIndex = remember(columns) { columns.indexOfFirst { it.kind == ColumnKind.SHARE } }
    val total = remember(rows, columns) {
        if (shareIndex < 0) 0.0
        else SheetMath.total(rows.map { row -> SheetMath.parseNumber(cellText(row, numbers.firstOrNull() ?: -1)) })
    }
    // Decode once per row-list change, not once per visible row per
    // recomposition (Phase 9: the grid was O(visible x all) JSON work).
    val allTyped = remember(rows) { rows.map { SheetCodec.decodeCells(it.cellsJson) } }
    val allStrings = remember(rows) { rows.map { SheetCodec.decodeStrings(it.cellsJson) } }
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
    val defaultTheme by viewModel.defaultTheme.collectAsStateWithLifecycle()
    val savedModels by viewModel.savedModels.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        viewModel.noteBuiltIns(
            com.blife_os.bisto.core.SheetModels.builtIns(
                context.getString(R.string.sheet_subject),
                context.getString(R.string.sheet_exam),
                context.getString(R.string.sheet_score),
                context.getString(R.string.sheet_max),
                context.getString(R.string.sheet_percent),
                context.getString(R.string.sheet_weight)
            )
        )
    }
    // A sheet with no theme of its own follows the Sheets default, as its copy promises.
    val effectiveTheme = if (sheetTheme.blank) defaultTheme else sheetTheme
    val skin = remember(current?.tint, effectiveTheme, themeGround, themeInk) {
        com.blife_os.bisto.core.SheetTints.skinFor(effectiveTheme, current?.tint, themeGround, themeInk)
    }
    val skinInk = Color(skin.ink)
    val exportContext = androidx.compose.ui.platform.LocalContext.current
    // The whole sheet as an export payload: BCSV v3 embeds image-cell and cover
    // files (content-hashed, capped by the format), CSV uses the same payload and
    // warns about everything it cannot carry.
    fun exportPayload(): com.blife_os.bisto.core.SheetPayload {
        val sheet = current
        val typedRows = rows.map { row -> SheetCodec.decodeCells(row.cellsJson) }
        val imagePaths = (
            typedRows.flatten()
                .filter {
                    it.type == com.blife_os.bisto.core.CellType.IMAGE ||
                        it.type == com.blife_os.bisto.core.CellType.FILE
                }
                .map { it.value } + listOfNotNull(sheet?.coverUri)
            ).filter {
                com.blife_os.bisto.core.SheetExchange.isSafeAssetPath(it)
            }.distinct()
        val assets = imagePaths.mapNotNull { path ->
            val file = java.io.File(exportContext.filesDir, path)
            if (!file.exists() ||
                file.length() > com.blife_os.bisto.core.SheetExchange.MAX_ASSET_BYTES
            ) {
                null
            } else {
                runCatching {
                    com.blife_os.bisto.core.BcsvAsset(
                        path = path,
                        bytes = file.readBytes(),
                        mime = when (path.substringAfterLast('.', "").lowercase()) {
                            "jpg", "jpeg" -> "image/jpeg"
                            "png" -> "image/png"
                            "webp" -> "image/webp"
                            "gif" -> "image/gif"
                            else -> com.blife_os.bisto.ui.notes
                                .DocumentExport.mimeOf(path)
                        }
                    )
                }.getOrNull()
            }
        }
        return com.blife_os.bisto.core.SheetPayload(
            title = sheet?.title?.ifBlank { "sheet" } ?: "sheet",
            type = sheet?.type ?: com.blife_os.bisto.core.SheetType.SIMPLE,
            columns = com.blife_os.bisto.core.SheetCodec.ensureIds(columns),
            bands = bands,
            restrictScores = sheet?.restrictScores ?: false,
            rows = rows.map { row -> SheetCodec.decodeStrings(row.cellsJson) },
            typedRows = typedRows,
            rules = rules,
            views = sheetViews.map { it.toDef() },
            note = sheet?.note.orEmpty(),
            description = sheet?.note.orEmpty(),
            specialRows = com.blife_os.bisto.core.SpecialRows
                .decode(sheet?.specialRowsJson),
            theme = com.blife_os.bisto.core.SheetThemes.decode(sheet?.themeJson),
            tint = sheet?.tint ?: "auto",
            groupPath = com.blife_os.bisto.core.SheetGroups.path(
                groups.map {
                    com.blife_os.bisto.core.GroupRef(it.id, it.name, it.parentId)
                },
                sheet?.groupId ?: 0L
            ).map { it.name },
            coverUri = sheet?.coverUri.orEmpty(),
            rowCreatedAt = rows.map { it.createdAt },
            rowUpdatedAt = rows.map { it.updatedAt },
            assets = assets,
            // Phase 7: real stable identity travels with the file.
            stableId = sheet?.stableId.orEmpty(),
            sourceModelStableId = savedModels
                .firstOrNull { it.id == sheet?.sourceModelId }?.stableId.orEmpty(),
            rowIds = rows.map { it.stableId }
        )
    }
    var exporting by remember { mutableStateOf<com.blife_os.bisto.core.SheetExchange.Kind?>(null) }
    // Built once, off the main thread (asset bytes + base64 are real I/O);
    // the warning dialog and the SAF write both reuse this payload.
    var pendingPayload by remember {
        mutableStateOf<com.blife_os.bisto.core.SheetPayload?>(null)
    }
    var pendingWarnings by remember { mutableStateOf<List<String>>(emptyList()) }
    val saveFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val kind = exporting
        val sheet = current
        if (uri != null && kind != null && sheet != null) {
            val cached = pendingPayload
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val payload = cached ?: exportPayload()
                val written = runCatching {
                    val text = when (kind) {
                        com.blife_os.bisto.core.SheetExchange.Kind.CSV ->
                            com.blife_os.bisto.core.SheetExchange.toCsv(payload)
                        com.blife_os.bisto.core.SheetExchange.Kind.BCSV ->
                            com.blife_os.bisto.core.SheetExchange.toBcsv(payload)
                    }
                    exportContext.contentResolver.openOutputStream(uri)?.use {
                        it.write(text.toByteArray())
                    } ?: error("no stream")
                }.isSuccess
                if (!written) {
                    snackbarHost.showSnackbar(
                        exportContext.getString(R.string.sheet_export_failed)
                    )
                }
            }
        }
        exporting = null
    }

    val undoLabel = stringResource(R.string.a11y_undo)
    val redoLabel = stringResource(R.string.a11y_redo)
    val searchLabel = stringResource(R.string.a11y_search)
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHost) },
        topBar = {
            BlifeTopBar(
                title = current?.title?.ifBlank { stringResource(R.string.sheets_title) }
                    ?: stringResource(R.string.sheets_title),
                subtitle = current?.let { typeLabel(it.type) },
                onBack = onBack,
                extraActions = {
                    // One row beside Exit, like the Notes top bar (item 15):
                    // icon actions only — undo, redo, search, the settings
                    // gear — and everything else in the overflow. The old
                    // bar also carried two wide text buttons (Related,
                    // Settings) after four icon buttons; together they were
                    // wider than the phone, so the title was crushed and
                    // the last controls overflowed under/off the bar.
                    IconButton(onClick = { viewModel.undo() }, enabled = canUndo, modifier = Modifier.semantics { contentDescription = undoLabel }) {
                        Text(
                            text = "\u21B6",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (canUndo) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.redo() }, enabled = canRedo, modifier = Modifier.semantics { contentDescription = redoLabel }) {
                        Text(
                            text = "\u21B7",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (canRedo) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" }, modifier = Modifier.semantics { contentDescription = searchLabel }) {
                        Text(
                            text = "\u2315",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    // The settings of the sheet he has open, beside Exit —
                    // a gear like Notes, named for accessibility.
                    IconButton(onClick = { settingsOpen = true }) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.sheet_settings)
                        )
                    }
                    Box {
                        var menu by remember { mutableStateOf(false) }
                        IconButton(onClick = { menu = true }) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.notes_overflow)
                            )
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sheet_add_column)) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                },
                                onClick = {
                                    menu = false
                                    if (!viewModel.addColumn()) {
                                        scope.launch {
                                            snackbarHost.showSnackbar(
                                                exportContext.getString(R.string.sheet_max_columns)
                                            )
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.idea_related)) },
                                onClick = {
                                    menu = false
                                    relatedOpen = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(R.string.history_title))
                                },
                                onClick = {
                                    menu = false
                                    historyOpen = true
                                }
                            )
                        }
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
            run {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ROW_HEIGHT)
                        .background(Color(skin.headerGround))
                ) {
                    Box(modifier = Modifier.width(ROW_NUMBER_WIDTH).fillMaxSize())
                    Row(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
                        visibleIndices.forEach { index ->
                            val column = columns[index]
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
            SheetViewBar(
                views = sheetViews,
                activeViewId = activeViewId,
                onSelect = { activeViewId = it },
                onAdd = {
                    editingView = com.blife_os.bisto.core.SheetViewDef(
                        id = "",
                        name = "",
                        kind = com.blife_os.bisto.core.ViewKind.BOARD,
                        config = com.blife_os.bisto.core.SheetViewConfig(
                            groupByColumnId = columns.firstOrNull {
                                it.effectiveType == com.blife_os.bisto.core.CellType.STATUS ||
                                    it.effectiveType == com.blife_os.bisto.core.CellType.SELECT
                            }?.id.orEmpty()
                        )
                    )
                },
                onEdit = { editingView = it.toDef() },
                onRules = { rulesOpen = true }
            )
            if (current.type == SheetType.WEIGHTED) {
                val weightIndex = columns.indexOfFirst { it.kind == ColumnKind.WEIGHT }
                val final = SheetMath.weightedFinal(
                    rows.indices.map { rowIndex ->
                        val cells = allStrings[rowIndex]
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
                    rows.indices.map { rowIndex ->
                        SheetGrid.computed(
                            ColumnKind.PERCENT,
                            allStrings[rowIndex],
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
            val searched = remember(rows, allStrings, searchQuery) {
                if (searchQuery.isBlank()) {
                    rows
                } else {
                    rows.filterIndexed { index, _ ->
                        allStrings[index].any { it.contains(searchQuery, ignoreCase = true) }
                    }
                }
            }
            val rowData = remember(searched, rows, allTyped) {
                val indexById = rows.withIndex().associate { (index, row) -> row.id to index }
                searched.map { row ->
                    com.blife_os.bisto.core.SheetRowData(
                        id = row.id,
                        position = row.position,
                        cells = allTyped.getOrElse(indexById[row.id] ?: -1) { emptyList() },
                        createdAt = row.createdAt,
                        updatedAt = row.updatedAt,
                        stableId = row.stableId
                    )
                }
            }
            val shown = remember(searched, rowData, columns, activeConfig, activeView) {
                if (activeView == null) {
                    searched
                } else {
                    val ordered = com.blife_os.bisto.core.SheetViews
                        .apply(rowData, columns, activeConfig)
                        .map { it.id }
                    val byId = searched.associateBy { it.id }
                    ordered.mapNotNull { byId[it] }
                }
            }
            if (activeKind != com.blife_os.bisto.core.ViewKind.GRID) {
                when (activeKind) {
                    com.blife_os.bisto.core.ViewKind.BOARD -> SheetBoardView(
                        columns = columns,
                        rows = rowData,
                        config = activeConfig,
                        onMoveToGroup = { rowId, group ->
                            if (activeConfig.groupByColumnId.isNotBlank()) {
                                viewModel.setCellByColumnId(
                                    rowId, activeConfig.groupByColumnId, group
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                        targets = referenceTargets
                    )
                    com.blife_os.bisto.core.ViewKind.GALLERY -> SheetGalleryView(
                        columns = columns,
                        rows = rowData,
                        config = activeConfig,
                        modifier = Modifier.weight(1f),
                        targets = referenceTargets
                    )
                    else -> SheetTimelineView(
                        columns = columns,
                        rows = rowData,
                        config = activeConfig,
                        modifier = Modifier.weight(1f),
                        targets = referenceTargets
                    )
                }
            } else {
            LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                itemsIndexed(items = shown, key = { _, row -> row.id }) { index, row ->
                    val fullIndex = rows.indexOfFirst { it.id == row.id }.coerceAtLeast(0)
                    val cells = allStrings.getOrElse(fullIndex) { emptyList() }
                    val typedCells = allTyped.getOrElse(fullIndex) { emptyList() }
                    val ruleStyle = com.blife_os.bisto.core.ConditionalRules.evaluate(
                        rules, columns, index, typedCells
                    )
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
                            .background(
                                ruleStyle.row.fillColor.let { ruleColor(it) }
                                    ?.copy(alpha = 0.25f) ?: tint ?: Color.Transparent
                            )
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
                            rowCount = shown.size,
                            ink = skinInk,
                            ground = Color(skin.headerGround),
                            onMove = { fromShown, toShown ->
                                // Drag indices are into the shown (maybe filtered) list;
                                // the move itself works on the full row list by identity.
                                // shown may have shrunk since the gesture started.
                                val fromFull = rows.indexOfFirst { it.id == shown.getOrNull(fromShown)?.id }
                                val toFull = if (shown.isEmpty()) -1 else rows.indexOfFirst {
                                    it.id == shown.getOrNull(toShown.coerceIn(0, shown.lastIndex))?.id
                                }
                                if (fromFull >= 0 && toFull >= 0) viewModel.moveRow(fromFull, toFull)
                            }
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
                                    visibleIndices.forEach { visibleIndex ->
                                        val column = columns[visibleIndex]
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
                            visibleIndices.forEach { columnIndex ->
                                val column = columns[columnIndex]
                                val width = widthFor(column)
                                val cellStyle = ruleStyle.cells[columnIndex]
                                when {
                                    column.effectiveType in PICKER_TYPES ||
                                        column.effectiveType == com.blife_os.bisto.core.CellType.FORMULA ||
                                        column.effectiveType == com.blife_os.bisto.core.CellType.CREATED_TIME ||
                                        column.effectiveType == com.blife_os.bisto.core.CellType.LAST_MODIFIED ||
                                        typedCells.getOrNull(columnIndex)?.unknown == true ->
                                        TypedDisplayCell(
                                            text = cellDisplayText(
                                                columns, allTyped, fullIndex, columnIndex,
                                                row.createdAt, row.updatedAt,
                                                referenceTargets
                                            ),
                                            word = cellStyle?.word.orEmpty(),
                                            width = width,
                                            ink = cellStyle?.textColor?.let { ruleColor(it) }
                                                ?: skinInk,
                                            fill = cellStyle?.fillColor?.let { ruleColor(it) }
                                                ?.copy(alpha = 0.25f),
                                            bold = cellStyle?.bold == true,
                                            line = Color(skin.line),
                                            imagePath = typedCells.getOrNull(columnIndex)
                                                ?.takeIf {
                                                    column.effectiveType ==
                                                        com.blife_os.bisto.core.CellType.IMAGE
                                                }?.value
                                                ?: referenceImage(
                                                    typedCells.getOrNull(columnIndex),
                                                    referenceTargets
                                                ),
                                            onTap = {
                                                if (column.effectiveType ==
                                                    com.blife_os.bisto.core.CellType.BOOLEAN ||
                                                    column.effectiveType ==
                                                        com.blife_os.bisto.core.CellType.CHECKBOX
                                                ) {
                                                    val now = typedCells
                                                        .getOrNull(columnIndex)?.value == "true"
                                                    viewModel.setCell(
                                                        row.id, columnIndex, (!now).toString()
                                                    )
                                                } else if (!column.computed) {
                                                    typedCellTarget = row.id to columnIndex
                                                }
                                            }
                                        )
                                    column.kind == ColumnKind.PERCENT -> ComputedCell(
                                        text = SheetMath.formatPercent(percent),
                                        width = width,
                                        color = SheetMath.band(percent, bands)
                                            ?.let { com.blife_os.bisto.core.Contrast.adjust(bandColor(it).toArgb().toLong() and 0xFFFFFFFFL, skin.ground) }
                                            ?.let { Color(it) }
                                            ?: skinInk,
                                        line = Color(skin.line)
                                    )
                                    column.kind == ColumnKind.SHARE -> ComputedCell(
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
                                        ink = cellStyle?.textColor?.let { ruleColor(it) } ?: skinInk,
                                        line = Color(skin.line),
                                        word = cellStyle?.word?.ifBlank { null }
                                            ?: SheetMath.wordFor(
                                                SheetMath.parseNumber(cells.getOrNull(columnIndex)),
                                                column.wordRule
                                            ),
                                        onValueChange = { value ->
                                        if (!viewModel.setCell(row.id, columnIndex, value)) {
                                            scope.launch {
                                                snackbarHost.showSnackbar(
                                                    exportContext.getString(R.string.sheet_restrict_refused)
                                                )
                                            }
                                        }
                                    }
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
                                    val to = if (shown.isEmpty()) from
                                        else (from + steps).coerceIn(0, shown.lastIndex)
                                    if (to != from) {
                                        val fromFull = rows.indexOfFirst {
                                            it.id == shown.getOrNull(from)?.id
                                        }
                                        val toFull = rows.indexOfFirst {
                                            it.id == shown.getOrNull(to)?.id
                                        }
                                        if (fromFull >= 0 && toFull >= 0) {
                                            viewModel.moveRow(fromFull, toFull)
                                        }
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
                            onRelated = { rowRelatedStableId = row.stableId },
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
                                visibleIndices.forEach { columnIndex ->
                                    val column = columns[columnIndex]
                                    val width = widthFor(column)
                                    val value = if (!column.footer) null
                                    else (com.blife_os.bisto.core.SheetCompute.footer(
                                        columns,
                                        allTyped,
                                        columnIndex
                                    ) as? com.blife_os.bisto.core.Formula.Result.Value)?.value
                                        ?: when (column.kind) {
                                        ColumnKind.FORMULA -> SheetMath.formula(
                                            column.formula.map { index ->
                                                columns.getOrNull(index)?.let { source ->
                                                    SheetGrid.footer(
                                                        source,
                                                        allStrings.map { cells ->
                                                            cells.getOrNull(index).orEmpty()
                                                        }
                                                    )
                                                }
                                            },
                                            column.formulaOp
                                        )
                                        ColumnKind.SUM, ColumnKind.AVERAGE, ColumnKind.COUNT -> SheetGrid.footer(
                                            column,
                                            allStrings.map { cells ->
                                                cells.getOrNull(columnIndex).orEmpty()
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
                val specials = com.blife_os.bisto.core.SpecialRows.decode(current.specialRowsJson)
                if (specials.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(skin.computedGround))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            val table = allStrings
                            specials.forEach { special ->
                                val value = com.blife_os.bisto.core.SpecialRows.value(
                                    special, table, columns
                                )
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                    Text(
                                        text = com.blife_os.bisto.core.SpecialRows.label(special),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = skinInk,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = value.ifBlank { "–" },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = skinInk
                                    )
                                }
                            }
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
            onSaveAsModel = { name, overwriteId, done ->
                viewModel.saveAsModel(name, overwriteId, done)
            },
            savedModels = savedModels,
            onUpdatePreview = { model -> viewModel.updatePreview(model) },
            onApplyUpdate = { model -> viewModel.applyUpdateFromModel(model) },
            onSpecialRows = { specials -> viewModel.setSpecialRows(specials) },
            savedThemes = savedThemes,
            onTheme = { theme -> viewModel.setTheme(theme) },
            onSaveTheme = { theme -> viewModel.saveThemeAs(theme) },
            onDeleteTheme = { name -> viewModel.deleteTheme(name) },
            onExport = { kind ->
                scope.launch {
                    val payload = kotlinx.coroutines.withContext(
                        kotlinx.coroutines.Dispatchers.IO
                    ) { exportPayload() }
                    pendingPayload = payload
                    val warnings = com.blife_os.bisto.core.SheetExchange
                        .exportWarnings(payload, kind)
                    pendingWarnings = warnings
                    if (warnings.isEmpty()) {
                        exporting = kind
                        val name = current.title.ifBlank { "sheet" }
                        saveFile.launch(
                            if (kind == com.blife_os.bisto.core.SheetExchange.Kind.CSV) {
                                "$name.csv"
                            } else {
                                "$name.bcsv"
                            }
                        )
                    } else {
                        exportWarning = kind
                    }
                }
            }
        )
    }

    editingView?.let { def ->
        SheetViewConfigDialog(
            initial = def,
            columns = columns,
            onSave = { saved ->
                viewModel.saveView(saved) { newId ->
                    activeViewId = newId
                    editingView = null
                }
            },
            onDelete = def.id.toLongOrNull()?.let { viewId ->
                {
                    viewModel.deleteView(viewId)
                    if (activeViewId == viewId) activeViewId = null
                    editingView = null
                }
            },
            onDismiss = { editingView = null }
        )
    }
    if (rulesOpen && current != null) {
        SheetRulesDialog(
            rules = rules,
            columns = columns,
            onChange = { viewModel.setRules(it) },
            onDismiss = { rulesOpen = false }
        )
    }
    typedCellTarget?.let { (rowId, columnIndex) ->
        val row = rows.firstOrNull { it.id == rowId }
        val column = columns.getOrNull(columnIndex)
        if (row != null && column != null) {
            TypedCellDialog(
                column = column,
                cell = SheetCodec.decodeCells(row.cellsJson)
                    .getOrNull(columnIndex)
                    ?: com.blife_os.bisto.core.TypedCell.text(""),
                people = people,
                onSave = { value, label, mode, kind, snapshotAt, image ->
                    val parsed = com.blife_os.bisto.core.SheetTypes
                        .parse(column, value, label, mode, kind, snapshotAt, image)
                    when (parsed) {
                        is com.blife_os.bisto.core.SheetTypes.Parsed.Ok ->
                            viewModel.setTypedCell(rowId, columnIndex, parsed.cell)
                        is com.blife_os.bisto.core.SheetTypes.Parsed.Refused -> false
                    }
                },
                onDismiss = { typedCellTarget = null }
            )
        }
    }
    if (historyOpen) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { historyOpen = false },
            sheetState = androidx.compose.material3
                .rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            SheetHistorySheetContent(
                viewModel = viewModel,
                onMessage = { text ->
                    scope.launch { snackbarHost.showSnackbar(text) }
                },
                onClose = { historyOpen = false }
            )
        }
    }
    if (relatedOpen && current != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { relatedOpen = false },
            title = { Text(stringResource(R.string.idea_related)) },
            text = {
                com.blife_os.bisto.ui.components.RelatedItemsSection(
                    ref = com.blife_os.bisto.core.EntityRef(
                        com.blife_os.bisto.core.EntityKind.SHEET, current.stableId
                    ),
                    onOpen = onOpenRelated?.let { open ->
                        { ref -> relatedOpen = false; open(ref) }
                    }
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = { relatedOpen = false }
                ) { Text(stringResource(R.string.common_done)) }
            }
        )
    }
    rowRelatedStableId?.let { stableId ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { rowRelatedStableId = null },
            title = { Text(stringResource(R.string.idea_related)) },
            text = {
                com.blife_os.bisto.ui.components.RelatedItemsSection(
                    ref = com.blife_os.bisto.core.EntityRef(
                        com.blife_os.bisto.core.EntityKind.SHEET_ROW, stableId
                    ),
                    onOpen = onOpenRelated?.let { open ->
                        { ref -> rowRelatedStableId = null; open(ref) }
                    }
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = { rowRelatedStableId = null }
                ) { Text(stringResource(R.string.common_done)) }
            }
        )
    }
    exportWarning?.let { kind ->
        AlertDialog(
            onDismissRequest = { exportWarning = null },
            title = { Text(stringResource(R.string.sheet_export_warning_title)) },
            text = {
                Column {
                    pendingWarnings.forEach { warning -> Text("• " + warning) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    exporting = kind
                    exportWarning = null
                    val name = current?.title?.ifBlank { "sheet" } ?: "sheet"
                    saveFile.launch(
                        if (kind == com.blife_os.bisto.core.SheetExchange.Kind.CSV) {
                            "$name.csv"
                        } else {
                            "$name.bcsv"
                        }
                    )
                }) { Text(stringResource(R.string.sheet_export)) }
            },
            dismissButton = {
                TextButton(onClick = { exportWarning = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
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
                columnIndex = renaming,
                columns = columns,
                columnCount = columns.size,
                onSave = { updated -> viewModel.setColumn(renaming, updated); renamingColumn = null },
                onDelete = if (columns.size > 1) {
                    { viewModel.deleteColumn(renaming); renamingColumn = null }
                } else {
                    null
                },
                onDismiss = { renamingColumn = null }
            )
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
    columnIndex: Int = -1,
    columns: List<SheetColumn> = emptyList(),
    columnCount: Int,
    onSave: (SheetColumn) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var confirmingDelete by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(column.name) }
    var kind by remember { mutableStateOf(column.kind) }
    var rule by remember { mutableStateOf(column.rule) }
    var choices by remember { mutableStateOf(column.choices.joinToString(", ")) }
    var formula by remember { mutableStateOf(column.formula) }
    var op by remember { mutableStateOf(column.formulaOp) }
    var wordMin by remember { mutableStateOf(column.wordRule?.min?.let { SheetMath.formatNumber(it) } ?: "") }
    var word by remember { mutableStateOf(column.wordRule?.word.orEmpty()) }
    var cellType by remember { mutableStateOf(column.effectiveType) }
    var formulaExpr by remember {
        mutableStateOf(
            com.blife_os.bisto.core.Formula.toDisplay(column.formulaExpr, columns)
        )
    }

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
                Text(stringResource(R.string.sheet_column_type), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    com.blife_os.bisto.core.CellType.entries
                        .forEach { option ->
                            FilterChip(
                                selected = cellType == option,
                                onClick = { cellType = option },
                                label = { Text(cellTypeLabel(option)) }
                            )
                        }
                }
                if (cellType == com.blife_os.bisto.core.CellType.FORMULA) {
                    OutlinedTextField(
                        value = formulaExpr,
                        onValueChange = { formulaExpr = it },
                        label = { Text(stringResource(R.string.sheet_column_formula_expr)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    val issue = com.blife_os.bisto.core.Formula.checkColumns(formulaExpr, columns)
                    if (issue is com.blife_os.bisto.core.Formula.Check.Problem &&
                        formulaExpr.isNotBlank()
                    ) {
                        Text(
                            text = issue.reason.name + " " + issue.detail,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (cellType == com.blife_os.bisto.core.CellType.SELECT ||
                    cellType == com.blife_os.bisto.core.CellType.MULTI_SELECT ||
                    cellType == com.blife_os.bisto.core.CellType.STATUS
                ) {
                    OutlinedTextField(
                        value = choices,
                        onValueChange = { choices = it },
                        label = { Text(stringResource(R.string.sheet_column_choices)) },
                        modifier = Modifier.fillMaxWidth()
                    )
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
                        (0 until columnCount).filter { it != columnIndex }.forEach { index ->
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
                if (onDelete != null) {
                    Spacer(Modifier.size(12.dp))
                    if (confirmingDelete) {
                        Text(
                            text = stringResource(R.string.sheet_column_delete_body, column.name),
                            style = MaterialTheme.typography.bodySmall
                        )
                        TextButton(onClick = onDelete) {
                            Text(
                                stringResource(R.string.sheet_column_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        TextButton(onClick = { confirmingDelete = true }) {
                            Text(
                                stringResource(R.string.sheet_column_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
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
                        formula = formula.filter { it != columnIndex },
                        formulaOp = op,
                        wordRule = if (min != null && word.isNotBlank()) com.blife_os.bisto.core.WordRule(min, word) else null,
                        unknownKind = if (kind == column.kind) column.unknownKind else "",
                        unknownRule = if (rule == column.rule) column.unknownRule else "",
                        unknownOp = if (op == column.formulaOp) column.unknownOp else "",
                        type = cellType,
                        unknownType = if (cellType == column.effectiveType) {
                            column.unknownType
                        } else {
                            ""
                        },
                        formulaExpr = com.blife_os.bisto.core.Formula
                            .toStored(formulaExpr, columns)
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
    onDelete: () -> Unit,
    onRelated: () -> Unit = {}
) {
    Row(
        modifier = Modifier.width(ROW_ACTION_WIDTH),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (revealed) {
            // A double tap is what shows the delete, so a slip while dragging cannot wipe a row.
            val deleteLabel = stringResource(R.string.a11y_delete_row)
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = deleteLabel }
            ) {
                Text(
                    text = "\u2715",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        } else {
            val handleLabel = stringResource(R.string.a11y_row_handle)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(ROW_ACTION_WIDTH)
                    .semantics { contentDescription = handleLabel }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { onReveal() },
                            // Long-press the handle: this row's Related Items.
                            onLongPress = { onRelated() }
                        )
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
    onSaveAsModel: (String, Long?, (com.blife_os.bisto.core.SheetModels.SaveResult) -> Unit) -> Unit,
    savedModels: List<com.blife_os.bisto.core.SheetModel> = emptyList(),
    onUpdatePreview: (com.blife_os.bisto.core.SheetModel) -> List<com.blife_os.bisto.core.SheetConfigChange> = { emptyList() },
    onApplyUpdate: (com.blife_os.bisto.core.SheetModel) -> Unit = {},
    onSpecialRows: (List<com.blife_os.bisto.core.SpecialRow>) -> Unit = {},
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
    var confirmingUpdate by remember { mutableStateOf<com.blife_os.bisto.core.SheetModel?>(null) }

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
                SettingsSection(title = stringResource(R.string.sheet_section_appearance)) {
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
                    if (!sheet.coverUri.isNullOrBlank()) {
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
                }
                SettingsSection(title = stringResource(R.string.sheet_section_data)) {
                if (sheet.type == SheetType.EXAMES || sheet.type == SheetType.WEIGHTED) {
                    Spacer(Modifier.size(10.dp))
                    SettingsSwitchRow(
                        title = stringResource(R.string.sheet_restrict_title),
                        body = stringResource(R.string.sheet_restrict_body),
                        checked = sheet.restrictScores,
                        onCheckedChange = onRestrictScores
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.sheet_band_settings),
                        style = MaterialTheme.typography.labelMedium
                    )
                    BandEditor(bands = bands, onBands = onBands)
                } else if (columns.any { it.kind == ColumnKind.PERCENT }) {
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.sheet_band_settings),
                        style = MaterialTheme.typography.labelMedium
                    )
                    BandEditor(bands = bands, onBands = onBands)
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.sheet_special_rows),
                    style = MaterialTheme.typography.titleSmall
                )
                SpecialRowsEditor(
                    specials = com.blife_os.bisto.core.SpecialRows.decode(sheet.specialRowsJson),
                    columns = columns,
                    onChange = onSpecialRows
                )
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
                }
                SettingsSection(title = stringResource(R.string.sheet_section_exchange)) {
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
                }
                SettingsSection(title = stringResource(R.string.sheet_section_model)) {
                val sourceModel = savedModels.firstOrNull { it.id == sheet.sourceModelId }
                if (sourceModel != null) {
                    Text(
                        text = stringResource(R.string.sheet_source_model, sourceModel.name),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val changes = onUpdatePreview(sourceModel)
                    if (changes.isEmpty()) {
                        Text(
                            text = stringResource(R.string.sheet_update_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        TextButton(onClick = { confirmingUpdate = sourceModel }) {
                            Text(stringResource(R.string.sheet_update_from_model))
                        }
                    }
                }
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
                            is com.blife_os.bisto.core.SheetModels.SaveResult.NeedsOverwrite ->
                                stringResource(R.string.sheet_model_overwrite_body)
                            is com.blife_os.bisto.core.SheetModels.SaveResult.Refused -> stringResource(
                                when (answer.reason) {
                                    com.blife_os.bisto.core.SheetModels.Refusal.EMPTY -> R.string.sheet_model_refused_empty
                                    com.blife_os.bisto.core.SheetModels.Refusal.TOO_LONG -> R.string.sheet_model_refused_long
                                    com.blife_os.bisto.core.SheetModels.Refusal.DUPLICATE -> R.string.sheet_model_refused_duplicate
                                    com.blife_os.bisto.core.SheetModels.Refusal.EMPTY_SHEET -> R.string.sheet_model_refused_empty_sheet
                                    com.blife_os.bisto.core.SheetModels.Refusal.SAME_SHAPE -> R.string.sheet_model_refused_same_shape
                                    com.blife_os.bisto.core.SheetModels.Refusal.NO_COLUMNS -> R.string.model_no_columns
                                    com.blife_os.bisto.core.SheetModels.Refusal.TOO_MANY_COLUMNS -> R.string.model_too_many_columns
                                }
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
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
                                is com.blife_os.bisto.core.SheetModels.SaveResult.NeedsOverwrite ->
                                    stringResource(R.string.sheet_model_overwrite_body)
                                is com.blife_os.bisto.core.SheetModels.SaveResult.Refused -> stringResource(
                                    when (answer.reason) {
                                        com.blife_os.bisto.core.SheetModels.Refusal.EMPTY -> R.string.sheet_model_refused_empty
                                        com.blife_os.bisto.core.SheetModels.Refusal.TOO_LONG -> R.string.sheet_model_refused_long
                                        com.blife_os.bisto.core.SheetModels.Refusal.DUPLICATE -> R.string.sheet_model_refused_duplicate
                                        com.blife_os.bisto.core.SheetModels.Refusal.EMPTY_SHEET -> R.string.sheet_model_refused_empty_sheet
                                        com.blife_os.bisto.core.SheetModels.Refusal.SAME_SHAPE -> R.string.sheet_model_refused_same_shape
                                    com.blife_os.bisto.core.SheetModels.Refusal.NO_COLUMNS -> R.string.model_no_columns
                                    com.blife_os.bisto.core.SheetModels.Refusal.TOO_MANY_COLUMNS -> R.string.model_too_many_columns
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
                val pending = modelAnswer as? com.blife_os.bisto.core.SheetModels.SaveResult.NeedsOverwrite
                TextButton(onClick = {
                    onSaveAsModel(modelName, pending?.existingId) { answer ->
                        modelAnswer = answer
                        if (answer is com.blife_os.bisto.core.SheetModels.SaveResult.Saved) naming = false
                    }
                }) {
                    Text(
                        stringResource(
                            if (pending != null) R.string.sheet_model_overwrite
                            else R.string.common_save
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { naming = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    confirmingUpdate?.let { model ->
        val changes = onUpdatePreview(model)
        AlertDialog(
            onDismissRequest = { confirmingUpdate = null },
            title = { Text(stringResource(R.string.sheet_update_from_model)) },
            text = {
                Column {
                    Text(stringResource(R.string.sheet_update_from_model_body, model.name))
                    changes.forEach { change ->
                        Text(
                            text = "• " + change.name.lowercase().replace('_', ' '),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onApplyUpdate(model)
                    confirmingUpdate = null
                }) { Text(stringResource(R.string.sheet_update_apply)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingUpdate = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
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
            var pickingTint by remember { mutableStateOf(false) }
            TextButton(onClick = { pickingTint = true }) {
                Text(stringResource(R.string.color_custom))
            }
            if (pickingTint) {
                com.blife_os.bisto.ui.components.BlifeColorPickerDialog(
                    title = stringResource(R.string.sheet_tint_custom),
                    initial = com.blife_os.bisto.core.BlifeColor.normalize(hex),
                    onDismiss = { pickingTint = false },
                    onDone = { chosen ->
                        pickingTint = false
                        chosen?.let {
                            hex = it
                            badHex = false
                            onTint(it)
                        }
                    }
                )
            }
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
internal fun BandEditor(bands: List<ColorBand>, onBands: (List<ColorBand>) -> Unit) {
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
                var pickingBand by remember { mutableStateOf(false) }
                TextButton(onClick = { pickingBand = true }) {
                    Text(stringResource(R.string.color_custom))
                }
                if (pickingBand) {
                    com.blife_os.bisto.ui.components.BlifeColorPickerDialog(
                        title = stringResource(R.string.sheet_band_colour),
                        initial = com.blife_os.bisto.core.BlifeColor.normalize(band.custom),
                        allowClear = true,
                        onDismiss = { pickingBand = false },
                        onDone = { chosen ->
                            pickingBand = false
                            hex = chosen.orEmpty()
                            val next = bands.toMutableList()
                            val target = next.indexOfFirst {
                                it.minPercent == band.minPercent && it.color == band.color
                            }
                            if (target >= 0) {
                                next[target] = band.copy(custom = chosen)
                                onBands(next)
                            }
                        }
                    )
                }
            }
        }
    }
}
