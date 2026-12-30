package com.blife_os.bisto.ui.ideas

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.DocumentGroups
import com.blife_os.bisto.core.IdeaWorkflows
import com.blife_os.bisto.core.model.IdeaKind
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.data.repository.toLike
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.NoteInkMarkup
import com.blife_os.bisto.data.entity.DocumentGroupEntity
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.notes.CoverThumbnail
import com.blife_os.bisto.ui.notes.DocumentFilterSheet
import com.blife_os.bisto.ui.notes.DocumentListHeader
import com.blife_os.bisto.ui.notes.DocumentPlusOption
import com.blife_os.bisto.ui.notes.DocumentPlusSheet
import com.blife_os.bisto.ui.notes.DocumentSearchField
import com.blife_os.bisto.ui.notes.FilterChipGroup
import com.blife_os.bisto.ui.notes.FilterGroupEmpty
import com.blife_os.bisto.ui.notes.CreateGroupDialog
import com.blife_os.bisto.ui.notes.DeleteGroupDialog
import com.blife_os.bisto.ui.notes.DocumentActionsMenu
import com.blife_os.bisto.ui.notes.DocumentExport
import com.blife_os.bisto.ui.notes.GroupBreadcrumb
import com.blife_os.bisto.ui.notes.GroupCard
import com.blife_os.bisto.ui.notes.GroupExportFlow
import com.blife_os.bisto.ui.notes.MoveToGroupDialog
import com.blife_os.bisto.ui.notes.SearchScopeChips
import com.blife_os.bisto.ui.notes.refs
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The Ideas tab: the same groups shelf as Notes (shared components, its own tree), ideas in
 * hand order, search scoped to the open group or ranging over everything.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun IdeasTabScreen(
    onOpenIdea: (Long) -> Unit,
    onOpenRelated: ((com.blife_os.bisto.core.EntityRef) -> Unit)? = null,
    viewModel: IdeasTabViewModel = viewModel()
) {
    val notes by viewModel.ideas.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val loaded by viewModel.loaded.collectAsStateWithLifecycle()
    val groupError by viewModel.groupError.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    var plusOpen by remember { mutableStateOf(false) }
    var sectionSettingsOpen by remember { mutableStateOf(false) }
    var ideaKindOpen by remember { mutableStateOf(false) }
    var captureOpen by remember { mutableStateOf(false) }
    var captureText by remember { mutableStateOf("") }
    var filterStatuses by remember { mutableStateOf<Set<IdeaStatus>>(emptySet()) }
    var filterPriorities by remember { mutableStateOf<Set<Priority>>(emptySet()) }
    var filterKinds by remember { mutableStateOf<Set<IdeaKind>>(emptySet()) }
    var filterTag by remember { mutableStateOf("") }
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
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
    // Done is the archive (spec §4): completed ideas leave the active
    // shelf, search and board, and live behind the Done entry instead.
    val activeNotes = remember(notes) {
        notes.filter { it.status != IdeaStatus.DONE }
    }
    val archivedCount = notes.size - activeNotes.size
    var archiveOpen by remember { mutableStateOf(false) }
    val shelfNotes = remember(activeNotes, currentGroupId) {
        activeNotes.filter { it.groupId == currentGroupId }.sortedWith(
            compareBy<IdeaEntity> { it.position }.thenByDescending { it.updatedAt }
        )
    }
    val ideaFilter = IdeaWorkflows.Filter(
        query = query,
        statuses = filterStatuses,
        priorities = filterPriorities,
        kinds = filterKinds,
        tag = filterTag
    )
    val searching = ideaFilter.isActive
    // Mentions search as live @Title text, never the raw token.
    var mentionLabels by remember {
        mutableStateOf<Map<String, String?>>(emptyMap())
    }
    LaunchedEffect(notes) {
        mentionLabels = viewModel.mentionLabelsFor(notes.map { it.notes })
    }
    val searchResults = remember(
        activeNotes, ideaFilter, scopeAll, currentGroupId, refs, mentionLabels
    ) {
        if (!searching) emptyList()
        else {
            val scope = if (scopeAll) null else DocumentGroups.scopeIds(refs, currentGroupId)
            val scoped = ideaFilter.copy(groupScope = scope)
            activeNotes.filter {
                IdeaWorkflows.matches(it.toLike(), scoped) { ref ->
                    mentionLabels[ref.toString()]
                }
            }
                .sortedWith(
                    compareBy<IdeaEntity> { it.position }.thenByDescending { it.updatedAt }
                )
        }
    }
    val boardIdeas = remember(
        activeNotes, ideaFilter, scopeAll, currentGroupId, refs, mentionLabels
    ) {
        val scope = if (scopeAll) null else DocumentGroups.scopeIds(refs, currentGroupId)
        val scoped = ideaFilter.copy(groupScope = scope)
        activeNotes.filter {
            IdeaWorkflows.matches(it.toLike(), scoped) { ref ->
                mentionLabels[ref.toString()]
            }
        }
    }
    val topTags = remember(activeNotes) {
        IdeaWorkflows.tagCounts(activeNotes.map { it.toLike() }).take(8)
    }
    // What the filter icon badges: every chosen filter, but not the query (that is
    // search, with its own icon) and not the view (that is layout, not a filter).
    val filterActiveCount = filterStatuses.size + filterPriorities.size +
        filterKinds.size + (if (filterTag.isNotBlank()) 1 else 0) +
        (if (!scopeAll) 1 else 0)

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
    val capturedMessage = stringResource(R.string.idea_capture_saved)
    val movedMessage = stringResource(R.string.ideas_done_moved)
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
    val sectionTodoDefaults by viewModel.todoDefaults.collectAsStateWithLifecycle()
    val swipeEnabled by viewModel.swipeEnabled.collectAsStateWithLifecycle()
    val ground = MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL

    fun toggle(id: Long) {
        if (chosen.contains(id)) chosen.remove(id) else chosen.add(id)
        if (chosen.isEmpty()) selecting = false
    }

    fun openIdea(note: IdeaEntity) {
        // Opening never edits: each kind opens in its own face inside the
        // idea (one-line entry, to-do list, full page), kind untouched.
        onOpenIdea(note.id)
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

    fun moveNoteInShelf(note: IdeaEntity, up: Boolean) {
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
                    // No bulk tags here: idea details are edited only
                    // inside the idea (item 12). Selection keeps
                    // organisation: move, reorder, delete.
                    onTag = null,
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
                    title = stringResource(R.string.ideas_title),
                    searchDescription = stringResource(R.string.ideas_search),
                    searchOpen = searchOpen,
                    searchActive = query.isNotBlank(),
                    filterActiveCount = filterActiveCount,
                    plusDescription = stringResource(R.string.idea_new),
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
                    text = stringResource(R.string.ideas_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GroupBreadcrumb(
                    path = path,
                    rootLabel = stringResource(R.string.ideas_title),
                    onRoot = { currentGroupId = 0L },
                    onGroup = { currentGroupId = it }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { archiveOpen = true }) {
                        Text(
                            stringResource(R.string.ideas_done_open) +
                                " · " + archivedCount
                        )
                    }
                }
                DocumentSearchField(
                    visible = searchOpen,
                    query = query,
                    onQueryChange = { query = it },
                    label = stringResource(R.string.ideas_search),
                    onClose = {
                        searchOpen = false
                        query = ""
                    }
                )
                if (query.isNotBlank()) {
                    SearchScopeChips(scopeAll = scopeAll, onScope = { scopeAll = it })
                }
                if (!searching && currentGroupId != 0L) {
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
            } else if (viewMode == Preferences.IdeasView.BOARD) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IdeaWorkflows.board(boardIdeas.map { it.toLike() }).forEach { (status, column) ->
                            Column(modifier = Modifier.width(230.dp)) {
                                Text(
                                    text = ideaStatusLabel(status) + " · " + column.size,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                                val byId = notes.associateBy { it.id }
                                column.forEach { like ->
                                    val note = byId[like.id]
                                    if (note != null) {
                                        IdeaCard(
                                            note = note,
                                            selecting = selecting,
                                            selected = chosen.contains(note.id),
                                            onClick = {
                                                if (selecting) toggle(note.id) else openIdea(note)
                                            },
                                            onLongClick = {
                                                selecting = true
                                                if (!chosen.contains(note.id)) chosen.add(note.id)
                                            },
                                            onMoveToGroup = { movingNoteId = note.id },
                                            onMoveUp = { moveNoteInShelf(note, true) },
                                            onMoveDown = { moveNoteInShelf(note, false) },
                                            onMoveToDone = {
                                                viewModel.moveToDone(note.id)
                                                message = movedMessage
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (searching) {
                if (searchResults.isEmpty()) {
                    item {
                        EmptyState(
                            title = stringResource(R.string.search_no_results),
                            body = stringResource(R.string.search_no_results_body)
                        )
                    }
                }
                items(items = searchResults, key = { "note-" + it.id }) { note ->
                    IdeaCard(
                        note = note,
                        selecting = selecting,
                        selected = chosen.contains(note.id),
                        onClick = {
                            if (selecting) toggle(note.id) else openIdea(note)
                        },
                        onLongClick = {
                            selecting = true
                            if (!chosen.contains(note.id)) chosen.add(note.id)
                        },
                        onMoveToGroup = { movingNoteId = note.id },
                        onMoveUp = { moveNoteInShelf(note, true) },
                        onMoveDown = { moveNoteInShelf(note, false) },
                                            onMoveToDone = {
                                                viewModel.moveToDone(note.id)
                                                message = movedMessage
                                            }
                    )
                }
            } else {
                items(items = childGroups, key = { "group-" + it.id }) { group ->
                    GroupCard(
                        group = group,
                        documentCount = activeNotes.count { it.groupId == group.id },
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
                                title = stringResource(R.string.ideas_empty),
                                body = stringResource(R.string.ideas_empty_body)
                            )
                        } else {
                            EmptyState(
                                title = stringResource(R.string.group_empty),
                                body = stringResource(R.string.group_empty_body)
                            )
                        }
                    }
                }
                if (viewMode == Preferences.IdeasView.GRID) {
                    items(
                        items = shelfNotes.chunked(2),
                        key = { row -> "grid-" + row.joinToString("-") { it.id.toString() } }
                    ) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { note ->
                                Column(modifier = Modifier.weight(1f)) {
                                    IdeaCard(
                                        note = note,
                                        selecting = selecting,
                                        selected = chosen.contains(note.id),
                                        onClick = {
                                            if (selecting) toggle(note.id) else openIdea(note)
                                        },
                                        onLongClick = {
                                            selecting = true
                                            if (!chosen.contains(note.id)) chosen.add(note.id)
                                        },
                                        onMoveToGroup = { movingNoteId = note.id },
                                        onMoveUp = { moveNoteInShelf(note, true) },
                                        onMoveDown = { moveNoteInShelf(note, false) },
                                            onMoveToDone = {
                                                viewModel.moveToDone(note.id)
                                                message = movedMessage
                                            }
                                    )
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    items(items = shelfNotes, key = { "note-" + it.id }) { note ->
                        IdeaCard(
                            note = note,
                            selecting = selecting,
                            selected = chosen.contains(note.id),
                            onClick = {
                                if (selecting) toggle(note.id) else openIdea(note)
                            },
                            onLongClick = {
                                selecting = true
                                if (!chosen.contains(note.id)) chosen.add(note.id)
                            },
                            onMoveToGroup = { movingNoteId = note.id },
                            onMoveUp = { moveNoteInShelf(note, true) },
                            onMoveDown = { moveNoteInShelf(note, false) },
                                            onMoveToDone = {
                                                viewModel.moveToDone(note.id)
                                                message = movedMessage
                                            }
                        )
                    }
                }
            }
        }
    }

    if (plusOpen) {
        // The plus offers an idea or a group, both inside the group that is open.
        DocumentPlusSheet(
            title = stringResource(R.string.doc_create),
            options = listOf(
                DocumentPlusOption(
                    glyph = "💡",
                    label = stringResource(R.string.idea_new),
                    description = stringResource(R.string.idea_new_desc),
                    onClick = {
                        plusOpen = false
                        ideaKindOpen = true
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
    if (ideaKindOpen) {
        // What kind of idea: a full page, one captured line, or a to-do list.
        DocumentPlusSheet(
            title = stringResource(R.string.idea_new),
            options = listOf(
                DocumentPlusOption(
                    glyph = "📄",
                    label = stringResource(R.string.idea_full_new),
                    description = stringResource(R.string.idea_full_desc),
                    onClick = {
                        ideaKindOpen = false
                        viewModel.create(currentGroupId, onCreated = onOpenIdea)
                    }
                ),
                DocumentPlusOption(
                    glyph = "✏️",
                    label = stringResource(R.string.idea_kind_one_line),
                    description = stringResource(R.string.idea_one_line_desc),
                    onClick = {
                        ideaKindOpen = false
                        captureOpen = true
                    }
                ),
                DocumentPlusOption(
                    glyph = "☑",
                    label = stringResource(R.string.idea_todo_new),
                    description = stringResource(R.string.idea_todo_desc),
                    onClick = {
                        ideaKindOpen = false
                        viewModel.createTodo(currentGroupId, onCreated = onOpenIdea)
                    }
                )
            ),
            onDismiss = { ideaKindOpen = false }
        )
    }
    if (captureOpen) {
        // Compact capture (item 14): a small field, type immediately, Add
        // saves the entry and clears for the next one — quick multiple
        // entries without reopening. Saved entries show as short text.
        // It saves straight to the shelf in the open group, no editor opens.
        val captureFocus = remember { FocusRequester() }
        val captured = remember { mutableStateListOf<String>() }
        LaunchedEffect(Unit) { runCatching { captureFocus.requestFocus() } }
        fun addCapture() {
            val text = captureText.trim()
            if (text.isEmpty()) return
            captureText = ""
            viewModel.captureOneLine(text, currentGroupId) { id ->
                if (id != 0L) captured.add(text)
            }
            runCatching { captureFocus.requestFocus() }
        }
        AlertDialog(
            onDismissRequest = { captureOpen = false },
            title = { Text(stringResource(R.string.idea_kind_one_line)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = captureText,
                        onValueChange = { captureText = it },
                        label = { Text(stringResource(R.string.idea_capture_hint)) },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Done
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onDone = { addCapture() }
                        ),
                        modifier = Modifier.fillMaxWidth().focusRequester(captureFocus)
                    )
                    captured.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = entry,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { addCapture() },
                    enabled = captureText.isNotBlank()
                ) { Text(stringResource(R.string.idea_capture_add)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    captureOpen = false
                    if (captured.isNotEmpty()) message = capturedMessage
                }) {
                    Text(
                        stringResource(
                            if (captured.isEmpty()) R.string.common_cancel
                            else R.string.common_done
                        )
                    )
                }
            }
        )
    }
    if (filterOpen) {
        DocumentFilterSheet(
            activeCount = filterActiveCount,
            onClear = {
                filterStatuses = emptySet()
                filterPriorities = emptySet()
                filterKinds = emptySet()
                filterTag = ""
                scopeAll = true
            },
            onTabStyle = {
                filterOpen = false
                styling = true
            },
            onDismiss = { filterOpen = false }
        ) {
            FilterChipGroup(label = stringResource(R.string.filter_view)) {
                Preferences.IdeasView.entries.forEach { mode ->
                    FilterChip(
                        selected = viewMode == mode,
                        onClick = { viewModel.setViewMode(mode) },
                        label = {
                            Text(
                                stringResource(
                                    when (mode) {
                                        Preferences.IdeasView.LIST -> R.string.idea_view_list
                                        Preferences.IdeasView.GRID -> R.string.idea_view_grid
                                        Preferences.IdeasView.BOARD -> R.string.idea_view_board
                                    }
                                )
                            )
                        }
                    )
                }
            }
            FilterChipGroup(label = stringResource(R.string.filter_group_scope)) {
                SearchScopeChips(scopeAll = scopeAll, onScope = { scopeAll = it })
            }
            FilterChipGroup(label = stringResource(R.string.idea_status_label)) {
                IdeaStatus.entries
                    .filter { it != IdeaStatus.DONE }
                    .forEach { status ->
                    FilterChip(
                        selected = status in filterStatuses,
                        onClick = {
                            filterStatuses = if (status in filterStatuses) {
                                filterStatuses - status
                            } else {
                                filterStatuses + status
                            }
                        },
                        label = { Text(ideaStatusLabel(status)) }
                    )
                }
            }
            FilterChipGroup(label = stringResource(R.string.idea_priority_label)) {
                Priority.entries.forEach { priority ->
                    FilterChip(
                        selected = priority in filterPriorities,
                        onClick = {
                            filterPriorities = if (priority in filterPriorities) {
                                filterPriorities - priority
                            } else {
                                filterPriorities + priority
                            }
                        },
                        label = { Text(ideaPriorityLabel(priority)) }
                    )
                }
            }
            FilterChipGroup(label = stringResource(R.string.filter_kind)) {
                IdeaKind.entries.forEach { kind ->
                    FilterChip(
                        selected = kind in filterKinds,
                        onClick = {
                            filterKinds = if (kind in filterKinds) {
                                filterKinds - kind
                            } else {
                                filterKinds + kind
                            }
                        },
                        label = {
                            Text(
                                stringResource(
                                    when (kind) {
                                        IdeaKind.ONE_LINE -> R.string.idea_kind_one_line
                                        IdeaKind.TODO -> R.string.idea_kind_todo
                                        IdeaKind.FULL -> R.string.idea_kind_full
                                    }
                                )
                            )
                        }
                    )
                }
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
        com.blife_os.bisto.ui.notes.SectionSettingsHost(
            title = stringResource(R.string.ideas_general_settings),
            scopeLabel = stringResource(R.string.settings_scope_ideas_default),
            defaults = defaults,
            onDefaults = { block -> viewModel.updatePageDefaults(block) },
            topToolbarColor = topToolbarColor,
            onTopToolbarColor = { viewModel.setTopToolbarColor(it) },
            toolbarColor = toolbarColor,
            onToolbarColor = { viewModel.setToolbarColor(it) },
            externalColor = externalColor,
            onExternalColor = { viewModel.setNotesExternalColor(it) },
            extras = com.blife_os.bisto.ui.notes.SectionSettingsExtras(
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
            todoContent = {
                // Default To-do settings for Ideas live here; a list's own
                // To-do settings stay in the To-do interface.
                TodoSettingsContent(
                    defaults = sectionTodoDefaults,
                    onDefaults = { viewModel.setTodoDefaults(it) }
                )
            },
            doneContent = {
                IdeasDoneSettingsContent(
                    archivedCount = archivedCount,
                    onOpenArchive = {
                        sectionSettingsOpen = false
                        archiveOpen = true
                    }
                )
            },
            onClose = { sectionSettingsOpen = false }
        )
    }

    if (archiveOpen) {
        DoneArchiveDialog(
            ideas = notes,
            mentionLabels = mentionLabels,
            onOpen = { id ->
                archiveOpen = false
                onOpenIdea(id)
            },
            onRestore = { id -> viewModel.restoreFromDone(id) },
            onDelete = { id -> viewModel.deleteIdea(id) },
            onClose = { archiveOpen = false }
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
                onSwipeEnabled = { viewModel.setSwipeEnabled(it) },
                onOpenDoneArchive = {
                    styling = false
                    archiveOpen = true
                }
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun IdeaCard(
    note: IdeaEntity,
    selecting: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onMoveToGroup: () -> Unit = {},
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    onMoveToDone: () -> Unit = {}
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
            val preview = NoteInkMarkup.visible(note.notes).lines()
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
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Status is shown, not edited, on the card: changing it
                // happens inside the idea (item 12).
                Text(
                    text = ideaStatusLabel(note.status),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (note.status == IdeaStatus.DONE) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (note.status == IdeaStatus.DONE) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
                if (note.priority != Priority.NORMAL) {
                    Text(
                        text = ideaPriorityLabel(note.priority),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
                if (note.kind != IdeaKind.FULL ||
                    com.blife_os.bisto.core.IdeaInterfaces.isLegacyTodo(note.notes)
                ) {
                    Text(
                        text = stringResource(
                            if (note.kind == IdeaKind.ONE_LINE) {
                                R.string.idea_kind_one_line
                            } else {
                                R.string.idea_kind_todo
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
                note.reminderAt?.let { at ->
                    Text(
                        text = "⏰ " + formatIdeaMoment(at),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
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
                onMoveDown = onMoveDown,
                onMoveToDone = onMoveToDone
            )
        }
    }
}
