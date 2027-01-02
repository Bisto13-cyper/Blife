package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.DocumentGroups
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.NoteInkMarkup
import com.blife_os.bisto.data.entity.DocumentGroupEntity
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.ui.components.EmptyState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The Notes tab: groups and subgroups as a shelf, documents inside them, pinned first and
 * then in hand order. Search can stay inside the open group (subgroups included) or range
 * over everything.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NotesTabScreen(
    onOpenNote: (Long) -> Unit,
    viewModel: NotesTabViewModel = viewModel()
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val loaded by viewModel.loaded.collectAsStateWithLifecycle()
    val groupError by viewModel.groupError.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    var plusOpen by remember { mutableStateOf(false) }
    var sectionSettingsOpen by remember { mutableStateOf(false) }
    var pinnedOnly by rememberSaveable { mutableStateOf(false) }
    var filterTag by rememberSaveable { mutableStateOf("") }
    var sortName by rememberSaveable { mutableStateOf(NoteSort.HAND.name) }
    val sort = NoteSort.entries.firstOrNull { it.name == sortName } ?: NoteSort.HAND
    var currentGroupId by rememberSaveable { mutableLongStateOf(0L) }
    var scopeAll by rememberSaveable { mutableStateOf(true) }

    val refs = remember(groups) { groups.refs() }
    val groupsById = remember(groups) { groups.associateBy { it.id } }
    // A group that was deleted under us: fall back to the shelf instead of a dead end.
    LaunchedEffect(groups, currentGroupId) {
        if (currentGroupId != 0L && groups.none { it.id == currentGroupId }) {
            currentGroupId = 0L
        }
    }
    val path = remember(refs, currentGroupId) {
        DocumentGroups.path(refs, currentGroupId).mapNotNull { groupsById[it.id] }
    }
    val childGroups = remember(refs, currentGroupId, groupsById) {
        DocumentGroups.children(refs, currentGroupId).mapNotNull { groupsById[it.id] }
    }
    // Hand order is the shelf's own order (pinned first, then position); the other
    // sorts only change how the same notes are listed, never the stored positions.
    val noteComparator: Comparator<NoteEntity> = when (sort) {
        NoteSort.HAND -> compareByDescending<NoteEntity> { it.pinned }
            .thenBy { it.position }
            .thenByDescending { it.updatedAt }
        NoteSort.RECENT -> compareByDescending<NoteEntity> { it.updatedAt }
        NoteSort.TITLE -> compareBy<NoteEntity> {
            it.title.ifBlank { "\uFFFF" }.lowercase()
        }.thenByDescending { it.updatedAt }
    }
    val shelfNotes = remember(notes, currentGroupId, sort) {
        notes.filter { it.groupId == currentGroupId }.sortedWith(noteComparator)
    }
    val topTags = remember(notes) {
        val counts = linkedMapOf<String, Int>()
        val display = linkedMapOf<String, String>()
        notes.forEach { note ->
            com.blife_os.bisto.core.Tags.parse(note.tags).forEach { tag ->
                val key = tag.lowercase()
                counts[key] = (counts[key] ?: 0) + 1
                if (key !in display) display[key] = tag
            }
        }
        counts.entries
            .map { (key, count) -> display.getValue(key) to count }
            .sortedWith(
                compareByDescending<Pair<String, Int>> { it.second }
                    .thenBy { it.first.lowercase() }
            )
            .take(8)
    }
    // A query, pinned-only or a tag turns the shelf into one flat list over the chosen
    // group scope; sorting alone keeps the shelf (and its groups) as it is.
    val filtering = query.isNotBlank() || pinnedOnly || filterTag.isNotBlank()
    val filterActiveCount = (if (pinnedOnly) 1 else 0) +
        (if (filterTag.isNotBlank()) 1 else 0) +
        (if (sort != NoteSort.HAND) 1 else 0) +
        (if (!scopeAll) 1 else 0)
    // Mentions search as live @Title text, never the raw token.
    var mentionLabels by remember {
        mutableStateOf<Map<String, String?>>(emptyMap())
    }
    LaunchedEffect(notes) {
        mentionLabels = viewModel.mentionLabelsFor(notes.map { it.bodyMarkdown })
    }
    val filteredNotes = remember(
        notes, query, pinnedOnly, filterTag, sort, scopeAll, currentGroupId,
        refs, mentionLabels
    ) {
        if (!filtering) emptyList()
        else {
            val scope = if (scopeAll) null else DocumentGroups.scopeIds(refs, currentGroupId)
            notes.filter { note ->
                (scope == null || note.groupId in scope) &&
                    (!pinnedOnly || note.pinned) &&
                    (filterTag.isBlank() ||
                        com.blife_os.bisto.core.Tags.has(note.tags, filterTag)) &&
                    (query.isBlank() ||
                        note.title.contains(query, ignoreCase = true) ||
                        com.blife_os.bisto.core.Mentions.plainText(
                            note.bodyMarkdown
                        ) { mentionLabels[it.toString()] }
                            .contains(query, ignoreCase = true))
            }.sortedWith(noteComparator)
        }
    }

    var selecting by remember { mutableStateOf(false) }
    val chosen = remember { mutableStateListOf<Long>() }

    // Back steps up one level inside the tab before the home handler sees
    // it: clear selection, close search, leave the group for its parent.
    // Registered after HomeScreen's handler, so the dispatcher runs this
    // first while enabled; disabled at the shelf, Back falls through to
    // the main-tab / exit-confirmation chain.
    val tabBack = com.blife_os.bisto.core.tabBackAction(
        selecting = selecting,
        searchOpen = searchOpen,
        inGroup = currentGroupId != 0L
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
                searchOpen = false
                query = ""
            }
            com.blife_os.bisto.core.TabBackAction.LEAVE_GROUP ->
                currentGroupId = path.getOrNull(path.size - 2)?.id ?: 0L
            com.blife_os.bisto.core.TabBackAction.NONE -> Unit
        }
    }
    var tagging by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var deleteHistoryCount by remember { mutableStateOf(0) }
    LaunchedEffect(confirmingDelete) {
        if (confirmingDelete) {
            deleteHistoryCount = viewModel.historyCountFor(chosen.toList())
        }
    }
    var styling by remember { mutableStateOf(false) }
    var creatingGroup by remember { mutableStateOf(false) }
    var createParentId by remember { mutableLongStateOf(0L) }
    var editingGroup by remember { mutableStateOf<DocumentGroupEntity?>(null) }
    var movingGroup by remember { mutableStateOf<DocumentGroupEntity?>(null) }
    var deletingGroup by remember { mutableStateOf<DocumentGroupEntity?>(null) }
    var movingNoteId by remember { mutableStateOf<Long?>(null) }
    var exportingGroup by remember { mutableStateOf<DocumentGroupEntity?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        message = null
    }
    LaunchedEffect(groupError) {
        val error = groupError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(error)
        viewModel.consumeGroupError()
    }
    val pageStyle by viewModel.pageStyle.collectAsStateWithLifecycle()
    val bar by viewModel.bar.collectAsStateWithLifecycle()
    val defaults by viewModel.pageDefaults.collectAsStateWithLifecycle()
    val topToolbarColor by viewModel.topToolbarColor.collectAsStateWithLifecycle()
    val toolbarColor by viewModel.toolbarColor.collectAsStateWithLifecycle()
    val externalColor by viewModel.notesExternalColor.collectAsStateWithLifecycle()
    val sectionLineSpacing by viewModel.lineSpacing.collectAsStateWithLifecycle()
    val sectionPageMargin by viewModel.pageMarginDp.collectAsStateWithLifecycle()
    val sectionMoving by viewModel.pageMovingMode.collectAsStateWithLifecycle()
    val sectionTransitionStyle by
        viewModel.transitionStyle.collectAsStateWithLifecycle()
    val sectionTransitionSpeed by
        viewModel.transitionSpeed.collectAsStateWithLifecycle()
    val sectionAnimations by viewModel.pageAnimations.collectAsStateWithLifecycle()
    val sectionToolbarCompact by
        viewModel.toolbarCompact.collectAsStateWithLifecycle()
    val sectionToolbarIconSize by
        viewModel.toolbarIconSize.collectAsStateWithLifecycle()
    val sectionConfirmDelete by
        viewModel.confirmDelete.collectAsStateWithLifecycle()
    val sectionPageTemplate by viewModel.pageTemplate.collectAsStateWithLifecycle()
    val sectionDefaultIcon by viewModel.defaultIcon.collectAsStateWithLifecycle()
    val sectionDefaultCover by viewModel.defaultCover.collectAsStateWithLifecycle()
    val sectionThemes by viewModel.notesThemes.collectAsStateWithLifecycle()
    val sectionThemeCategories by
        viewModel.themeCategories.collectAsStateWithLifecycle()
    val swipeEnabled by viewModel.swipeEnabled.collectAsStateWithLifecycle()
    val ground = MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL

    fun toggle(id: Long) {
        if (chosen.contains(id)) chosen.remove(id) else chosen.add(id)
        if (chosen.isEmpty()) selecting = false
    }

    fun moveGroupInShelf(group: DocumentGroupEntity, up: Boolean) {
        val siblings = childGroups.map { it.id }.toMutableList()
        val index = siblings.indexOf(group.id)
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target !in siblings.indices) return
        siblings.removeAt(index)
        siblings.add(target, group.id)
        viewModel.reorderGroups(currentGroupId, siblings)
    }

    fun moveNoteInShelf(note: NoteEntity, up: Boolean) {
        val siblings = shelfNotes.map { it.id }.toMutableList()
        val index = siblings.indexOf(note.id)
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target !in siblings.indices) return
        siblings.removeAt(index)
        siblings.add(target, note.id)
        viewModel.reorderDocuments(currentGroupId, siblings)
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (selecting) {
                com.blife_os.bisto.ui.components.SelectionBar(
                    count = chosen.size,
                    onTag = { tagging = true },
                    onDelete = { confirmingDelete = true },
                    onCancel = { selecting = false; chosen.clear() }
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
                bottom = padding.calculateBottomPadding() + 24.dp
            )
        ) {
            item {
                DocumentListHeader(
                    title = stringResource(R.string.notes_tab_title),
                    searchDescription = stringResource(R.string.notes_search),
                    searchOpen = searchOpen,
                    searchActive = query.isNotBlank(),
                    filterActiveCount = filterActiveCount,
                    plusDescription = stringResource(R.string.note_new),
                    onSearchToggle = {
                        // Collapsing search ends it: the query goes with the field, so
                        // the list is never filtered by a search nobody can see.
                        if (searchOpen) {
                            searchOpen = false
                            query = ""
                        } else {
                            searchOpen = true
                        }
                    },
                    onFilter = { filterOpen = true },
                    onPlus = { plusOpen = true },
                    onSettings = { sectionSettingsOpen = true }
                )
                Text(
                    text = stringResource(R.string.notes_tab_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GroupBreadcrumb(
                    path = path,
                    rootLabel = stringResource(R.string.notes_tab_title),
                    onRoot = { currentGroupId = 0L },
                    onGroup = { currentGroupId = it }
                )
                DocumentSearchField(
                    visible = searchOpen,
                    query = query,
                    onQueryChange = { query = it },
                    label = stringResource(R.string.notes_search),
                    onClose = {
                        searchOpen = false
                        query = ""
                    }
                )
                if (query.isNotBlank()) {
                    SearchScopeChips(scopeAll = scopeAll, onScope = { scopeAll = it })
                }
                if (!filtering && currentGroupId != 0L) {
                    val current = groupsById[currentGroupId]
                    if (current != null) {
                        Row {
                            TextButton(onClick = { exportingGroup = current }) {
                                Text(stringResource(R.string.group_export))
                            }
                            TextButton(onClick = { editingGroup = current }) {
                                Text(stringResource(R.string.group_edit))
                            }
                            TextButton(onClick = { deletingGroup = current }) {
                                Text(stringResource(R.string.group_delete))
                            }
                        }
                    }
                }
            }
            if (!loaded) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.common_loading))
                    }
                }
            } else if (filtering) {
                if (filteredNotes.isEmpty()) {
                    item {
                        EmptyState(
                            title = stringResource(R.string.search_no_results),
                            body = stringResource(R.string.search_no_results_body)
                        )
                    }
                }
                items(items = filteredNotes, key = { "note-" + it.id }) { note ->
                    NoteCard(
                        note = note,
                        selecting = selecting,
                        selected = chosen.contains(note.id),
                        onClick = {
                            if (selecting) toggle(note.id) else onOpenNote(note.id)
                        },
                        onLongClick = {
                            selecting = true
                            if (!chosen.contains(note.id)) chosen.add(note.id)
                        },
                        onMoveToGroup = { movingNoteId = note.id },
                        onMoveUp = { moveNoteInShelf(note, true) },
                        onMoveDown = { moveNoteInShelf(note, false) }
                    )
                }
            } else {
                items(items = childGroups, key = { "group-" + it.id }) { group ->
                    GroupCard(
                        group = group,
                        documentCount = notes.count { it.groupId == group.id },
                        subgroupCount = groups.count { it.parentId == group.id },
                        onClick = { currentGroupId = group.id },
                        onNewSubgroup = {
                            createParentId = group.id
                            creatingGroup = true
                        },
                        onRename = { editingGroup = group },
                        onMove = { movingGroup = group },
                        onMoveUp = { moveGroupInShelf(group, true) },
                        onMoveDown = { moveGroupInShelf(group, false) },
                        onExport = { exportingGroup = group },
                        onDelete = { deletingGroup = group }
                    )
                }
                if (childGroups.isEmpty() && shelfNotes.isEmpty()) {
                    item {
                        if (currentGroupId == 0L) {
                            EmptyState(
                                title = stringResource(R.string.notes_empty),
                                body = stringResource(R.string.notes_empty_body)
                            )
                        } else {
                            EmptyState(
                                title = stringResource(R.string.group_empty),
                                body = stringResource(R.string.group_empty_body)
                            )
                        }
                    }
                }
                items(items = shelfNotes, key = { "note-" + it.id }) { note ->
                    NoteCard(
                        note = note,
                        selecting = selecting,
                        selected = chosen.contains(note.id),
                        onClick = {
                            if (selecting) toggle(note.id) else onOpenNote(note.id)
                        },
                        onLongClick = {
                            selecting = true
                            if (!chosen.contains(note.id)) chosen.add(note.id)
                        },
                        onMoveToGroup = { movingNoteId = note.id },
                        onMoveUp = { moveNoteInShelf(note, true) },
                        onMoveDown = { moveNoteInShelf(note, false) }
                    )
                }
            }
        }
    }

    if (plusOpen) {
        // The plus offers a note or a group, both inside the group that is open.
        DocumentPlusSheet(
            title = stringResource(R.string.doc_create),
            options = listOf(
                DocumentPlusOption(
                    glyph = "📝",
                    label = stringResource(R.string.note_new),
                    description = stringResource(R.string.note_new_desc),
                    onClick = {
                        plusOpen = false
                        viewModel.create(currentGroupId, onCreated = onOpenNote)
                    }
                ),
                DocumentPlusOption(
                    glyph = "📁",
                    label = stringResource(
                        if (currentGroupId == 0L) R.string.group_new
                        else R.string.group_new_sub
                    ),
                    description = stringResource(R.string.group_new_desc),
                    onClick = {
                        plusOpen = false
                        createParentId = currentGroupId
                        creatingGroup = true
                    }
                )
            ),
            onDismiss = { plusOpen = false }
        )
    }
    if (filterOpen) {
        DocumentFilterSheet(
            activeCount = filterActiveCount,
            onClear = {
                pinnedOnly = false
                filterTag = ""
                sortName = NoteSort.HAND.name
                scopeAll = true
            },
            onTabStyle = {
                filterOpen = false
                styling = true
            },
            onDismiss = { filterOpen = false }
        ) {
            FilterChipGroup(label = stringResource(R.string.filter_group_scope)) {
                SearchScopeChips(scopeAll = scopeAll, onScope = { scopeAll = it })
            }
            FilterChipGroup(label = stringResource(R.string.pinned_label)) {
                FilterChip(
                    selected = !pinnedOnly,
                    onClick = { pinnedOnly = false },
                    label = { Text(stringResource(R.string.idea_filter_all)) }
                )
                FilterChip(
                    selected = pinnedOnly,
                    onClick = { pinnedOnly = true },
                    label = { Text(stringResource(R.string.filter_pinned_only)) }
                )
            }
            FilterChipGroup(label = stringResource(R.string.filter_tag)) {
                if (topTags.isEmpty()) {
                    FilterGroupEmpty(stringResource(R.string.filter_no_tags))
                } else {
                    topTags.forEach { (tag, _) ->
                        FilterChip(
                            selected = filterTag.equals(tag, ignoreCase = true),
                            onClick = {
                                filterTag =
                                    if (filterTag.equals(tag, ignoreCase = true)) "" else tag
                            },
                            label = { Text("#" + tag) }
                        )
                    }
                }
            }
            FilterChipGroup(label = stringResource(R.string.filter_sort)) {
                FilterChip(
                    selected = sort == NoteSort.HAND,
                    onClick = { sortName = NoteSort.HAND.name },
                    label = { Text(stringResource(R.string.sort_hand)) }
                )
                FilterChip(
                    selected = sort == NoteSort.RECENT,
                    onClick = { sortName = NoteSort.RECENT.name },
                    label = { Text(stringResource(R.string.sort_recent)) }
                )
                FilterChip(
                    selected = sort == NoteSort.TITLE,
                    onClick = { sortName = NoteSort.TITLE.name },
                    label = { Text(stringResource(R.string.sort_title)) }
                )
            }
        }
    }

    if (creatingGroup) {
        CreateGroupDialog(
            titleRes = if (createParentId == 0L) R.string.group_new else R.string.group_new_sub,
            onConfirm = { name, icon, colour ->
                viewModel.createGroup(createParentId, name, icon, colour)
                creatingGroup = false
            },
            onDismiss = { creatingGroup = false }
        )
    }
    editingGroup?.let { group ->
        CreateGroupDialog(
            titleRes = R.string.group_edit,
            initialName = group.name,
            initialIcon = group.icon.ifBlank { "📁" },
            initialColour = group.colour,
            confirmRes = R.string.common_save,
            onConfirm = { name, icon, colour ->
                viewModel.editGroup(group.id, name, icon, colour)
                editingGroup = null
            },
            onDismiss = { editingGroup = null }
        )
    }
    movingGroup?.let { group ->
        MoveToGroupDialog(
            groups = groups,
            movingGroupId = group.id,
            onPick = { parentId ->
                viewModel.moveGroup(group.id, parentId)
                movingGroup = null
            },
            onDismiss = { movingGroup = null }
        )
    }
    deletingGroup?.let { group ->
        DeleteGroupDialog(
            group = group,
            parentName = groupsById[group.parentId]?.name
                ?: stringResource(R.string.group_root),
            onConfirm = {
                viewModel.deleteGroup(group.id)
                if (currentGroupId == group.id) currentGroupId = group.parentId
                deletingGroup = null
            },
            onDismiss = { deletingGroup = null }
        )
    }
    movingNoteId?.let { noteId ->
        MoveToGroupDialog(
            groups = groups,
            movingGroupId = null,
            onPick = { groupId ->
                viewModel.moveDocumentToGroup(noteId, groupId)
                movingNoteId = null
            },
            onDismiss = { movingNoteId = null }
        )
    }
    exportingGroup?.let { group ->
        GroupExportFlow(
            groupName = group.name,
            loadDocuments = {
                val subtree = DocumentGroups.subtreeIds(refs, group.id)
                notes.filter { it.groupId in subtree }
                    .sortedWith(compareBy({ it.groupId }, { it.position }))
                    .map { note ->
                        val notePath = DocumentGroups.path(refs, note.groupId)
                            .dropWhile { it.id != group.id }
                            .drop(1)
                            .map { it.name }
                        val pages = viewModel.pagesTexts(note.id)
                        DocumentExport.GroupDocument(
                            folderPath = notePath,
                            title = note.title.ifBlank { "Untitled" },
                            pages = pages,
                            mentionLabels = viewModel.mentionLabelsFor(pages),
                            tableColors = viewModel
                                .tableColorsForDocument(note.id),
                            tableMerges = viewModel
                                .tableMergesForDocument(note.id)
                        )
                    }
            },
            onMessage = { message = it },
            onDone = { exportingGroup = null }
        )
    }

    if (tagging) {
        com.blife_os.bisto.ui.components.TagDialog(
            onTag = { tag -> viewModel.tagMany(chosen.toList(), tag); selecting = false; chosen.clear() },
            onDismiss = { tagging = false }
        )
    }
    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.selection_delete_title)) },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text(stringResource(R.string.selection_delete_body, chosen.size))
                    if (deleteHistoryCount > 0) {
                        Text(
                            stringResource(
                                R.string.history_delete_warning, deleteHistoryCount
                            )
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteMany(chosen.toList())
                    confirmingDelete = false
                    selecting = false
                    chosen.clear()
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

if (sectionSettingsOpen) {
        SectionSettingsHost(
            title = stringResource(R.string.notes_general_settings),
            scopeLabel = stringResource(R.string.settings_scope_notes_default),
            defaults = defaults,
            onDefaults = { block -> viewModel.updatePageDefaults(block) },
            topToolbarColor = topToolbarColor,
            onTopToolbarColor = { viewModel.setTopToolbarColor(it) },
            toolbarColor = toolbarColor,
            onToolbarColor = { viewModel.setToolbarColor(it) },
            externalColor = externalColor,
            onExternalColor = { viewModel.setNotesExternalColor(it) },
            extras = SectionSettingsExtras(
                lineSpacing = sectionLineSpacing,
                onLineSpacing = { viewModel.setLineSpacing(it) },
                pageMarginDp = sectionPageMargin,
                onPageMarginDp = { viewModel.setPageMarginDp(it) },
                pageMovingMode = sectionMoving,
                onPageMovingMode = { viewModel.setPageMovingMode(it) },
                transitionStyle = sectionTransitionStyle,
                onTransitionStyle = { viewModel.setTransitionStyle(it) },
                transitionSpeed = sectionTransitionSpeed,
                onTransitionSpeed = { viewModel.setTransitionSpeed(it) },
                animationsEnabled = sectionAnimations,
                onAnimationsEnabled = { viewModel.setPageAnimations(it) },
                toolbarCompact = sectionToolbarCompact,
                onToolbarCompact = { viewModel.setToolbarCompact(it) },
                toolbarIconSize = sectionToolbarIconSize,
                onToolbarIconSize = { viewModel.setToolbarIconSize(it) },
                confirmDelete = sectionConfirmDelete,
                onConfirmDelete = { viewModel.setConfirmDelete(it) },
                pageTemplate = sectionPageTemplate,
                onPageTemplate = { viewModel.setPageTemplate(it) },
                defaultIcon = sectionDefaultIcon,
                onDefaultIcon = { viewModel.setDefaultIcon(it) },
                defaultCover = sectionDefaultCover,
                onDefaultCover = { viewModel.setDefaultCover(it) },
                themes = sectionThemes,
                themeCategories = sectionThemeCategories,
                onThemes = { viewModel.setNotesThemes(it) },
                onThemeCategories = { viewModel.setThemeCategories(it) },
                storageCounts = { viewModel.notesStorageCounts() }
            ),
            settingsSnapshot = { viewModel.notesSettingsSnapshot() },
            onRestoreSettings = { viewModel.restoreNotesSettings(it) },
            onMessage = { message = it },
            onClose = { sectionSettingsOpen = false }
        )
    }

    if (styling) {
        ModalBottomSheet(
            onDismissRequest = { styling = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            com.blife_os.bisto.ui.settings.TabStyleSheetContent(
                style = pageStyle,
                ground = ground,
                bar = bar,
                onUpdateStyle = { block -> viewModel.updatePage(block) },
                onToggleAction = { action ->
                    viewModel.setBar(com.blife_os.bisto.core.EditorToolbarModel.toggle(bar, action))
                },
                defaults = defaults,
                onDefaults = { block -> viewModel.updatePageDefaults(block) },
                swipeEnabled = swipeEnabled,
                onSwipeEnabled = { viewModel.setSwipeEnabled(it) }
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun NoteCard(
    note: NoteEntity,
    selecting: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onMoveToGroup: () -> Unit = {},
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surface
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (note.coverUri != null) {
            CoverThumbnail(note.coverUri, Modifier.size(56.dp))
            Spacer(Modifier.size(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selecting) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                }
                Text(
                    text = (if (note.icon.isNotBlank()) note.icon + " " else "") +
                        note.title.ifBlank { stringResource(R.string.ideas_untitled) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (note.pinned) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (note.tags.isNotBlank()) {
                Spacer(Modifier.size(4.dp))
                Text(
                    text = com.blife_os.bisto.core.Tags.parse(note.tags).joinToString("  ") { "#$it" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val preview = NoteInkMarkup.visible(note.bodyMarkdown).lines()
                .firstOrNull { it.isNotBlank() }
            if (preview != null) {
                Spacer(Modifier.size(4.dp))
                Text(
                    text = ListFormat.stripMarker(preview),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.size(6.dp))
            Text(
                text = remember(note.updatedAt) {
                    Instant.ofEpochMilli(note.updatedAt).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.getDefault()))
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!selecting) {
            DocumentActionsMenu(
                onMoveToGroup = onMoveToGroup,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown
            )
        }
    }
}

/** How the notes list is ordered; hand order is the stored shelf order. */
private enum class NoteSort { HAND, RECENT, TITLE }
