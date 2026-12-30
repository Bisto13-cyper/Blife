package com.blife_os.bisto.ui.sheets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.CellType
import com.blife_os.bisto.core.EntityKind
import com.blife_os.bisto.core.ReferenceMode
import com.blife_os.bisto.core.ColumnFilter
import com.blife_os.bisto.core.ConditionalRule
import com.blife_os.bisto.core.RuleOperator
import com.blife_os.bisto.core.RuleScope
import com.blife_os.bisto.core.SheetColumn
import com.blife_os.bisto.core.SheetCompute
import com.blife_os.bisto.core.SheetRowData
import com.blife_os.bisto.core.SheetTypes
import com.blife_os.bisto.core.SheetViewConfig
import com.blife_os.bisto.core.SheetViewDef
import com.blife_os.bisto.core.SheetViews
import com.blife_os.bisto.core.SortKey
import com.blife_os.bisto.core.TypedCell
import com.blife_os.bisto.core.ViewKind
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.SheetViewEntity
import com.blife_os.bisto.ui.components.UriImage
import com.blife_os.bisto.ui.notes.NoteImages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Localised label for a cell type. */
@Composable
internal fun cellTypeLabel(type: CellType): String = stringResource(
    when (type) {
        CellType.TEXT -> R.string.sheet_type_text
        CellType.NUMBER -> R.string.sheet_type_number
        CellType.BOOLEAN -> R.string.sheet_type_boolean
        CellType.CHECKBOX -> R.string.sheet_type_checkbox
        CellType.DATE -> R.string.sheet_type_date
        CellType.TIME -> R.string.sheet_type_time
        CellType.DATETIME -> R.string.sheet_type_datetime
        CellType.SELECT -> R.string.sheet_type_select
        CellType.MULTI_SELECT -> R.string.sheet_type_multi_select
        CellType.STATUS -> R.string.sheet_type_status
        CellType.PROGRESS -> R.string.sheet_type_progress
        CellType.RATING -> R.string.sheet_type_rating
        CellType.URL -> R.string.sheet_type_url
        CellType.EMAIL -> R.string.sheet_type_email
        CellType.PHONE -> R.string.sheet_type_phone
        CellType.IMAGE -> R.string.sheet_type_image
        CellType.PERSON -> R.string.sheet_type_person
        CellType.RELATION -> R.string.sheet_type_relation
        CellType.FORMULA -> R.string.sheet_type_formula
        CellType.CREATED_TIME -> R.string.sheet_type_created
        CellType.LAST_MODIFIED -> R.string.sheet_type_modified
        CellType.FILE -> R.string.sheet_type_file
    }
)

@Composable
internal fun viewKindLabel(kind: ViewKind): String = stringResource(
    when (kind) {
        ViewKind.GRID -> R.string.sheet_view_grid
        ViewKind.BOARD -> R.string.sheet_view_board
        ViewKind.GALLERY -> R.string.sheet_view_gallery
        ViewKind.TIMELINE -> R.string.sheet_view_timeline
    }
)

internal fun SheetViewEntity.toDef(): SheetViewDef {
    val kind = SheetViews.kindFromWire(kind)
    return SheetViewDef(
        id = id.toString(),
        name = name,
        kind = kind ?: ViewKind.GRID,
        config = SheetViews.decodeConfig(configJson),
        unknownKind = if (kind == null) this.kind else ""
    )
}

/** Chips for the default grid plus every saved view, and the add/edit entry points. */
@Composable
internal fun SheetViewBar(
    views: List<SheetViewEntity>,
    activeViewId: Long?,
    onSelect: (Long?) -> Unit,
    onAdd: () -> Unit,
    onEdit: (SheetViewEntity) -> Unit,
    onRules: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.sheet_views),
            style = MaterialTheme.typography.labelMedium
        )
        FilterChip(
            selected = activeViewId == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.sheet_view_grid)) }
        )
        views.forEach { view ->
            FilterChip(
                selected = activeViewId == view.id,
                onClick = { onSelect(view.id) },
                label = { Text(view.name) }
            )
            if (activeViewId == view.id) {
                TextButton(onClick = { onEdit(view) }) {
                    Text(stringResource(R.string.sheet_view_edit))
                }
            }
        }
        TextButton(onClick = onAdd) { Text(stringResource(R.string.sheet_view_add)) }
        TextButton(onClick = onRules) { Text(stringResource(R.string.sheet_rules)) }
    }
}

