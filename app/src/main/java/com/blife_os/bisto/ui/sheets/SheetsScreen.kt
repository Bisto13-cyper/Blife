package com.blife_os.bisto.ui.sheets

import androidx.compose.foundation.background
import com.blife_os.bisto.ui.components.UriImage
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.blife_os.bisto.R
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.core.SheetColumn
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.core.SheetType
import com.blife_os.bisto.data.entity.SheetEntity
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.blife_os.bisto.ui.components.EmptyState

/**
 * The Sheets tab: a shelf of tables. Each one opens into its own editor; the type decides what
 * the app works out on its own.
 */
@OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
@Composable
fun SheetsScreen(
    onOpenSheet: (Long) -> Unit,
    viewModel: SheetsViewModel = viewModel()
) {
    val sheets by viewModel.sheets.collectAsStateWithLifecycle()
    val savedModels by viewModel.savedModels.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var modelsOpen by remember { mutableStateOf(false) }
    var deletingGroup by remember { mutableStateOf<com.blife_os.bisto.data.entity.SheetGroupEntity?>(null) }
    var editingModel by remember { mutableStateOf<com.blife_os.bisto.core.SheetModel?>(null) }
    val savedThemes by viewModel.sheetThemes.collectAsStateWithLifecycle()
    val defaultTheme by viewModel.sheetTheme.collectAsStateWithLifecycle()
    var plusOpen by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    val chosen = remember { androidx.compose.runtime.mutableStateListOf<Long>() }
    var bulkOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val found by viewModel.found.collectAsStateWithLifecycle()
    var namingGroup by remember { mutableStateOf(false) }
    var groupName by remember { mutableStateOf("") }
    var groupAnswer by remember { mutableStateOf<String?>(null) }
    var renamingGroup by remember { mutableStateOf<com.blife_os.bisto.data.entity.SheetGroupEntity?>(null) }
    val collapsed = remember { androidx.compose.runtime.mutableStateListOf<Long>() }
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    var currentGroup by remember { mutableStateOf(0L) }
    var addingToGroup by remember { mutableStateOf(false) }
    var confirmingBulkDelete by remember { mutableStateOf(false) }
    val groupRefs = remember(groups) {
        groups.map { com.blife_os.bisto.core.GroupRef(it.id, it.name, it.parentId) }
    }
    val sections = remember(sheets, groupRefs, currentGroup) {
        com.blife_os.bisto.core.SheetGroups.level(
            sheets.map { it.id to it.groupId },
            groupRefs,
            currentGroup
        )
    }
    val trail = remember(groupRefs, currentGroup) {
        com.blife_os.bisto.core.SheetGroups.path(groupRefs, currentGroup)
    }

    // Back steps up one level inside the tab before the home handler sees
    // it: clear selection, clear the search query, leave the group for its
    // parent. Registered after HomeScreen's handler, so the dispatcher
    // runs this first while enabled; at the shelf it falls through to the
    // main-tab / exit-confirmation chain.
    val tabBack = com.blife_os.bisto.core.tabBackAction(
        selecting = selecting,
        searchOpen = query.isNotBlank(),
        inGroup = currentGroup != com.blife_os.bisto.core.SheetGroups.NO_GROUP
    )
    androidx.activity.compose.BackHandler(
        enabled = tabBack != com.blife_os.bisto.core.TabBackAction.NONE
    ) {
        when (tabBack) {
            com.blife_os.bisto.core.TabBackAction.CLEAR_SELECTION -> {
                selecting = false
                chosen.clear()
            }
            com.blife_os.bisto.core.TabBackAction.CLOSE_SEARCH -> {
                query = ""
                viewModel.search("")
            }
            com.blife_os.bisto.core.TabBackAction.LEAVE_GROUP ->
                currentGroup = trail.getOrNull(trail.size - 2)?.id
                    ?: com.blife_os.bisto.core.SheetGroups.NO_GROUP
            com.blife_os.bisto.core.TabBackAction.NONE -> Unit
        }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var answer by remember { mutableStateOf<String?>(null) }
    var parsedImport by remember {
        mutableStateOf<SheetsViewModel.ParsedImport.Ready?>(null)
    }
    // preview -> pick merge/replace target -> confirm replace
    var importStage by remember { mutableStateOf("preview") }
    var importTargetId by remember { mutableStateOf<Long?>(null) }
    var exporting by remember { mutableStateOf<com.blife_os.bisto.core.SheetModel?>(null) }
    val saveModel = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val model = exporting
        if (uri != null && model != null) {
            val text = com.blife_os.bisto.core.SheetExchange.toBcsv(
                com.blife_os.bisto.core.SheetPayload(
                    title = model.name,
                    type = model.type,
                    columns = model.columns,
                    bands = model.bands,
                    restrictScores = model.restrictScores,
                    rows = emptyList(),
                    kind = com.blife_os.bisto.core.SheetExchange.KIND_MODEL,
                    description = model.description,
                    note = model.description,
                    specialRows = model.specialRows,
                    rules = model.rules,
                    theme = model.theme,
                    stableId = model.stableId
                )
            )
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                    ?: error("no stream")
            }.isSuccess
            if (!written) answer = context.getString(R.string.sheet_export_failed)
        }
        exporting = null
    }
    fun importRefusalText(message: String): String = context.getString(
        when {
            message.startsWith("version ") -> R.string.sheet_import_refused
            message == "DUPLICATE_NAME" -> R.string.sheet_import_duplicate
            message == "SAME_SHAPE" -> R.string.sheet_import_same_shape
            message == "NOT_A_SHEET" -> R.string.sheet_import_not_ours
            message == "UNREADABLE" -> R.string.sheet_import_unreadable
            message == "EMPTY" -> R.string.sheet_import_empty
            message == "NO_COLUMNS" -> R.string.sheet_import_no_columns
            message == "TOO_MANY_COLUMNS" -> R.string.model_too_many_columns
            message == "TOO_LONG" -> R.string.sheet_model_refused_long
            message == "TOO_LARGE" || message == "TOO_MANY_ROWS" ->
                R.string.sheet_import_too_large
            message == "UNSAFE_ASSET" || message == "BAD_ASSET" ->
                R.string.sheet_import_bad_asset
            message == "DUPLICATE_ID" -> R.string.sheet_import_duplicate_id
            message == "BAD_REFERENCE" -> R.string.sheet_import_bad_reference
            message == "UNKNOWN_TYPE" -> R.string.sheet_import_unknown_type
            else -> R.string.sheet_import_refused
        }
    )

    fun commitImport(
        ready: SheetsViewModel.ParsedImport.Ready,
        mode: com.blife_os.bisto.core.ConflictMode,
        targetId: Long? = null
    ) {
        scope.launch {
            answer = when (val outcome = viewModel.commitImport(ready, mode, targetId)) {
                is SheetsViewModel.ImportOutcome.SheetMade ->
                    context.getString(R.string.sheet_imported_sheet, outcome.title)
                is SheetsViewModel.ImportOutcome.SheetUpdated ->
                    context.getString(
                        R.string.sheet_import_updated, outcome.title, outcome.detail
                    )
                is SheetsViewModel.ImportOutcome.ModelSaved ->
                    context.getString(R.string.sheet_imported_model, outcome.name)
                is SheetsViewModel.ImportOutcome.Refused ->
                    if (outcome.message.length > 40) outcome.message
                    else importRefusalText(outcome.message)
            }
            parsedImport = null
            importStage = "preview"
            importTargetId = null
        }
    }

    val openFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            // Read with the format cap, so an oversize file is refused before it
            // can exhaust memory; preview comes before anything is written.
            // Off the main thread: the cap is 64 MB.
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val limit = com.blife_os.bisto.core.SheetExchange.MAX_TEXT_CHARS
                    val buffer = ByteArray(64 * 1024)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > limit) return@use null
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray().decodeToString()
                }
            }.getOrNull()
            val name = uri.lastPathSegment.orEmpty()
            if (text == null) {
                answer = context.getString(R.string.sheet_import_too_large)
            } else {
                when (val parsed = viewModel.parseImport(text, name)) {
                    is SheetsViewModel.ParsedImport.Refused ->
                        answer = importRefusalText(parsed.message)
                    is SheetsViewModel.ParsedImport.Ready -> {
                        parsedImport = parsed
                        importStage = "preview"
                        importTargetId = null
                    }
                }
            }
        }
    }
    val subject = stringResource(R.string.sheet_subject)
    val exam = stringResource(R.string.sheet_exam)
    val score = stringResource(R.string.sheet_score)
    val max = stringResource(R.string.sheet_max)
    val percent = stringResource(R.string.sheet_percent)
    val weight = stringResource(R.string.sheet_weight)
    val models = remember(savedModels, subject, exam, score, max, percent) {
        com.blife_os.bisto.core.SheetModels.offered(
            viewModel.builtIns(subject, exam, score, max, percent, weight),
            savedModels
        )
    }

    parsedImport?.let { ready ->
        val preview = ready.preview
        val isModel = preview.kind == com.blife_os.bisto.core.SheetExchange.KIND_MODEL
        AlertDialog(
            onDismissRequest = {
                parsedImport = null
                importStage = "preview"
            },
            title = {
                Text(
                    stringResource(
                        R.string.sheet_import_preview_title,
                        preview.title.ifBlank { ready.fileName }
                    )
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Column {
                        Text(
                            text = stringResource(
                                if (isModel) R.string.sheet_import_preview_model
                                else R.string.sheet_import_preview_sheet,
                                preview.rowCount, preview.columnCount,
                                preview.viewCount, preview.ruleCount
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (preview.columnNames.isNotEmpty()) {
                            Text(
                                text = preview.columnNames.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (preview.assetCount > 0) {
                            Text(
                                text = stringResource(
                                    R.string.sheet_import_preview_assets,
                                    preview.assetCount,
                                    (preview.assetBytes / 1024).toInt()
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (preview.referenceCount > 0) {
                            Text(
                                text = stringResource(
                                    R.string.sheet_import_preview_refs,
                                    preview.referenceCount,
                                    preview.unresolvedReferenceCount
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (preview.groupPath.isNotEmpty()) {
                            Text(
                                text = stringResource(
                                    R.string.sheet_import_preview_group,
                                    preview.groupPath.joinToString(" / ")
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        preview.warnings.forEach { warning ->
                            Text(
                                text = "• $warning",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        when (importStage) {
                            "merge", "replace" -> {
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    text = stringResource(
                                        if (importStage == "merge") {
                                            R.string.sheet_import_merge_into
                                        } else {
                                            R.string.sheet_import_replace_which
                                        }
                                    ),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                sheets.forEach { sheet ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                            .clickable { importTargetId = sheet.id }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Checkbox(
                                            checked = importTargetId == sheet.id,
                                            onCheckedChange = { importTargetId = sheet.id }
                                        )
                                        Text(sheet.title)
                                    }
                                }
                                if (sheets.isEmpty()) {
                                    Text(stringResource(R.string.sheet_view_none))
                                }
                            }
                            "confirmReplace" -> {
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    text = stringResource(
                                        R.string.sheet_import_replace_confirm,
                                        sheets.firstOrNull { it.id == importTargetId }
                                            ?.title.orEmpty()
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                when (importStage) {
                    "preview" -> {
                        Row {
                            TextButton(onClick = {
                                commitImport(
                                    ready,
                                    com.blife_os.bisto.core.ConflictMode.CREATE_NEW
                                )
                            }) { Text(stringResource(R.string.sheet_import_create_new)) }
                            if (!isModel) {
                                TextButton(onClick = { importStage = "merge" }) {
                                    Text(stringResource(R.string.sheet_import_merge))
                                }
                                TextButton(onClick = { importStage = "replace" }) {
                                    Text(stringResource(R.string.sheet_import_replace))
                                }
                            } else if (ready.existingModelId != null) {
                                TextButton(onClick = { importStage = "confirmReplace" }) {
                                    Text(stringResource(R.string.sheet_import_replace))
                                }
                            }
                        }
                    }
                    "merge" -> TextButton(
                        onClick = {
                            importTargetId?.let { target ->
                                commitImport(
                                    ready,
                                    com.blife_os.bisto.core.ConflictMode.MERGE,
                                    target
                                )
                            }
                        },
                        enabled = importTargetId != null
                    ) { Text(stringResource(R.string.sheet_import_merge)) }
                    "replace" -> TextButton(
                        onClick = { importStage = "confirmReplace" },
                        enabled = importTargetId != null
                    ) { Text(stringResource(R.string.sheet_import_replace)) }
                    else -> TextButton(
                        onClick = {
                            commitImport(
                                ready,
                                com.blife_os.bisto.core.ConflictMode.REPLACE,
                                importTargetId
                            )
                        },
                        enabled = isModel || importTargetId != null
                    ) {
                        Text(
                            stringResource(R.string.sheet_import_replace),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (importStage == "preview") {
                        parsedImport = null
                    } else {
                        importStage = "preview"
                        importTargetId = null
                    }
                }) {
                    Text(
                        stringResource(
                            if (importStage == "preview") R.string.common_cancel
                            else R.string.sheet_import_back
                        )
                    )
                }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (selecting) {
                // One compact row (item 15): count, then icon controls with
                // the settings gear beside Exit. Five wide text buttons
                // overflowed the phone width and wrapped underneath each
                // other; icons keep every control on the bar, named for
                // accessibility, and the count ellipsises instead.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.sheet_selected, chosen.size),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp).weight(1f)
                    )
                    IconButton(
                        onClick = { addingToGroup = true },
                        enabled = chosen.isNotEmpty()
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.sheet_add_to_group)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.duplicateMany(chosen.toList()) },
                        enabled = chosen.isNotEmpty()
                    ) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = stringResource(R.string.sheet_copy)
                        )
                    }
                    IconButton(
                        onClick = { confirmingBulkDelete = true },
                        enabled = chosen.isNotEmpty()
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.common_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    IconButton(
                        onClick = { bulkOpen = true },
                        enabled = chosen.isNotEmpty()
                    ) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.sheet_bulk_settings)
                        )
                    }
                    IconButton(onClick = { selecting = false; chosen.clear() }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.sheet_selection_exit)
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (plusOpen) {
                    // A short list right above the button, not a screen of its own.
                    Column(
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(vertical = 4.dp)
                    ) {
                        TextButton(onClick = { plusOpen = false; creating = true }) {
                            Text(stringResource(R.string.sheet_new))
                        }
                        TextButton(onClick = { plusOpen = false; namingGroup = true; groupAnswer = null }) {
                            Text(stringResource(R.string.sheet_group_new))
                        }
                    }
                }
                ExtendedFloatingActionButton(
                    onClick = { plusOpen = !plusOpen },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.sheet_add)) }
                )
            }
        }
    ) { padding ->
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
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.sheets_title),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { modelsOpen = true }) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.sheet_models),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.sheets_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                answer?.let { message ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { answer = null }) { Text("✕") }
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; viewModel.search(it) },
                    label = { Text(stringResource(R.string.sheet_search_all)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                )
            }
            if (currentGroup != com.blife_os.bisto.core.SheetGroups.NO_GROUP && trail.isNotEmpty()) {
                item(key = "trail") {
                    // The path back up: every step is a tap, so a deep group is never a trap.
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = {
                            currentGroup = trail.getOrNull(trail.size - 2)?.id
                                ?: com.blife_os.bisto.core.SheetGroups.NO_GROUP
                        }) { Text("\u2039 " + stringResource(R.string.sheet_group_up)) }
                        // Every step of the path is its own tap, like a file browser's path bar,
                        // so a deep group is never a place he has to climb out of one by one.
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            trail.forEachIndexed { index, step ->
                                Text(
                                    text = step.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (index == trail.lastIndex) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable { currentGroup = step.id }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                                if (index != trail.lastIndex) {
                                    Text(
                                        text = "/",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (sheets.isEmpty() && currentGroup == com.blife_os.bisto.core.SheetGroups.NO_GROUP) {
                item {
                    EmptyState(
                        title = stringResource(R.string.sheet_empty),
                        body = stringResource(R.string.sheet_empty_body)
                    )
                }
            }
            val searching = found != null
            if (searching) {
                val results = found.orEmpty()
                if (results.isEmpty()) {
                    item {
                        EmptyState(
                            title = stringResource(R.string.sheet_search_none),
                            body = stringResource(R.string.sheet_search_none_body)
                        )
                    }
                }
                items(items = results, key = { "found-${it.id}" }) { sheet ->
                    SheetCard(sheet = sheet, onClick = { onOpenSheet(sheet.id) })
                }
            }
            // The sheets that live in the group he entered. `level` only answers with the groups
            // inside a level, so without this an entered group showed nothing but the up arrow.
            if (!searching && currentGroup != com.blife_os.bisto.core.SheetGroups.NO_GROUP) {
                val here = sheets.filter { it.groupId == currentGroup }
                if (here.isEmpty() && sections.isEmpty()) {
                    item(key = "empty-here") {
                        EmptyState(
                            title = stringResource(R.string.sheet_empty),
                            body = stringResource(R.string.sheet_empty_body)
                        )
                    }
                }
                items(items = here, key = { "here-${it.id}" }) { sheet ->
                    SheetCard(sheet = sheet, onClick = { onOpenSheet(sheet.id) })
                }
            }
            if (!searching) sections.forEach { section ->
                if (section.groupId != com.blife_os.bisto.core.SheetGroups.NO_GROUP) {
                    item(key = "group-${section.groupId}") {
                        GroupHeader(
                            title = section.title,
                            count = section.sheetIds.size,
                            inside = section.childGroupIds.size,
                            collapsed = section.groupId in collapsed,
                            onToggle = {
                                if (section.groupId in collapsed) collapsed.remove(section.groupId)
                                else collapsed.add(section.groupId)
                            },
                            onOpen = { currentGroup = section.groupId },
                            onRename = {
                                renamingGroup = groups.firstOrNull { it.id == section.groupId }
                            },
                            onDelete = {
                                deletingGroup = groups.firstOrNull { it.id == section.groupId }
                            }
                        )
                    }
                }
                if (section.groupId !in collapsed) {
                    items(items = section.sheetIds.mapNotNull { id -> sheets.firstOrNull { it.id == id } }, key = { it.id }) { sheet ->
                        SheetCard(
                            sheet = sheet,
                            selected = sheet.id in chosen,
                            onClick = {
                                if (selecting) {
                                    if (sheet.id in chosen) chosen.remove(sheet.id) else chosen.add(sheet.id)
                                    if (chosen.isEmpty()) selecting = false
                                } else {
                                    onOpenSheet(sheet.id)
                                }
                            },
                            onLongClick = {
                                selecting = true
                                if (sheet.id !in chosen) chosen.add(sheet.id)
                            }
                        )
                    }
                }
            }
        }
    }

    if (creating) {
        NewSheetDialog(
            models = models,
            groups = groupRefs,
            startGroup = currentGroup,
            onDismiss = { creating = false },
            onCreate = { title, model, chosenGroup ->
                viewModel.createFromModel(title, model, groupId = chosenGroup)
                creating = false
            }
        )
    }

    if (addingToGroup) {
        GroupPickerDialog(
            groups = groupRefs,
            current = com.blife_os.bisto.core.SheetGroups.NO_GROUP,
            onDismiss = { addingToGroup = false },
            onPick = { groupId ->
                viewModel.moveManyToGroup(chosen.toList(), groupId)
                addingToGroup = false
                selecting = false
                chosen.clear()
            }
        )
    }

    if (confirmingBulkDelete) {
        AlertDialog(
            onDismissRequest = { confirmingBulkDelete = false },
            title = { Text(stringResource(R.string.sheet_delete_many_title, chosen.size)) },
            text = { Text(stringResource(R.string.sheet_delete_many_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteMany(chosen.toList())
                    confirmingBulkDelete = false
                    selecting = false
                    chosen.clear()
                }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingBulkDelete = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (bulkOpen) {
        BulkSettingsDialog(
            groups = groups,
            onDismiss = { bulkOpen = false },
            onApply = { tint, groupId, restrict ->
                viewModel.applyToMany(chosen.toList(), tint = tint, groupId = groupId, restrict = restrict)
                bulkOpen = false
                selecting = false
                chosen.clear()
            }
        )
    }

    if (namingGroup) {
        AlertDialog(
            onDismissRequest = { namingGroup = false },
            title = { Text(stringResource(R.string.sheet_group_new)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text(stringResource(R.string.sheet_group_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    groupAnswer?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (val result = viewModel.createGroup(groupName, currentGroup)) {
                            is com.blife_os.bisto.core.SheetGroups.NameResult.Made -> {
                                namingGroup = false
                                groupName = ""
                                groupAnswer = null
                            }
                            is com.blife_os.bisto.core.SheetGroups.NameResult.Refused ->
                                groupAnswer = context.getString(groupRefusal(result.reason))
                        }
                    }
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { namingGroup = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    renamingGroup?.let { group ->
        var edited by remember(group.id) { mutableStateOf(group.name) }
        AlertDialog(
            onDismissRequest = { renamingGroup = null },
            title = { Text(stringResource(R.string.sheet_group_rename)) },
            text = {
                OutlinedTextField(
                    value = edited,
                    onValueChange = { edited = it },
                    label = { Text(stringResource(R.string.sheet_group_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        viewModel.renameGroup(group, edited)
                        renamingGroup = null
                    }
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renamingGroup = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (modelsOpen) {
        // The settings live on their own screen now, one section at a time.
        // A full-screen dialog, not a surface inside the tab (item 15): the
        // tab area sits under Home's profile strip, so an in-tab surface
        // put the settings top bar underneath the top controls. In its own
        // window the bar is at the real top, inset below the status bar by
        // BlifeTopBar itself (decorFitsSystemWindows off, edge-to-edge
        // like the activity).
        Dialog(
            onDismissRequest = { modelsOpen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
        androidx.compose.material3.Surface(
            Modifier.fillMaxSize().navigationBarsPadding()
        ) {
            SheetSettingsScreen(
                models = viewModel.builtIns(subject, exam, score, max, percent, weight) + savedModels,
                groups = groupRefs,
                savedThemes = savedThemes,
                defaultTheme = defaultTheme,
                onTheme = { theme -> viewModel.setDefaultTheme(theme) },
                onSaveTheme = { theme -> viewModel.saveThemeAs(theme) },
                onDeleteTheme = { name -> viewModel.deleteTheme(name) },
                onExportModel = { model -> exporting = model },
                onDuplicateModel = { model ->
                    viewModel.duplicateModel(model) { result ->
                        answer = when (result) {
                            is com.blife_os.bisto.core.SheetModels.SaveResult.Saved ->
                                context.getString(R.string.sheet_model_saved)
                            else -> context.getString(R.string.sheet_model_refused_duplicate)
                        }
                    }
                },
                onDeleteModel = { model -> viewModel.deleteModel(model) },
                onImport = { openFile.launch(arrayOf("*/*")) },
                onRenameGroup = { ref -> renamingGroup = groups.firstOrNull { it.id == ref.id } },
                onDeleteGroup = { ref -> deletingGroup = groups.firstOrNull { it.id == ref.id } },
                onCreateGroup = { name ->
                    scope.launch { viewModel.createGroup(name, currentGroup) }
                },
                onBack = { modelsOpen = false },
                onEditModel = { model -> editingModel = model },
                onNewModel = { editingModel = com.blife_os.bisto.core.SheetModel(
                    key = "new",
                    name = "",
                    type = com.blife_os.bisto.core.SheetType.SIMPLE,
                    columns = listOf(com.blife_os.bisto.core.SheetColumn("A")),
                    bands = com.blife_os.bisto.core.SheetMath.defaultBands()
                ) }
            )
        }
        }
    }

    editingModel?.let { model ->
        // Same full-screen window as the settings above (item 15).
        Dialog(
            onDismissRequest = { editingModel = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
        androidx.compose.material3.Surface(
            Modifier.fillMaxSize().navigationBarsPadding()
        ) {
            ModelEditorScreen(
                start = model,
                savedThemes = savedThemes,
                onSave = { edited, done ->
                    viewModel.saveModel(edited) { result ->
                        done(result)
                        if (result is com.blife_os.bisto.core.SheetModels.SaveResult.Saved) {
                            editingModel = null
                        }
                    }
                },
                onBack = { editingModel = null }
            )
        }
        }
    }

    deletingGroup?.let { group ->
        AlertDialog(
            onDismissRequest = { deletingGroup = null },
            title = { Text(stringResource(R.string.sheet_group_delete_title, group.name)) },
            text = { Text(stringResource(R.string.sheet_group_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteGroup(group)
                    deletingGroup = null
                }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingGroup = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

/**
 * Applies the same settings to every sheet he picked. Each part is optional on purpose: he chooses
 * what to change, and everything he leaves alone stays exactly as it was.
 */
@Composable
private fun BulkSettingsDialog(
    groups: List<com.blife_os.bisto.data.entity.SheetGroupEntity>,
    onDismiss: () -> Unit,
    onApply: (tint: String?, groupId: Long?, restrict: Boolean?) -> Unit
) {
    var tint by remember { mutableStateOf<String?>(null) }
    var groupId by remember { mutableStateOf<Long?>(null) }
    var restrict by remember { mutableStateOf<Boolean?>(null) }
    val tints = listOf(
        "auto" to R.string.sheet_tint_auto,
        "black" to R.string.sheet_tint_black,
        "silver" to R.string.sheet_tint_silver,
        "gold" to R.string.sheet_tint_gold
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_apply_settings)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.sheet_tint), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tints.forEach { (key, label) ->
                        FilterChip(
                            selected = tint == key,
                            onClick = { tint = if (tint == key) null else key },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                Text(stringResource(R.string.sheet_group_move), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = groupId == 0L,
                        onClick = { groupId = if (groupId == 0L) null else 0L },
                        label = { Text(stringResource(R.string.sheet_group_none)) }
                    )
                    groups.forEach { group ->
                        FilterChip(
                            selected = groupId == group.id,
                            onClick = { groupId = if (groupId == group.id) null else group.id },
                            label = { Text(group.name) }
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.sheet_restrict_title),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Checkbox(
                        checked = restrict == true,
                        onCheckedChange = { restrict = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onApply(tint, groupId, restrict) },
                enabled = tint != null || groupId != null || restrict != null
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

private fun groupRefusal(reason: com.blife_os.bisto.core.SheetGroups.Refusal): Int = when (reason) {
    com.blife_os.bisto.core.SheetGroups.Refusal.EMPTY -> R.string.sheet_group_refused_empty
    com.blife_os.bisto.core.SheetGroups.Refusal.TOO_LONG -> R.string.sheet_group_refused_long
    com.blife_os.bisto.core.SheetGroups.Refusal.DUPLICATE -> R.string.sheet_group_refused_duplicate
}

/** A group on the shelf: its name, how many sheets are in it, and a way to fold it away. */
@Composable
private fun GroupHeader(
    title: String,
    count: Int,
    inside: Int = 0,
    collapsed: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit = {},
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The chevron folds the group where it stands; the name opens it.
            Text(
                text = if (collapsed) "\u203A" else "\u2304",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpen)
                    .padding(vertical = 4.dp)
            )
            Text(
                text = if (inside > 0) "$count \u00B7 $inside \u25B8" else count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable(onClick = onOpen).padding(horizontal = 6.dp)
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.sheet_group_menu),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.sheet_group_rename)) },
                    onClick = { menu = false; onRename() }
                )
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.sheet_group_delete)) },
                    onClick = { menu = false; onDelete() }
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SheetCard(
    sheet: SheetEntity,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        // The cover shows on the card in the shelf, not only inside the sheet.
        if (!sheet.coverUri.isNullOrBlank()) {
            UriImage(
                uri = sheet.coverUri,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(110.dp)
            )
        }
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = sheet.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            AssistChip(onClick = onClick, label = { Text(typeLabel(sheet.type)) })
        }
        val columns = SheetCodec.decodeColumns(sheet.columnsJson).map { it.name }
        if (columns.isNotEmpty()) {
            Spacer(Modifier.size(4.dp))
            Text(
                text = columns.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (sheet.note.isNotBlank()) {
            Spacer(Modifier.size(6.dp))
            Text(
                text = sheet.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        }
    }
}

@Composable
fun typeLabel(type: SheetType): String = when (type) {
    SheetType.SIMPLE -> stringResource(R.string.sheet_type_simple)
    SheetType.EXAMES -> stringResource(R.string.sheet_type_exames)
    SheetType.BER -> stringResource(R.string.sheet_type_ber)
    SheetType.WEIGHTED -> stringResource(R.string.sheet_type_weighted)
}

@Composable
private fun typeDescription(type: SheetType): String = when (type) {
    SheetType.SIMPLE -> stringResource(R.string.sheet_type_simple_desc)
    SheetType.EXAMES -> stringResource(R.string.sheet_type_exames_desc)
    SheetType.BER -> stringResource(R.string.sheet_type_ber_desc)
    SheetType.WEIGHTED -> stringResource(R.string.sheet_type_weighted_desc)
}

/**
 * Picking where sheets go: any group at any depth, or none at all. Each row shows its whole path,
 * because two groups can share a name on different branches.
 */
@Composable
private fun GroupPickerDialog(
    groups: List<com.blife_os.bisto.core.GroupRef>,
    current: Long,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_add_to_group)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (current == com.blife_os.bisto.core.SheetGroups.NO_GROUP)
                                MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface
                        )
                        .clickable { onPick(com.blife_os.bisto.core.SheetGroups.NO_GROUP) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(stringResource(R.string.sheet_no_group), style = MaterialTheme.typography.bodyMedium)
                }
                groups.sortedBy { it.id }.forEach { group ->
                    val trail = com.blife_os.bisto.core.SheetGroups.path(groups, group.id)
                        .joinToString(" / ") { it.name }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (current == group.id) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable { onPick(group.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(text = trail, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun NewSheetDialog(
    models: List<com.blife_os.bisto.core.SheetModel>,
    groups: List<com.blife_os.bisto.core.GroupRef> = emptyList(),
    startGroup: Long = com.blife_os.bisto.core.SheetGroups.NO_GROUP,
    onDismiss: () -> Unit,
    onCreate: (String, com.blife_os.bisto.core.SheetModel, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(models.firstOrNull()) }
    var group by remember { mutableStateOf(startGroup) }
    var pickingGroup by remember { mutableStateOf(false) }

    if (pickingGroup) {
        GroupPickerDialog(
            groups = groups,
            current = group,
            onDismiss = { pickingGroup = false },
            onPick = { picked -> group = picked; pickingGroup = false }
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_new)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.sheet_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (groups.isNotEmpty()) {
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.sheet_pick_group),
                        style = MaterialTheme.typography.labelMedium
                    )
                    val here = com.blife_os.bisto.core.SheetGroups.path(groups, group)
                        .joinToString(" / ") { it.name }
                        .ifBlank { stringResource(R.string.sheet_no_group) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { pickingGroup = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(text = here, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.sheet_pick_model),
                    style = MaterialTheme.typography.labelMedium
                )
                models.forEach { model ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (model.key == chosen?.key) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable { chosen = model }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = model.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = model.columns.joinToString(" \u00B7 ") { it.name },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (model.builtIn) {
                            Text(
                                text = stringResource(R.string.sheet_model_builtin),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { chosen?.let { onCreate(title, it, group) } },
                enabled = title.isNotBlank() && chosen != null
            ) { Text(stringResource(R.string.sheet_create)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/** The shapes on offer, and a way to remove the ones he saved himself. */
@Composable
private fun SheetModelsSheet(
    models: List<com.blife_os.bisto.core.SheetModel>,
    answer: String?,
    onImport: () -> Unit,
    onExport: (com.blife_os.bisto.core.SheetModel) -> Unit,
    onDelete: (com.blife_os.bisto.core.SheetModel) -> Unit
) {
    var confirming by remember { mutableStateOf<com.blife_os.bisto.core.SheetModel?>(null) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(text = stringResource(R.string.sheet_models), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(R.string.sheet_models_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        models.forEach { model ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = model.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = model.columns.joinToString(" \u00B7 ") { it.name },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (model.builtIn) {
                    Text(
                        text = stringResource(R.string.sheet_model_builtin),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    TextButton(onClick = { onExport(model) }) {
                        Text(stringResource(R.string.sheet_export))
                    }
                    TextButton(onClick = { confirming = model }) {
                        Text(stringResource(R.string.sheet_model_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        if (models.none { !it.builtIn }) {
            Text(
                text = stringResource(R.string.sheet_models_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.size(10.dp))
        Text(text = stringResource(R.string.sheet_import), style = MaterialTheme.typography.titleSmall)
        Text(
            text = stringResource(R.string.sheet_import_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onImport) { Text(stringResource(R.string.sheet_import)) }
        answer?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    confirming?.let { model ->
        AlertDialog(
            onDismissRequest = { confirming = null },
            title = { Text(stringResource(R.string.sheet_model_delete)) },
            text = { Text(stringResource(R.string.sheet_model_delete_body, model.name)) },
            confirmButton = {
                TextButton(onClick = { onDelete(model); confirming = null }) {
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}
