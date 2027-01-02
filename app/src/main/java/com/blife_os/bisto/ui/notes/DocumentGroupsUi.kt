package com.blife_os.bisto.ui.notes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.DocGroupRef
import com.blife_os.bisto.core.DocumentGroups
import com.blife_os.bisto.core.MarkdownFile
import com.blife_os.bisto.core.SheetTints
import com.blife_os.bisto.data.entity.DocumentGroupEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The groups shelf shared by Notes and Ideas: one tree component, one set of dialogs, so the
 * two modules organise documents identically. Tree maths (children, path, cycle-safe moves,
 * search scope) is core's [DocumentGroups]; this file only draws it.
 */

fun DocumentGroupEntity.toRef(): DocGroupRef = DocGroupRef(id, parentId, name, position)

fun List<DocumentGroupEntity>.refs(): List<DocGroupRef> = map { it.toRef() }

/** A document's cover in a listing, decoded sampled; a missing file draws nothing. */
@Composable
fun CoverThumbnail(coverUri: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var picture by remember(coverUri) {
        mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    }
    LaunchedEffect(coverUri) {
        val target = coverUri ?: return@LaunchedEffect
        picture = withContext(Dispatchers.IO) {
            val file = NoteImages.resolve(context, target)
            when {
                file != null -> NoteImages.decodeSampled(file, 360)?.asImageBitmap()
                target.startsWith("content://") -> runCatching {
                    val bounds = android.graphics.BitmapFactory.Options()
                        .apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(Uri.parse(target))?.use { input ->
                        android.graphics.BitmapFactory.decodeStream(input, null, bounds)
                    }
                    if (bounds.outWidth <= 0) null else {
                        var sample = 1
                        while (bounds.outWidth / (sample * 2) >= 360 ||
                            bounds.outHeight / (sample * 2) >= 720
                        ) sample *= 2
                        val options = android.graphics.BitmapFactory.Options()
                            .apply { inSampleSize = sample }
                        context.contentResolver.openInputStream(Uri.parse(target))?.use { input ->
                            android.graphics.BitmapFactory.decodeStream(input, null, options)
                                ?.asImageBitmap()
                        }
                    }
                }.getOrNull()
                else -> null
            }
        }
    }
    val shown = picture
    if (shown != null) {
        androidx.compose.foundation.Image(
            bitmap = shown,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(12.dp))
        )
    }
}

/** Where the writer is in the tree, and the way back up. */
@Composable
fun GroupBreadcrumb(
    path: List<DocumentGroupEntity>,
    rootLabel: String,
    onRoot: () -> Unit,
    onGroup: (Long) -> Unit
) {
    if (path.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onRoot) { Text(rootLabel) }
        path.forEachIndexed { index, group ->
            Text(
                text = "›",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium
            )
            TextButton(
                onClick = { onGroup(group.id) },
                enabled = index != path.lastIndex
            ) {
                Text(
                    text = (group.icon.ifBlank { "📁" }) + " " + group.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** One group on the shelf, with its menu of organisation actions. */
@Composable
fun GroupCard(
    group: DocumentGroupEntity,
    documentCount: Int,
    subgroupCount: Int,
    onClick: () -> Unit,
    onNewSubgroup: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val tint = SheetTints.parseHex(group.colour)?.let { Color(it) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    tint?.copy(alpha = 0.25f) ?: MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = group.icon.ifBlank { "📁" },
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.group_documents_count, documentCount) +
                    if (subgroupCount > 0) " · " + subgroupCount + " 📁" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            TextButton(onClick = { menu = true }) {
                Text(
                    text = "⋮",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.group_new_sub)) },
                    onClick = { menu = false; onNewSubgroup() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.group_edit)) },
                    onClick = { menu = false; onRename() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.group_move)) },
                    onClick = { menu = false; onMove() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.common_move_up)) },
                    onClick = { menu = false; onMoveUp() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.common_move_down)) },
                    onClick = { menu = false; onMoveDown() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.group_export)) },
                    onClick = { menu = false; onExport() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.group_delete)) },
                    onClick = { menu = false; onDelete() }
                )
            }
        }
    }
}

/** The ⋮ on a document card: move it to a group, or up and down its shelf. */
@Composable
fun DocumentActionsMenu(
    onMoveToGroup: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    /** Ideas only: move to the Done archive (spec §4). */
    onMoveToDone: (() -> Unit)? = null
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { menu = true }) {
            Text(
                text = "⋮",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.group_move_doc)) },
                onClick = { menu = false; onMoveToGroup() }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.common_move_up)) },
                onClick = { menu = false; onMoveUp() }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.common_move_down)) },
                onClick = { menu = false; onMoveDown() }
            )
            if (onMoveToDone != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.ideas_done_move)) },
                    onClick = { menu = false; onMoveToDone() }
                )
            }
        }
    }
}

/** Search scope: everywhere, or this group with its subgroups. */
@Composable
fun SearchScopeChips(scopeAll: Boolean, onScope: (Boolean) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 8.dp)
    ) {
        FilterChip(
            selected = scopeAll,
            onClick = { onScope(true) },
            label = { Text(stringResource(R.string.group_search_all)) }
        )
        FilterChip(
            selected = !scopeAll,
            onClick = { onScope(false) },
            label = { Text(stringResource(R.string.group_search_scope)) }
        )
    }
}