/**
 * Display text for one cell, resolving live references against [targets]
 * ("kind:stableId" to current label/image). Snapshot cells ignore the map;
 * missing live targets badge as unresolved. Non-reference cells keep the
 * computed display exactly as before.
 */
@Composable
internal fun cellDisplayText(
    columns: List<SheetColumn>,
    allRows: List<List<TypedCell>>,
    rowIndex: Int,
    columnIndex: Int,
    createdAt: Long,
    updatedAt: Long,
    targets: Map<String, Pair<String, String>>
): String {
    val cell = allRows.getOrNull(rowIndex)?.getOrNull(columnIndex)
    if (cell == null || !cell.isReference || cell.value.isBlank()) {
        return SheetCompute.display(columns, allRows, rowIndex, columnIndex, createdAt, updatedAt)
    }
    val kind = if (cell.type == CellType.PERSON) "person"
        else cell.targetKind.ifBlank { "person" }
    val current = targets["$kind:" + cell.value]
    return com.blife_os.bisto.core.SheetTypes.displayReference(
        cell = cell,
        currentLabel = current?.first,
        snapshotBadge = stringResource(R.string.ref_mode_snapshot),
        unresolvedBadge = stringResource(R.string.ref_unresolved)
    )
}

/** Current (live) or copied (snapshot) image for a reference cell, if any. */
internal fun referenceImage(
    cell: TypedCell?,
    targets: Map<String, Pair<String, String>>
): String? {
    if (cell == null || !cell.isReference || cell.value.isBlank()) return null
    if (cell.referenceMode == ReferenceMode.SNAPSHOT) {
        return cell.imageUri.ifBlank { null }
    }
    val kind = if (cell.type == CellType.PERSON) "person"
        else cell.targetKind.ifBlank { "person" }
    return targets["$kind:" + cell.value]?.second?.ifBlank { null }
        ?: cell.imageUri.ifBlank { null }
}

