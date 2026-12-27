package com.blife_os.bisto.ui.notes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
    onMoveDown: () -> Unit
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