/** Creating or editing a group: name, an emoji, a colour. */
@Composable
fun CreateGroupDialog(
    titleRes: Int,
    onConfirm: (name: String, icon: String, colour: String) -> Unit,
    onDismiss: () -> Unit,
    initialName: String = "",
    initialIcon: String = "📁",
    initialColour: String = "",
    confirmRes: Int = R.string.group_create
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var icon by remember(initialIcon) { mutableStateOf(initialIcon) }
    var colour by remember(initialColour) { mutableStateOf(initialColour) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.group_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it.take(8) },
                    label = { Text(stringResource(R.string.group_icon)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf("📁", "📚", "💡", "🎯", "🌿", "🔥", "🧠", "⭐", "🏠", "💼")
                        .forEach { emoji ->
                            TextButton(onClick = { icon = emoji }) {
                                Text(emoji, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                }
                Spacer(Modifier.size(4.dp))
                Text(
                    text = stringResource(R.string.group_colour),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("", "#E7B24B", "#7BE3B0", "#8CC6FF", "#F2A0B5", "#B39DDB", "#FFAB91")
                        .forEach { hex ->
                            val argb = SheetTints.parseHex(hex)
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        argb?.let { Color(it) }
                                            ?: MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        width = if (colour == hex) 3.dp else 1.dp,
                                        color = if (colour == hex) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        shape = CircleShape
                                    )
                                    .clickable { colour = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (hex.isEmpty()) Text("∅")
                            }
                        }
                    var pickingColour by remember { mutableStateOf(false) }
                    TextButton(onClick = { pickingColour = true }) {
                        Text(stringResource(R.string.color_custom))
                    }
                    if (pickingColour) {
                        com.blife_os.bisto.ui.components.BlifeColorPickerDialog(
                            title = stringResource(R.string.group_colour),
                            initial = colour.takeIf { it.isNotBlank() },
                            allowClear = true,
                            onDismiss = { pickingColour = false },
                            onDone = { chosen ->
                                pickingColour = false
                                colour = chosen.orEmpty()
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), icon.trim(), colour) },
                enabled = name.isNotBlank()
            ) { Text(stringResource(confirmRes)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
fun RenameGroupDialog(
    group: DocumentGroupEntity,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(group.id) { mutableStateOf(group.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.group_rename)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.group_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/**
 * Choosing a new home from the whole tree. When a group itself is moving, destinations that
 * would make a cycle are shown disabled (core's canMove decides), never silently refused.
 */
@Composable
fun MoveToGroupDialog(
    groups: List<DocumentGroupEntity>,
    movingGroupId: Long?,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val refs = groups.refs()
    val byId = groups.associateBy { it.id }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.group_move_to)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                val rootAllowed = movingGroupId == null ||
                    DocumentGroups.canMove(refs, movingGroupId, 0L)
                TextButton(
                    onClick = { onPick(0L) },
                    enabled = rootAllowed,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.group_root),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                DocumentGroups.orderedTree(refs).forEach { node ->
                    val group = byId[node.group.id] ?: return@forEach
                    val allowed = movingGroupId == null ||
                        DocumentGroups.canMove(refs, movingGroupId, group.id)
                    TextButton(
                        onClick = { onPick(group.id) },
                        enabled = allowed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (node.depth * 18).dp)
                    ) {
                        Text(
                            text = group.icon.ifBlank { "📁" } + " " + group.name,
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
fun DeleteGroupDialog(
    group: DocumentGroupEntity,
    parentName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.group_delete)) },
        text = { Text(stringResource(R.string.group_delete_body, parentName)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.common_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/**
 * Group export: warnings first, then a picked folder receives the mirrored tree of Markdown
 * files with their images. [loadDocuments] gathers the documents (with pages) on demand.
 */
@Composable
fun GroupExportFlow(
    groupName: String,
    loadDocuments: suspend () -> List<DocumentExport.GroupDocument>,
    onMessage: (String) -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var documents by remember { mutableStateOf<List<DocumentExport.GroupDocument>?>(null) }
    var warnings by remember { mutableStateOf<List<String>>(emptyList()) }
    val doneText = stringResource(R.string.export_done)
    val failedText = stringResource(R.string.export_failed)

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { loadDocuments() }
        documents = loaded
        warnings = loaded.flatMap { MarkdownFile.exportWarnings(it.title, it.pages) }
            .distinct()
    }

    val treePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val docs = documents
        if (uri == null || docs == null) {
            onDone()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                val root = TreeFolder(context, uri, SafTree.rootDocumentUri(uri))
                val groupFolder = root.child(groupName) ?: root
                DocumentExport.exportGroup(context, groupFolder, docs)
            }
            onMessage(
                buildString {
                    append(
                        if (outcome.failed && outcome.documents == 0) failedText
                        else context.getString(R.string.group_export_done, outcome.documents)
                    )
                    if (outcome.missing.isNotEmpty()) {
                        append("\n")
                        append(
                            context.getString(
                                R.string.import_image_unresolved,
                                outcome.missing.joinToString(", ")
                            )
                        )
                    }
                    if (!outcome.failed) append("\n").append(doneText)
                }
            )
            onDone()
        }
    }

    val loaded = documents
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.group_export)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (loaded == null) {
                    Text(stringResource(R.string.common_loading))
                } else {
                    Text(stringResource(R.string.group_export_done, loaded.size))
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.export_warnings_title),
                        style = MaterialTheme.typography.labelLarge
                    )
                    if (warnings.isEmpty()) {
                        Text(stringResource(R.string.export_no_warnings))
                    } else {
                        warnings.forEach { warning ->
                            Text(
                                text = "• " + warning.substringAfter(": ", warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { treePicker.launch(null) },
                enabled = loaded != null
            ) { Text(stringResource(R.string.export_md_folder)) }
        },
        dismissButton = {
            TextButton(onClick = onDone) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

// ---------- slim list header: title, search, filter, plus ----------

/**
 * The funnel for the filter button. Material's FilterList lives in icons-extended, which
 * this app does not depend on, so the same silhouette is drawn as a tiny vector here
 * instead of adding a dependency for one icon.
 */
private val documentFilterIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DocumentFilter",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(3f, 5f)
            lineTo(21f, 5f)
            lineTo(14f, 13f)
            lineTo(14f, 19f)
            lineTo(10f, 21f)
            lineTo(10f, 13f)
            close()
        }
    }.build()
}

/**
 * One slim row for a document list: the title, a search icon, a filter icon (badged with
 * how many filters are on) and the plus that opens the create chooser. Everything that
 * used to sit always-visible under the title lives behind these three icons now.
 */
@Composable
fun DocumentListHeader(
    title: String,
    searchDescription: String,
    searchOpen: Boolean,
    searchActive: Boolean,
    filterActiveCount: Int,
    plusDescription: String,
    onSearchToggle: () -> Unit,
    onFilter: () -> Unit,
    onPlus: () -> Unit,
    onSettings: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSearchToggle) {
            Icon(
                Icons.Filled.Search,
                contentDescription = searchDescription,
                tint = if (searchOpen || searchActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Box {
            IconButton(onClick = onFilter) {
                Icon(
                    documentFilterIcon,
                    contentDescription = stringResource(R.string.doc_filter),
                    tint = if (filterActiveCount > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            if (filterActiveCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 2.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (filterActiveCount > 9) "9+" else filterActiveCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
        if (onSettings != null) {
            IconButton(onClick = onSettings) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.settings_action),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(
            onClick = onPlus,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = plusDescription,
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

/**
 * The search field behind the header's search icon: it only exists while open, takes
 * focus as it appears, and its close button collapses it (the caller clears the query,
 * so a hidden search can never keep filtering the list unseen).
 */
@Composable
fun DocumentSearchField(
    visible: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    onClose: () -> Unit
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(visible) {
        if (visible) runCatching { focus.requestFocus() }
    }
    AnimatedVisibility(visible = visible) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text(label) },
            singleLine = true,
            leadingIcon = {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.doc_search_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).focusRequester(focus)
        )
    }
}

/** One choice in the plus chooser: a glyph in a disc, what it makes, and what that means. */
data class DocumentPlusOption(
    val glyph: String,
    val label: String,
    val description: String? = null,
    val onClick: () -> Unit
)

/**
 * What the plus opens, the way Sheets' plus offers a sheet or a group: a short list of
 * things to create, inside whichever group is open. Picking one closes the sheet first
 * (the caller's onClick decides what happens next, including a second chooser).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentPlusSheet(
    title: String,
    options: List<DocumentPlusOption>,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.size(8.dp))
            options.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { option.onClick() }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.glyph,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.size(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.titleMedium
                        )
                        option.description?.let { description ->
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.size(20.dp))
        }
    }
}

/**
 * The filter selection behind the header's filter icon: grouped chips that apply as they
 * are tapped, a clear-all, and Done to close. The tab's page-style entry lives at the
 * foot of this sheet, since the slim header row no longer carries its gear.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentFilterSheet(
    activeCount: Int,
    onClear: () -> Unit,
    onTabStyle: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.doc_filters_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onClear, enabled = activeCount > 0) {
                    Text(stringResource(R.string.idea_filter_clear))
                }
            }
            content()
            if (onTabStyle != null) {
                Spacer(Modifier.size(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTabStyle() }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(12.dp))
                    Text(
                        text = stringResource(R.string.tab_style_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
            Spacer(Modifier.size(10.dp))
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.common_done))
            }
            Spacer(Modifier.size(20.dp))
        }
    }
}

/** One labelled group of filter chips inside [DocumentFilterSheet]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterChipGroup(label: String, content: @Composable () -> Unit) {
    Spacer(Modifier.size(14.dp))
    Text(text = label, style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.size(6.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        content()
    }
}

/** Shown in a filter group with nothing to pick yet (no tags in use, say). */
@Composable
fun FilterGroupEmpty(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