@Composable
private fun RowCard(
    columns: List<SheetColumn>,
    allRows: List<List<TypedCell>>,
    row: SheetRowData,
    rowIndex: Int,
    config: SheetViewConfig,
    modifier: Modifier = Modifier,
    targets: Map<String, Pair<String, String>> = emptyMap()
) {
    val titleColumn = SheetViews.titleColumn(columns, config)
    val titleIndex = titleColumn?.let { columns.indexOf(it) } ?: 0
    val imageIndex = columns.indexOfFirst { it.effectiveType == CellType.IMAGE }
    val imagePath = if (imageIndex >= 0) row.cells.getOrNull(imageIndex)?.value else null
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(10.dp)
    ) {
        if (!imagePath.isNullOrBlank()) {
            UriImage(
                uri = imagePath,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(90.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(Modifier.size(6.dp))
        }
        Text(
            text = cellDisplayText(
                columns, allRows, rowIndex, titleIndex, row.createdAt, row.updatedAt, targets
            ).ifBlank { "#${row.position + 1}" },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        SheetViews.visibleColumns(columns, config).forEach { column ->
            val index = columns.indexOf(column)
            if (index == titleIndex || index == imageIndex) return@forEach
            val value = cellDisplayText(
                columns, allRows, rowIndex, index, row.createdAt, row.updatedAt, targets
            )
            if (value.isNotBlank()) {
                Text(
                    text = "${column.name}: $value",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Board: groups as columns over the same rows; dragging a card sideways moves its group cell. */
@Composable
internal fun SheetBoardView(
    columns: List<SheetColumn>,
    rows: List<SheetRowData>,
    config: SheetViewConfig,
    onMoveToGroup: (rowId: Long, groupValue: String) -> Unit,
    modifier: Modifier = Modifier,
    targets: Map<String, Pair<String, String>> = emptyMap()
) {
    val allRows = rows.map { it.cells }
    val indexById = rows.mapIndexed { index, row -> row.id to index }.toMap()
    val groups = SheetViews.group(rows, columns, config)
    val groupKeys = groups.keys.toList()
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.sheet_board_move_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            groups.forEach { (group, groupRows) ->
                Column(modifier = Modifier.width(240.dp).fillMaxHeight()) {
                    Text(
                        text = group.ifBlank { stringResource(R.string.sheet_view_none) } +
                            " (${groupRows.size})",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(groupRows, key = { it.id }) { row ->
                            var dragX by remember(row.id) { mutableStateOf(0f) }
                            RowCard(
                                columns = columns,
                                allRows = allRows,
                                row = row,
                                rowIndex = indexById[row.id] ?: 0,
                                config = config,
                                targets = targets,
                                modifier = Modifier.fillMaxWidth().pointerInput(row.id, group) {
                                    detectDragGestures(
                                        onDragEnd = {
                                            val at = groupKeys.indexOf(group)
                                            val target = when {
                                                dragX > 90f -> groupKeys.getOrNull(at + 1)
                                                dragX < -90f -> groupKeys.getOrNull(at - 1)
                                                else -> null
                                            }
                                            if (target != null) onMoveToGroup(row.id, target)
                                            dragX = 0f
                                        },
                                        onDragCancel = { dragX = 0f },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragX += amount.x
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SheetGalleryView(
    columns: List<SheetColumn>,
    rows: List<SheetRowData>,
    config: SheetViewConfig,
    modifier: Modifier = Modifier,
    targets: Map<String, Pair<String, String>> = emptyMap()
) {
    val allRows = rows.map { it.cells }
    val shown = SheetViews.apply(rows, columns, config)
    val indexById = rows.mapIndexed { index, row -> row.id to index }.toMap()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        modifier = modifier.padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(shown, key = { it.id }) { row ->
            RowCard(
                columns = columns,
                allRows = allRows,
                row = row,
                rowIndex = indexById[row.id] ?: 0,
                config = config,
                targets = targets,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun SheetTimelineView(
    columns: List<SheetColumn>,
    rows: List<SheetRowData>,
    config: SheetViewConfig,
    modifier: Modifier = Modifier,
    targets: Map<String, Pair<String, String>> = emptyMap()
) {
    val allRows = rows.map { it.cells }
    val shown = SheetViews.timeline(rows, columns, config)
    val indexById = rows.mapIndexed { index, row -> row.id to index }.toMap()
    val dateColumn = SheetViews.dateColumn(columns, config)
    val dateIndex = dateColumn?.let { columns.indexOf(it) } ?: -1
    LazyColumn(
        modifier = modifier.padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(shown, key = { it.id }) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (dateIndex >= 0) {
                        SheetCompute.display(
                            columns, allRows, indexById[row.id] ?: 0, dateIndex,
                            row.createdAt, row.updatedAt
                        ).ifBlank { stringResource(R.string.sheet_timeline_no_date) }
                    } else {
                        stringResource(R.string.sheet_timeline_no_date)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(110.dp).padding(top = 10.dp)
                )
                RowCard(
                    columns = columns,
                    allRows = allRows,
                    row = row,
                    rowIndex = indexById[row.id] ?: 0,
                    config = config,
                    targets = targets,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** Create/edit one saved view: kind, group-by, multi-sort, filters, visible columns. */
@Composable
internal fun SheetViewConfigDialog(
    initial: SheetViewDef,
    columns: List<SheetColumn>,
    onSave: (SheetViewDef) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var kind by remember { mutableStateOf(initial.kind) }
    var config by remember { mutableStateOf(initial.config) }
    var filterQuery by remember { mutableStateOf("") }
    var filterColumnId by remember {
        mutableStateOf(columns.firstOrNull()?.id.orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial.id.isBlank()) R.string.sheet_view_add
                    else R.string.sheet_view_edit
                )
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.sheet_view_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.sheet_view_kind), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ViewKind.entries.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option },
                            label = { Text(viewKindLabel(option)) }
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.sheet_view_group_by), style = MaterialTheme.typography.titleSmall)
                ColumnChips(
                    columns = columns,
                    selectedId = config.groupByColumnId,
                    allowNone = true,
                    onPick = { config = config.copy(groupByColumnId = it) }
                )
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.sheet_view_sort), style = MaterialTheme.typography.titleSmall)
                config.sort.forEachIndexed { at, key ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${at + 1}. " +
                                (columns.firstOrNull { it.id == key.columnId }?.name ?: "?") +
                                " " + stringResource(
                                    if (key.ascending) R.string.sheet_view_ascending
                                    else R.string.sheet_view_descending
                                ),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            config = config.copy(
                                sort = config.sort.mapIndexed { i, k ->
                                    if (i == at) k.copy(ascending = !k.ascending) else k
                                }
                            )
                        }) { Text("⇅") }
                        TextButton(onClick = {
                            config = config.copy(
                                sort = config.sort.filterIndexed { i, _ -> i != at }
                            )
                        }) { Text("✕") }
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    columns.forEach { column ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                if (config.sort.none { it.columnId == column.id }) {
                                    config = config.copy(
                                        sort = config.sort + SortKey(column.id, true)
                                    )
                                }
                            },
                            label = { Text("+ " + column.name) }
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.sheet_view_filters), style = MaterialTheme.typography.titleSmall)
                config.filters.forEachIndexed { at, filter ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = (columns.firstOrNull { it.id == filter.columnId }?.name
                                ?: "?") + ": " + filter.query,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            config = config.copy(
                                filters = config.filters.filterIndexed { i, _ -> i != at }
                            )
                        }) { Text("✕") }
                    }
                }
                ColumnChips(
                    columns = columns,
                    selectedId = filterColumnId,
                    allowNone = false,
                    onPick = { filterColumnId = it }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        label = { Text(stringResource(R.string.sheet_view_filter_query)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            if (filterQuery.isNotBlank() && filterColumnId.isNotBlank()) {
                                config = config.copy(
                                    filters = config.filters +
                                        ColumnFilter(filterColumnId, filterQuery.trim())
                                )
                                filterQuery = ""
                            }
                        }
                    ) { Text(stringResource(R.string.sheet_view_filter_add)) }
                }
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.sheet_view_visible), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    columns.forEach { column ->
                        val visible = config.visibleColumnIds.isEmpty() ||
                            column.id in config.visibleColumnIds
                        FilterChip(
                            selected = visible,
                            onClick = {
                                val current = if (config.visibleColumnIds.isEmpty()) {
                                    columns.map { it.id }
                                } else {
                                    config.visibleColumnIds
                                }
                                val next = if (column.id in current) {
                                    current - column.id
                                } else {
                                    current + column.id
                                }
                                config = config.copy(
                                    visibleColumnIds = if (next.size == columns.size) {
                                        emptyList()
                                    } else {
                                        next
                                    }
                                )
                            },
                            label = { Text(column.name) }
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.sheet_view_title_column), style = MaterialTheme.typography.titleSmall)
                ColumnChips(
                    columns = columns,
                    selectedId = config.titleColumnId,
                    allowNone = true,
                    onPick = { config = config.copy(titleColumnId = it) }
                )
                Text(stringResource(R.string.sheet_view_date_column), style = MaterialTheme.typography.titleSmall)
                ColumnChips(
                    columns = columns,
                    selectedId = config.dateColumnId,
                    allowNone = true,
                    onPick = { config = config.copy(dateColumnId = it) }
                )
                if (onDelete != null) {
                    Spacer(Modifier.size(8.dp))
                    TextButton(onClick = onDelete) {
                        Text(
                            stringResource(R.string.sheet_view_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.ifBlank { kind.name.lowercase() },
                            kind = kind,
                            config = config,
                            unknownKind = ""
                        )
                    )
                }
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun ColumnChips(
    columns: List<SheetColumn>,
    selectedId: String,
    allowNone: Boolean,
    onPick: (String) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (allowNone) {
            FilterChip(
                selected = selectedId.isBlank(),
                onClick = { onPick("") },
                label = { Text(stringResource(R.string.sheet_view_none)) }
            )
        }
        columns.forEach { column ->
            FilterChip(
                selected = selectedId == column.id,
                onClick = { onPick(column.id) },
                label = { Text(column.name) }
            )
        }
    }
}

/** Conditional rules list + editor. Bands/word presets appear here too and stay editable. */
@Composable
internal fun SheetRulesDialog(
    rules: List<ConditionalRule>,
    columns: List<SheetColumn>,
    onChange: (List<ConditionalRule>) -> Unit,
    onDismiss: () -> Unit
) {
    var editing by remember { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_rules)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                rules.forEachIndexed { at, rule ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { on ->
                                onChange(
                                    rules.mapIndexed { i, r ->
                                        if (i == at) r.copy(enabled = on) else r
                                    }
                                )
                            }
                        )
                        Text(
                            text = ruleSummary(rule, columns),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f).clickable { editing = at }
                        )
                        TextButton(onClick = {
                            onChange(rules.filterIndexed { i, _ -> i != at })
                        }) { Text("✕", color = MaterialTheme.colorScheme.error) }
                    }
                }
                TextButton(onClick = {
                    onChange(
                        rules + ConditionalRule(
                            id = java.util.UUID.randomUUID().toString(),
                            columnId = columns.firstOrNull()?.id.orEmpty(),
                            priority = (rules.maxOfOrNull { it.priority } ?: 0) + 1,
                            fillColor = "#4CB782"
                        )
                    )
                    editing = rules.size
                }) { Text(stringResource(R.string.sheet_rule_add)) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_save)) }
        }
    )
    val at = editing
    if (at != null && at in rules.indices) {
        RuleEditorDialog(
            rule = rules[at],
            columns = columns,
            onSave = { updated ->
                onChange(rules.mapIndexed { i, r -> if (i == at) updated else r })
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

private fun ruleSummary(rule: ConditionalRule, columns: List<SheetColumn>): String {
    val column = columns.firstOrNull { it.id == rule.columnId }?.name ?: "?"
    val scope = rule.unknownScope.ifBlank { rule.scope.name.lowercase() }
    val op = rule.unknownOperator.ifBlank { rule.operator.name.lowercase() }
    val preset = if (rule.preset.isNotBlank()) " (${rule.preset})" else ""
    return "$scope · $column $op ${rule.value}$preset"
}

@Composable
private fun RuleEditorDialog(
    rule: ConditionalRule,
    columns: List<SheetColumn>,
    onSave: (ConditionalRule) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(rule) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_rule_edit)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.sheet_rule_scope), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RuleScope.entries.forEach { scope ->
                        FilterChip(
                            selected = draft.scope == scope && draft.unknownScope.isBlank(),
                            onClick = { draft = draft.copy(scope = scope, unknownScope = "") },
                            label = { Text(scope.name.lowercase()) }
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                ColumnChips(
                    columns = columns,
                    selectedId = draft.columnId,
                    allowNone = true,
                    onPick = { draft = draft.copy(columnId = it) }
                )
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.sheet_rule_operator), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RuleOperator.entries.forEach { op ->
                        FilterChip(
                            selected = draft.operator == op && draft.unknownOperator.isBlank(),
                            onClick = { draft = draft.copy(operator = op, unknownOperator = "") },
                            label = { Text(op.name.lowercase()) }
                        )
                    }
                }
                if (draft.operator == RuleOperator.MATCHES_COLUMN) {
                    Spacer(Modifier.size(8.dp))
                    ColumnChips(
                        columns = columns,
                        selectedId = draft.otherColumnId,
                        allowNone = false,
                        onPick = { draft = draft.copy(otherColumnId = it) }
                    )
                }
                OutlinedTextField(
                    value = draft.value,
                    onValueChange = { draft = draft.copy(value = it) },
                    label = { Text(stringResource(R.string.sheet_rule_value)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.fillColor,
                    onValueChange = { draft = draft.copy(fillColor = it) },
                    label = { Text(stringResource(R.string.sheet_rule_fill_color)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.textColor,
                    onValueChange = { draft = draft.copy(textColor = it) },
                    label = { Text(stringResource(R.string.sheet_rule_text_color)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = draft.bold,
                        onCheckedChange = { draft = draft.copy(bold = it) }
                    )
                    Text(stringResource(R.string.sheet_rule_bold))
                    Spacer(Modifier.width(16.dp))
                    Checkbox(
                        checked = draft.enabled,
                        onCheckedChange = { draft = draft.copy(enabled = it) }
                    )
                    Text(stringResource(R.string.sheet_rule_enabled))
                }
                OutlinedTextField(
                    value = draft.priority.toString(),
                    onValueChange = {
                        draft = draft.copy(priority = it.toIntOrNull() ?: draft.priority)
                    },
                    label = { Text(stringResource(R.string.sheet_rule_priority)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/**
 * Editor for picker/typed cells: select, multi-select, status, person,
 * relation, image, date/time/datetime, progress, rating, boolean/checkbox
 * and the text-like types. Validation is the core parser's; a refusal keeps
 * the dialog open with the reason shown.
 */
@Composable
internal fun TypedCellDialog(
    column: SheetColumn,
    cell: TypedCell,
    people: List<PersonEntity>,
    onSave: (
        value: String, label: String, mode: String, kind: String,
        snapshotAt: Long, image: String
    ) -> Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val type = column.effectiveType
    var value by remember { mutableStateOf(cell.value) }
    var label by remember { mutableStateOf(cell.label) }
    // Phase 7 reference state: explicit live vs snapshot, target kind, image.
    var refMode by remember { mutableStateOf(cell.referenceMode) }
    var targetKind by remember {
        mutableStateOf(
            EntityKind.fromWire(cell.targetKind) ?: EntityKind.PERSON
        )
    }
    var refImage by remember { mutableStateOf(cell.imageUri) }
    var refQuery by remember { mutableStateOf("") }
    var refCandidates by remember {
        mutableStateOf<List<com.blife_os.bisto.core.RelationCandidate>>(emptyList())
    }
    val relationRepo = remember(context) {
        com.blife_os.bisto.data.relation.RelationRepository(
            com.blife_os.bisto.data.BlifeDatabase.get(context)
        )
    }
    if (type == CellType.RELATION) {
        LaunchedEffect(targetKind, refQuery) {
            refCandidates = runCatching {
                relationRepo.candidates(
                    com.blife_os.bisto.core.EntityRef(EntityKind.SHEET_ROW, ""),
                    targetKind, refQuery
                )
            }.getOrDefault(emptyList())
        }
    }
    var refused by remember { mutableStateOf(false) }
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) {
                    NoteImages.copyInto(context, uri)
                }
                if (copied != null) value = copied
            }
        }
    }
    // Null, or the string resource explaining why the picked file was refused.
    var fileProblem by remember { mutableStateOf<Int?>(null) }
    val pickFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                when (val copied = withContext(Dispatchers.IO) {
                    com.blife_os.bisto.ui.notes.NoteAttachments
                        .copyInto(context, uri)
                }) {
                    is com.blife_os.bisto.ui.notes.NoteAttachments.CopyResult.Stored -> {
                        value = copied.target
                        label = copied.displayName
                        fileProblem = null
                    }
                    com.blife_os.bisto.ui.notes.NoteAttachments.CopyResult.TooLarge ->
                        fileProblem = R.string.attach_too_large
                    com.blife_os.bisto.ui.notes.NoteAttachments.CopyResult.Failed ->
                        fileProblem = R.string.sheet_file_attach_failed
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(column.name + " · " + cellTypeLabel(type)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (cell.unknown) {
                    Text(
                        text = stringResource(R.string.sheet_cell_unsupported) +
                            ": " + cell.unknownType,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                when (type) {
                    CellType.SELECT, CellType.STATUS -> {
                        SheetTypes.choicesFor(column).forEach { choice ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable { value = choice }
                                    .padding(vertical = 6.dp)
                            ) {
                                Checkbox(
                                    checked = value == choice,
                                    onCheckedChange = { value = choice }
                                )
                                Text(choice)
                            }
                        }
                    }
                    CellType.MULTI_SELECT -> {
                        val selected = value.split(",").filter { it.isNotBlank() }.toSet()
                        SheetTypes.choicesFor(column).forEach { choice ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable {
                                        val next = if (choice in selected) {
                                            selected - choice
                                        } else {
                                            selected + choice
                                        }
                                        value = next.joinToString(",")
                                    }
                                    .padding(vertical = 6.dp)
                            ) {
                                Checkbox(
                                    checked = choice in selected,
                                    onCheckedChange = null
                                )
                                Text(choice)
                            }
                        }
                    }
                    CellType.BOOLEAN, CellType.CHECKBOX -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = value == "true",
                                onCheckedChange = { value = it.toString() }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (value == "true") "Yes" else "No")
                        }
                    }
                    CellType.RATING -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { star ->
                                TextButton(onClick = { value = star.toString() }) {
                                    Text(
                                        text = if ((value.toIntOrNull() ?: 0) >= star) {
                                            "★"
                                        } else {
                                            "☆"
                                        },
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                }
                            }
                        }
                    }
                    CellType.PERSON -> {
                        Text(
                            stringResource(R.string.sheet_person_pick),
                            style = MaterialTheme.typography.titleSmall
                        )
                        people.forEach { person ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable {
                                        value = person.stableId
                                        label = person.name
                                        refImage = person.photoUri.orEmpty()
                                    }
                                    .padding(vertical = 6.dp)
                            ) {
                                Checkbox(
                                    checked = value == person.stableId ||
                                        value == person.id.toString(),
                                    onCheckedChange = null
                                )
                                Text(person.name)
                            }
                        }
                        if (people.isEmpty()) {
                            Text(
                                text = stringResource(R.string.sheet_view_none),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    CellType.RELATION -> {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            EntityKind.linkable.forEach { option ->
                                FilterChip(
                                    selected = targetKind == option,
                                    onClick = { targetKind = option },
                                    label = {
                                        Text(
                                            stringResource(
                                                when (option) {
                                                    EntityKind.NOTE ->
                                                        R.string.related_kind_note
                                                    EntityKind.IDEA ->
                                                        R.string.related_kind_idea
                                                    EntityKind.SHEET ->
                                                        R.string.related_kind_sheet
                                                    EntityKind.PERSON ->
                                                        R.string.related_kind_person
                                                    else -> R.string.related_kind_project
                                                }
                                            )
                                        )
                                    },
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = refQuery,
                            onValueChange = { refQuery = it },
                            label = { Text(stringResource(R.string.related_search)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (refCandidates.isEmpty()) {
                            Text(
                                text = stringResource(R.string.related_none_found),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        refCandidates.forEach { candidate ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable {
                                        value = candidate.ref.stableId
                                        label = candidate.title
                                        refImage = candidate.imageUri
                                    }
                                    .padding(vertical = 6.dp)
                            ) {
                                Checkbox(
                                    checked = value == candidate.ref.stableId,
                                    onCheckedChange = null
                                )
                                Text(candidate.title)
                            }
                        }
                    }
                    CellType.IMAGE -> {
                        if (value.isNotBlank()) {
                            UriImage(
                                uri = value,
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth().height(140.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.size(8.dp))
                        }
                        TextButton(onClick = { pickImage.launch(arrayOf("image/*")) }) {
                            Text(stringResource(R.string.sheet_image_pick))
                        }
                    }
                    CellType.FILE -> {
                        val stored = value.takeIf { it.isNotBlank() }
                        val exists = stored != null &&
                            com.blife_os.bisto.ui.notes.NoteAttachments
                                .resolve(context, stored) != null
                        if (stored != null) {
                            Text(
                                text = label.ifBlank {
                                    stored.substringAfterLast('/')
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (!exists) {
                                Text(
                                    text = stringResource(
                                        R.string.sheet_file_missing
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Row {
                                TextButton(
                                    enabled = exists,
                                    onClick = {
                                        val result = com.blife_os.bisto
                                            .ui.notes.NoteAttachments.open(
                                                context, stored,
                                                label.ifBlank { stored }
                                            )
                                        fileProblem = if (
                                            result == com.blife_os.bisto.ui.notes
                                                .NoteAttachments.OpenResult.OPENED
                                        ) {
                                            null
                                        } else {
                                            R.string.sheet_file_open_failed
                                        }
                                    }
                                ) {
                                    Text(
                                        stringResource(R.string.sheet_file_open)
                                    )
                                }
                                TextButton(
                                    enabled = exists,
                                    onClick = {
                                        val result = com.blife_os.bisto
                                            .ui.notes.NoteAttachments.share(
                                                context, stored,
                                                label.ifBlank { stored }
                                            )
                                        fileProblem = if (
                                            result == com.blife_os.bisto.ui.notes
                                                .NoteAttachments.OpenResult.OPENED
                                        ) {
                                            null
                                        } else {
                                            R.string.sheet_file_open_failed
                                        }
                                    }
                                ) {
                                    Text(
                                        stringResource(
                                            R.string.sheet_file_share
                                        )
                                    )
                                }
                            }
                        }
                        TextButton(
                            onClick = { pickFile.launch(arrayOf("*/*")) }
                        ) {
                            Text(
                                stringResource(
                                    if (stored == null) {
                                        R.string.sheet_file_pick
                                    } else {
                                        R.string.sheet_file_replace
                                    }
                                )
                            )
                        }
                        Text(
                            text = stringResource(R.string.sheet_file_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        fileProblem?.let { problem ->
                            Text(
                                text = if (problem == R.string.attach_too_large) {
                                    stringResource(
                                        problem,
                                        com.blife_os.bisto.core.BackupFormat
                                            .MAX_ASSET_BYTES / (1024 * 1024)
                                    )
                                } else {
                                    stringResource(problem)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    else -> {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { value = it },
                            label = {
                                Text(
                                    when (type) {
                                        CellType.DATE -> stringResource(R.string.sheet_cell_date_hint)
                                        CellType.TIME -> stringResource(R.string.sheet_cell_time_hint)
                                        CellType.DATETIME ->
                                            stringResource(R.string.sheet_cell_datetime_hint)
                                        else -> column.name
                                    }
                                )
                            },
                            singleLine = true,
                            isError = refused,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (type == CellType.PERSON || type == CellType.RELATION) {
                    Spacer(Modifier.size(10.dp))
                    Row {
                        FilterChip(
                            selected = refMode == ReferenceMode.LIVE,
                            onClick = { refMode = ReferenceMode.LIVE },
                            label = { Text(stringResource(R.string.ref_mode_live)) },
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        FilterChip(
                            selected = refMode == ReferenceMode.SNAPSHOT,
                            onClick = { refMode = ReferenceMode.SNAPSHOT },
                            label = { Text(stringResource(R.string.ref_mode_snapshot)) }
                        )
                    }
                    Text(
                        text = stringResource(
                            if (refMode == ReferenceMode.LIVE) {
                                R.string.ref_mode_live_body
                            } else {
                                R.string.ref_mode_snapshot_body
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (refused) {
                    Text(
                        text = stringResource(R.string.sheet_cell_invalid),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = {
                    if (onSave("", "", "", "", 0L, "")) onDismiss() else refused = true
                }) { Text(stringResource(R.string.sheet_cell_clear)) }
                TextButton(onClick = {
                    // A snapshot is taken now when the target or mode changed;
                    // re-saving the same snapshot keeps its original moment.
                    val snapshotAt = when {
                        refMode != ReferenceMode.SNAPSHOT -> 0L
                        cell.referenceMode == ReferenceMode.SNAPSHOT &&
                            cell.value == value && cell.snapshotAt > 0L ->
                            cell.snapshotAt
                        else -> System.currentTimeMillis()
                    }
                    val kind = when (type) {
                        CellType.PERSON -> EntityKind.PERSON.wire
                        CellType.RELATION -> targetKind.wire
                        else -> ""
                    }
                    if (onSave(value, label, refMode.wire, kind, snapshotAt, refImage)) {
                        onDismiss()
                    } else {
                        refused = true
                    }
                }) { Text(stringResource(R.string.common_save)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/** Parses a rule colour (#RRGGBB) or returns null. */
internal fun ruleColor(hex: String): Color? {
    val cleaned = hex.trim().removePrefix("#")
    if (cleaned.length != 6) return null
    val value = cleaned.toLongOrNull(16) ?: return null
    return Color(0xFF000000L or value)
}
