package com.blife_os.bisto.ui.notes

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ActiveFormats
import com.blife_os.bisto.core.BlockAlign
import com.blife_os.bisto.core.BlockAlignCodec
import com.blife_os.bisto.core.BlockTapBounds
import com.blife_os.bisto.core.Contrast
import com.blife_os.bisto.core.EditorAction
import com.blife_os.bisto.core.EditorToolbarModel
import com.blife_os.bisto.core.FormatState
import com.blife_os.bisto.core.Delimiters
import com.blife_os.bisto.core.EditorCommandContext
import com.blife_os.bisto.core.EditorCommandDef
import com.blife_os.bisto.core.EditorCommands
import com.blife_os.bisto.core.EditorTriggerKind
import com.blife_os.bisto.core.EditorTriggers
import com.blife_os.bisto.core.EntityKind
import com.blife_os.bisto.core.EntityRef
import com.blife_os.bisto.core.MentionCandidate
import com.blife_os.bisto.core.MentionPreview
import com.blife_os.bisto.core.Mentions
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.ListStyle
import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.NoteInkMarkup
import com.blife_os.bisto.core.ImageAlign
import com.blife_os.bisto.core.MarkdownFile
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PageNav
import com.blife_os.bisto.core.PageOrder
import com.blife_os.bisto.core.PageTransition
import com.blife_os.bisto.core.PageTransitionDirection
import com.blife_os.bisto.core.PageOverrides
import com.blife_os.bisto.core.PageMovingMode
import com.blife_os.bisto.core.PageSeparator
import com.blife_os.bisto.core.TransitionStyle
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.RichText
import com.blife_os.bisto.core.TapInsertion
import com.blife_os.bisto.core.TapInsertionResolver
import com.blife_os.bisto.core.TextEdit
import com.blife_os.bisto.core.TextInk
import com.blife_os.bisto.data.entity.NoteBlockEntity
import com.blife_os.bisto.ui.components.NoteTopBar
import com.blife_os.bisto.ui.components.RelatedItemsSection
import com.blife_os.bisto.ui.components.TagRow
import com.blife_os.bisto.ui.components.UriImage
import com.blife_os.bisto.ui.components.blifeColorOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * The one document editor, shared by Notes and Ideas.
 *
 * Blocks are the only editable truth: there is no shadow whole-page field. The toolbar, ink
 * palette and table sheet operate on the focused block's real selection (reported up from
 * [BlockPage]) or, for whole-page transforms, rewrite the page through the repository's
 * identity-preserving path. Every edit therefore persists in the blocks the writer sees.
 *
 * Autosave flushes on back, page switch and dispose; the save state is visible, and a
 * failure keeps the words in the queue with a retry instead of dropping them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentEditorScreen(
    documentId: Long,
    viewModel: DocumentTabViewModel,
    loaded: Boolean,
    title: String,
    placeholderRes: Int,
    tags: String,
    documentInk: String,
    documentFontSp: Float,
    pinned: Boolean?,
    showMarkdown: Boolean,
    deleteBodyRes: Int,
    onTitleChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onInkFontChange: (String, Float) -> Unit,
    onPinToggle: (() -> Unit)?,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    /** Document-level cover/icon, shown in listings. */
    coverUri: String? = null,
    icon: String = "",
    documentGroupId: Long = 0L,
    onCoverIconChange: ((String?, String) -> Unit)? = null,
    /** Per-kind top-bar actions (idea details); the engine itself stays shared. */
    extraTopActions: @Composable () -> Unit = {},
    /** This document's stable identity for Related Items (Phase 7), when loaded. */
    relatedRef: EntityRef? = null,
    onOpenRelated: ((EntityRef) -> Unit)? = null,
    /** Ideas-only settings category content (Done archive); null in Notes. */
) {
    val pageStyle by viewModel.pageStyle.collectAsStateWithLifecycle()
    val bar by viewModel.bar.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val documentScopeChanged by viewModel.hasDocumentScopeUndo
        .collectAsStateWithLifecycle()
    val blocks by viewModel.blocks.collectAsStateWithLifecycle()
    val pageIndex by viewModel.pageIndex.collectAsStateWithLifecycle()
    val defaults by viewModel.pageDefaults.collectAsStateWithLifecycle()
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()
    val heldBack by viewModel.heldBack.collectAsStateWithLifecycle()
    val swipeEnabled by viewModel.swipeEnabled.collectAsStateWithLifecycle()
    val pageMarginDp by viewModel.pageMarginDp.collectAsStateWithLifecycle()
    val lineSpacing by viewModel.lineSpacing.collectAsStateWithLifecycle()
    val toolbarCompact by viewModel.toolbarCompact.collectAsStateWithLifecycle()
    val pageAnimations by viewModel.pageAnimations.collectAsStateWithLifecycle()
    val historySettings by viewModel.historySettings.collectAsStateWithLifecycle()
    val pageMovingMode by viewModel.pageMovingMode.collectAsStateWithLifecycle()
    val transitionStyle by viewModel.transitionStyle.collectAsStateWithLifecycle()
    val transitionSpeed by viewModel.transitionSpeed.collectAsStateWithLifecycle()
    val externalColor by viewModel.notesExternalColor.collectAsStateWithLifecycle()
    val externalImage by viewModel.notesExternalImage.collectAsStateWithLifecycle()
    val topToolbarColor by viewModel.topToolbarColor.collectAsStateWithLifecycle()
    val toolbarColor by viewModel.toolbarColor.collectAsStateWithLifecycle()
    val toolbarIconSize by viewModel.toolbarIconSize.collectAsStateWithLifecycle()
    val confirmDelete by viewModel.confirmDelete.collectAsStateWithLifecycle()
    val pageTemplate by viewModel.pageTemplate.collectAsStateWithLifecycle()
    val notesThemes by viewModel.notesThemes.collectAsStateWithLifecycle()
    val themeCategories by viewModel.themeCategories.collectAsStateWithLifecycle()
    val savedLooks by viewModel.savedLooks.collectAsStateWithLifecycle()
    val currentLook by viewModel.currentLook.collectAsStateWithLifecycle()
    val todoDefaults by viewModel.todoDefaults.collectAsStateWithLifecycle()
    val editorAssist by viewModel.editorAssist.collectAsStateWithLifecycle()
    val interactions by viewModel.interactions.collectAsStateWithLifecycle()
    val readingSettings by viewModel.readingMood.collectAsStateWithLifecycle()
    val smartColors by viewModel.smartColors.collectAsStateWithLifecycle()
    val tableDefaultStyle by viewModel.tableDefaultStyle
        .collectAsStateWithLifecycle()

    val page = pages.getOrNull(pageIndex)
    val blocksPageId by viewModel.blocksPageId.collectAsStateWithLifecycle()
    // The page whose blocks are actually loaded. A switch moves pageIndex first and the
    // blocks follow from the database; the canvas keeps showing (then slides out) the
    // displayed page until the incoming page's blocks arrive, so no frame ever shows one
    // page's words under another page's identity, and nothing flashes blank.
    val displayedPage = pages.firstOrNull { it.id == blocksPageId }
    val displayedIndex = pages.indexOfFirst { it.id == blocksPageId }.coerceAtLeast(0)
    val blocksReady = page != null && blocksPageId == page.id
    val pageText = remember(blocks) { blocks.joinToString("") { it.content } }
    val history = page?.let { viewModel.historyFor(it.id, pageText) }
    val displayedHistory = displayedPage?.let { viewModel.historyFor(it.id, pageText) }

    var lastPageCreatedAt by remember { mutableStateOf(0L) }
    var confirmingDelete by remember { mutableStateOf(false) }
    // The gear's full-screen settings page, drawn over the still-composed editor so
    // closing it returns to the exact page/caret/scroll (see NotesSettingsScreen).
    var settingsOpen by remember { mutableStateOf(false) }
    // Reading Mood (Phase 5): session state only. The document, its
    // formatting and the editor's caret/selection/scroll are snapshotted
    // on entry and restored untouched on exit; temporary highlights live
    // here and nowhere else, and are cleared when reading ends.
    var readingMood by remember { mutableStateOf(false) }
    var tempHighlights by remember {
        mutableStateOf<List<com.blife_os.bisto.core.TempHighlight>>(emptyList())
    }
    // Session-only highlights on whole table cells, same rules:
    // cleared on entering and leaving Reading Mood, never saved.
    var tempCellHighlights by remember {
        mutableStateOf<List<com.blife_os.bisto.core.TempCellHighlight>>(
            emptyList()
        )
    }
    var readingSelection by remember {
        mutableStateOf<Pair<String, TextRange>?>(null)
    }
    var savedFocusBlockId by remember { mutableStateOf<String?>(null) }
    var savedSelection by remember { mutableStateOf(TextRange.Zero) }
    var savedScroll by remember { mutableIntStateOf(0) }
    var overview by remember { mutableStateOf(false) }
    var tableSheet by remember { mutableStateOf(false) }
    // Which expandable toolbar panel is open above the bottom bar: heading, alignment or
    // text colour. Editing only — page controls stay in the top bar.
    var toolbarPanel by remember { mutableStateOf<EditorAction?>(null) }
    var customInkPicking by remember { mutableStateOf(false) }
    // Colours already used in this document, for the picker's
    // eyedropper; refreshed when settings or the ink picker opens.
    var documentColors by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(settingsOpen, customInkPicking) {
        if (settingsOpen || customInkPicking) {
            documentColors = runCatching { viewModel.documentColors() }
                .getOrDefault(emptyList())
        }
    }
    var menu by remember { mutableStateOf(false) }
    var exportDialog by remember { mutableStateOf(false) }
    var relatedDialog by remember { mutableStateOf(false) }
    var historySheet by remember { mutableStateOf(false) }
    var deleteHistoryCount by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var importPreview by remember { mutableStateOf<ImportPreview?>(null) }
    var importChoices by remember { mutableStateOf<List<Pair<SafTree.Entry, android.net.Uri>>>(emptyList()) }
    var importTreeUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var relinkIndex by remember { mutableStateOf(-1) }
    var linkEditing by remember { mutableStateOf<LinkEdit?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        message = null
    }
    var focusBlockId by remember { mutableStateOf<String?>(null) }
    var focusNonce by remember { mutableStateOf(0) }
    var focusSelection by remember { mutableStateOf<TextRange?>(null) }
    var focusedIndex by remember { mutableStateOf(0) }
    var selection by remember { mutableStateOf(TextRange.Zero) }
    var savedPageIndex by rememberSaveable(documentId) { mutableStateOf(-1) }
    var pageRestored by rememberSaveable(documentId) { mutableStateOf(false) }
    // Restore the saved page once, when the pages first arrive. Running this on every
    // size change would bounce add/duplicate/delete navigation straight back to the
    // previously saved index, because the saved value lags the ViewModel by an effect.
    LaunchedEffect(pages.size) {
        if (!pageRestored && pages.isNotEmpty()) {
            pageRestored = true
            if (savedPageIndex in pages.indices && savedPageIndex != pageIndex) {
                viewModel.goToPage(savedPageIndex)
            }
        }
    }
    LaunchedEffect(pageIndex) { savedPageIndex = pageIndex }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toggleTitle = stringResource(R.string.toggle_default_title)

    // Slash commands / @-mentions (Phase 2): menu state only. The trigger
    // itself is derived below from the focused block's real text and caret,
    // so typing, deleting and caret moves open/filter/close the menu with
    // no shadow copy of the text to drift.
    var dismissedTrigger by remember { mutableStateOf<String?>(null) }
    var mentionKind by remember { mutableStateOf<EntityKind?>(null) }
    var mentionCandidates by remember { mutableStateOf<List<MentionCandidate>>(emptyList()) }
    var commandHelpOpen by remember { mutableStateOf(false) }
    var mentionPreviewRef by remember { mutableStateOf<EntityRef?>(null) }
    /** A theme mention's Open: the saved-themes popup, apply included. */
    var mentionThemesOpen by remember { mutableStateOf(false) }
    var mentionPreview by remember { mutableStateOf<MentionPreview?>(null) }
    var mentionLabels by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    val latestNotesThemes by androidx.compose.runtime
        .rememberUpdatedState(notesThemes)
    val mentionResolver = remember(context) {
        com.blife_os.bisto.data.relation.MentionRepository(
            com.blife_os.bisto.data.BlifeDatabase.get(context)
        ) { latestNotesThemes }
    }

    fun leave() {
        // Capture-on-close (Phase 8) also flushes pending autosave.
        viewModel.closeDocument()
        onBack()
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.closeDocument() }
    }

    // Restore this page's caret when arriving on it; remember it when leaving.
    LaunchedEffect(page?.id) {
        val open = page ?: return@LaunchedEffect
        val saved = viewModel.caretByPage[open.id]
        if (saved != null) {
            focusBlockId = saved.blockId
            focusSelection = saved.selection
            selection = saved.selection
        }
    }
    fun rememberCaret() {
        val open = page ?: return
        val id = focusBlockId ?: return
        viewModel.caretByPage[open.id] = CaretState(id, selection)
    }

    /**
     * An explicit "write here" request: focus [id] at [sel] and, via the fresh nonce, have
     * BlockPage show the keyboard and bring the block into view. Restoring a saved caret
     * sets the fields directly without the nonce, so opening a page never pops the keyboard.
     */
    fun requestBlockFocus(id: String, sel: TextRange) {
        focusBlockId = id
        selection = sel
        focusSelection = sel
        focusNonce++
    }

    fun pageValue(): TextFieldValue =
        TextFieldValue(pageText, TextRange(globalCaret(blocks, focusBlockId, selection)))

    /**
     * The page's block data by stable block id, recorded with every
     * history step so data-only style changes (table colours/widths/
     * merges, image size/alignment/crop, block alignment) undo and
     * redo in order with text changes.
     */
    fun currentBlockData(): Map<String, String> =
        blocks.associate { it.id to it.data }

    /** Whole-page transform (table, toggle, divider): identity-preserving rewrite. */
    fun applyWhole(edit: TextEdit) {
        if (!blocksReady) return
        val open = page ?: return
        history?.record(pageValue(), currentBlockData(), force = true)
        viewModel.rewriteBlocks(open.id, edit.text) { made ->
            restoreCaret(made, edit.selectionStart) { id, sel ->
                focusBlockId = id
                selection = sel
                focusSelection = sel
            }
        }
    }

    // ---------- export / import / image / attachment pickers ----------

    fun allPageTexts(): List<String> = pages.mapIndexed { index, p ->
        if (index == pageIndex) pageText else p.text
    }

    fun insertBlockHere(content: String) {
        if (!blocksReady) return
        val open = page ?: return
        val focused = blocks.getOrNull(focusedIndex)
        history?.record(
            TextFieldValue(pageText, TextRange(globalCaret(blocks, focusBlockId, selection))),
            currentBlockData(),
            force = true
        )
        if (focused != null && shownOf(focused).isBlank()) {
            viewModel.setBlockContent(open.id, focused.id, content)
            focusBlockId = focused.id
        } else {
            viewModel.insertBlock(open.id, focusedIndex + 1, content) { made ->
                focusBlockId = made
            }
        }
    }

    var markdownText by remember { mutableStateOf<String?>(null) }
    val markdownSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val text = markdownText
        if (uri != null && text != null) {
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            }.isSuccess
            message = context.getString(
                if (written) R.string.export_done else R.string.export_failed
            )
        }
        markdownText = null
    }

    // Folder export: note.md with images/ and attachments/ beside it.
    val exportTreePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val exportTitle = title
            val exportPages = allPageTexts()
            scope.launch {
                val labels = viewModel.mentionLabelsFor(exportPages)
                val colors = viewModel.tableColorsForOpenDocument()
                val merges = viewModel.tableMergesForOpenDocument()
                val outcome = withContext(Dispatchers.IO) {
                    val root = TreeFolder(context, uri, SafTree.rootDocumentUri(uri))
                    DocumentExport.exportDocument(
                        context, root, exportTitle, exportPages, labels,
                        colors, merges
                    )
                }
                message = buildString {
                    append(
                        context.getString(
                            if (outcome.failed) R.string.export_failed else R.string.export_done
                        )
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
                }
            }
        }
    }

    fun showImportPreview(
        document: MarkdownFile.Document,
        treeUri: android.net.Uri?,
        folderUri: android.net.Uri?
    ) {
        scope.launch {
            val resolved = mutableMapOf<String, android.net.Uri>()
            if (treeUri != null && folderUri != null) {
                withContext(Dispatchers.IO) {
                    document.imageTargets.forEach { target ->
                        if (!target.contains("://") && !target.startsWith("data:")) {
                            SafTree.resolveRelative(context, treeUri, folderUri, target)
                                ?.let { resolved[target] = it }
                        }
                    }
                }
            }
            val unresolved = document.imageTargets.filter {
                !it.contains("://") && !it.startsWith("data:") && it !in resolved
            }
            importPreview = ImportPreview(document, resolved, unresolved)
        }
    }

    val markdownPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) { SafTree.readText(context, uri) }
                if (text == null) {
                    message = context.getString(R.string.import_failed)
                } else {
                    showImportPreview(MarkdownFile.import(text), null, null)
                }
            }
        }
    }

    // Folder import: the Markdown file plus the images sitting beside it.
    val importTreePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val found = withContext(Dispatchers.IO) { SafTree.markdownFiles(context, uri) }
                when {
                    found.isEmpty() -> message = context.getString(R.string.import_no_md)
                    found.size == 1 -> {
                        val (entry, folderUri) = found.single()
                        val text = withContext(Dispatchers.IO) {
                            SafTree.readText(context, entry.documentUri)
                        }
                        if (text == null) {
                            message = context.getString(R.string.import_failed)
                        } else {
                            showImportPreview(MarkdownFile.import(text), uri, folderUri)
                        }
                    }
                    else -> {
                        importTreeUri = uri
                        importChoices = found
                    }
                }
            }
        }
    }

    var pdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    val pdfSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pdfBytes
        if (uri != null && bytes != null) {
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }.isSuccess
            message = context.getString(
                if (written) R.string.export_done else R.string.export_failed
            )
        }
        pdfBytes = null
    }

    // Where the picture belongs, captured when the picker opens: cancelling changes
    // nothing, and a page switch while the copy runs can never drop it on the wrong page.
    var pendingImage by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val captured = pendingImage
        pendingImage = null
        if (uri != null && captured != null) {
            scope.launch {
                // Copied into the app's own folder; display decodes it sampled, so a
                // full-size photo never loads at native resolution.
                val copied = withContext(Dispatchers.IO) { NoteImages.copyInto(context, uri) }
                if (copied != null) {
                    if (page?.id == captured.first && blocksReady) {
                        applyWhole(
                            com.blife_os.bisto.core.Images.insert(
                                pageText, captured.second, copied
                            )
                        )
                    } else {
                        val target = pages.firstOrNull { it.id == captured.first }
                        if (target != null) {
                            viewModel.historyFor(target.id, target.text).record(
                                TextFieldValue(target.text), force = true
                            )
                            viewModel.rewriteBlocks(
                                target.id,
                                com.blife_os.bisto.core.Images.insert(
                                    target.text, captured.second, copied
                                ).text
                            )
                        }
                    }
                }
            }
        }
    }

    // Choosing a missing picture again: same block, new file, alt text kept.
    val relinkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val open = page
        val block = blocks.getOrNull(relinkIndex)
        if (uri != null && open != null && block != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) { NoteImages.copyInto(context, uri) }
                if (copied != null) {
                    val lines = shownOf(block).split("\n").toMutableList()
                    val first = lines.indexOfFirst { it.isNotBlank() }
                    if (first >= 0) {
                        lines[first] = com.blife_os.bisto.core.ImageMarkdown
                            .withTarget(lines[first], copied)
                        history?.record(
                            TextFieldValue(
                                pageText,
                                TextRange(globalCaret(blocks, focusBlockId, selection))
                            ),
                            currentBlockData(),
                            force = true
                        )
                        viewModel.setBlockContent(
                            open.id, block.id, lines.joinToString("\n") + separatorOf(block)
                        )
                    }
                }
            }
        }
        relinkIndex = -1
    }

    val attachPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && page != null) {
            scope.launch {
                when (val copied = withContext(Dispatchers.IO) {
                    NoteAttachments.copyInto(context, uri)
                }) {
                    is NoteAttachments.CopyResult.Stored ->
                        insertBlockHere(
                            "[" + copied.displayName + "](" + copied.target + ")\n\n"
                        )
                    NoteAttachments.CopyResult.TooLarge -> message =
                        context.getString(
                            R.string.attach_too_large,
                            com.blife_os.bisto.core.BackupFormat.MAX_ASSET_BYTES /
                                (1024 * 1024)
                        )
                    NoteAttachments.CopyResult.Failed ->
                        message = context.getString(R.string.import_failed)
                }
            }
        }
    }

    val coverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null && onCoverIconChange != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) { NoteImages.copyInto(context, uri) }
                if (copied != null) onCoverIconChange(copied, icon)
            }
        }
    }

    // ---------- settings file actions (spec §2.6) ----------
    // Background images for the three scopes, copied into app storage like
    // every other picture so they survive restarts and ride in backup.
    var pendingBgImage by remember { mutableStateOf<String?>(null) }
    val bgImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val target = pendingBgImage
        pendingBgImage = null
        if (uri != null && target != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) {
                    NoteImages.copyInto(context, uri)
                }
                if (copied == null) {
                    message = context.getString(R.string.import_failed)
                } else {
                    when (target) {
                        "page" -> page?.let {
                            viewModel.setPageOverride(
                                documentId, it.id,
                                com.blife_os.bisto.core.PageField.BACKGROUND_IMAGE,
                                copied
                            )
                        }
                        "default" -> viewModel.updatePageDefaults { doc ->
                            doc.copy(look = doc.look.copy(backgroundImage = copied))
                        }
                        "document" -> viewModel.applyFieldToDocument(
                            com.blife_os.bisto.core.PageField.BACKGROUND_IMAGE,
                            copied
                        )
                        "external" -> viewModel.setNotesExternalImage(copied)
                    }
                }
            }
        }
    }

    var settingsBackupText by remember { mutableStateOf<String?>(null) }
    val settingsBackupSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val text = settingsBackupText
        settingsBackupText = null
        if (uri != null && text != null) {
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(text.toByteArray())
                }
            }.isSuccess
            message = context.getString(
                if (written) R.string.export_done else R.string.export_failed
            )
        }
    }
    var pendingSettingsRestore by remember {
        mutableStateOf<Map<String, Any?>?>(null)
    }
    val settingsRestorePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    SafTree.readText(context, uri)
                }
                val values = text?.let { parseNotesSettingsBackup(it) }
                if (values == null) {
                    message = context.getString(
                        R.string.settings_settings_restore_failed
                    )
                } else {
                    pendingSettingsRestore = values
                }
            }
        }
    }
    var themesExportText by remember { mutableStateOf<String?>(null) }
    val themesExportSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val text = themesExportText
        themesExportText = null
        if (uri != null && text != null) {
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(text.toByteArray())
                }
            }.isSuccess
            message = context.getString(
                if (written) R.string.export_done else R.string.export_failed
            )
        }
    }
    val themesImportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    SafTree.readText(context, uri)
                }
                val imported = text?.let {
                    com.blife_os.bisto.core.NotesThemes.decodeFile(it)
                }.orEmpty()
                if (imported.isEmpty()) {
                    message = context.getString(
                        R.string.settings_theme_import_failed
                    )
                } else {
                    var merged = notesThemes
                    imported.forEach { theme ->
                        // A name clash never overwrites a saved theme:
                        // the imported one arrives under a free name.
                        val named = if (merged.any { it.name == theme.name }) {
                            theme.copy(
                                name = com.blife_os.bisto.core.NotesThemes
                                    .freeName(theme.name, merged)
                            )
                        } else {
                            theme
                        }
                        merged = com.blife_os.bisto.core.NotesThemes
                            .withSaved(merged, named)
                    }
                    viewModel.setNotesThemes(merged)
                    val importedCategories = text?.let {
                        com.blife_os.bisto.core.NotesThemes.decodeCategories(it)
                    }.orEmpty()
                    if (importedCategories.isNotEmpty()) {
                        viewModel.setThemeCategories(
                            importedCategories.fold(themeCategories) { acc, name ->
                                com.blife_os.bisto.core.NotesThemes
                                    .withCategory(acc, name)
                            }
                        )
                    }
                    message = context.getString(R.string.settings_theme_imported)
                }
            }
        }
    }
    val exportAllNotesPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val notes = viewModel.allNotesForExport()
                val documents = notes.map { note ->
                    DocumentExport.GroupDocument(
                        folderPath = emptyList(),
                        title = note.title.ifBlank { "Untitled" },
                        pages = note.pages,
                        mentionLabels = viewModel.mentionLabelsFor(note.pages),
                        tableColors = note.tableColors,
                        tableMerges = note.tableMerges
                    )
                }
                val outcome = withContext(Dispatchers.IO) {
                    val root = TreeFolder(
                        context, uri, SafTree.rootDocumentUri(uri)
                    )
                    DocumentExport.exportGroup(context, root, documents)
                }
                message = context.getString(
                    if (outcome.failed) R.string.export_failed
                    else R.string.export_done
                )
            }
        }
    }

    // ---------- look resolution: page override > document > global defaults ----------
    // The legacy per-tab look was folded into the defaults once (Preferences migration);
    // only its ink palette still lives on the tab style.

    val overrides = PageOverrides(
        paper = page?.paper, background = page?.background, ink = page?.ink,
        fontSp = page?.fontSp, font = page?.font,
        marginColor = page?.marginColor, backgroundImage = page?.backgroundImage,
        alignment = page?.alignment, lineSpacing = page?.lineSpacing,
        headingScale = page?.headingScale, accentColor = page?.accentColor
    )
    val look = PageDefaults.resolvePageLook(
        defaults.look,
        PageOverrides.fromDocument(documentInk, documentFontSp),
        overrides
    )
    val ground = MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL
    // Ink reads against the page's own ground when the page has a colour;
    // an explicit picker colour is drawn exactly as chosen either way.
    val pageGround = com.blife_os.bisto.core.BlifeColor.argb(look.background) ?: ground
    val textColor = Color(TextInk.resolveValue(look.ink, pageGround))
    val lettering = when (look.font) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }
    val palette = pageStyle.palette.mapNotNull { key -> NoteInk.entries.firstOrNull { it.key == key } }
    val accentColour = com.blife_os.bisto.core.BlifeColor.argb(look.accentColor)
        ?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val colours = EditorColours(
        text = textColor,
        muted = MaterialTheme.colorScheme.onSurfaceVariant,
        accent = accentColour,
        highlight = accentColour.copy(alpha = 0.30f),
        table = MaterialTheme.colorScheme.surfaceVariant,
        ground = ground
    )
    // The canvas draws the displayed page, which lags pageIndex by one database load during
    // a switch; its look comes from that page, not the one already named in the top bar.
    val canvasLook = PageDefaults.resolvePageLook(
        defaults.look,
        PageOverrides.fromDocument(documentInk, documentFontSp),
        PageOverrides(
            paper = displayedPage?.paper, background = displayedPage?.background,
            ink = displayedPage?.ink, fontSp = displayedPage?.fontSp,
            font = displayedPage?.font, marginColor = displayedPage?.marginColor,
            backgroundImage = displayedPage?.backgroundImage,
            alignment = displayedPage?.alignment,
            lineSpacing = displayedPage?.lineSpacing,
            headingScale = displayedPage?.headingScale,
            accentColor = displayedPage?.accentColor
        )
    )
    val canvasGround = com.blife_os.bisto.core.BlifeColor.argb(canvasLook.background)
        ?: ground
    val canvasTextColor = Color(TextInk.resolveValue(canvasLook.ink, canvasGround))
    val canvasLettering = when (canvasLook.font) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }
    val canvasAccent = com.blife_os.bisto.core.BlifeColor
        .argb(canvasLook.accentColor)?.let { Color(it) }
        ?: MaterialTheme.colorScheme.primary
    val canvasColours = colours.copy(
        text = canvasTextColor,
        accent = canvasAccent,
        highlight = canvasAccent.copy(alpha = 0.30f)
    )
    // Line spacing resolved for the displayed page: its own override wins
    // over the section default, exactly like every other page field.
    val canvasLineSpacing = PageDefaults.resolveLineSpacing(
        lineSpacing,
        PageOverrides(lineSpacing = displayedPage?.lineSpacing)
    )
    val canvasBackground = com.blife_os.bisto.core.SheetTints.parseHex(canvasLook.background)
        ?.let { Color(it) } ?: MaterialTheme.colorScheme.background

    // ---------- editing operations, all against blocks ----------

    fun focusedBlock(): NoteBlockEntity? =
        blocks.firstOrNull { it.id == focusBlockId } ?: blocks.firstOrNull { shownOf(it).isNotEmpty() }
            ?: blocks.firstOrNull()

    /** Toolbar edit inside the focused block, on its real selection. */
    fun applyFocused(transform: (String, Int, Int) -> TextEdit) {
        // Never edit while the blocks on screen belong to the page just left.
        if (!blocksReady) return
        val open = page ?: return
        val block = focusedBlock() ?: return
        if (block.kind == com.blife_os.bisto.core.BlockSplit.Kind.IMAGE.name) return
        // A table's cells are edited in the grid; a whole-block text transform
        // here would rewrite pipe lines the writer cannot see.
        if (block.kind == com.blife_os.bisto.core.BlockSplit.Kind.TABLE.name) return
        val shown = shownOf(block)
        val sel = if (block.id == focusBlockId) selection else TextRange(shown.length)
        val edit = transform(shown, sel.min.coerceIn(0, shown.length), sel.max.coerceIn(0, shown.length))
        history?.record(pageValue(), currentBlockData(), force = true)
        viewModel.setBlockContent(open.id, block.id, edit.text + separatorOf(block))
        focusBlockId = block.id
        selection = TextRange(
            edit.selectionStart.coerceIn(0, edit.text.length),
            edit.selectionEnd.coerceIn(0, edit.text.length)
        )
        focusSelection = selection
        rememberCaret()
    }

    fun wrapOrPair(marker: String): (String, Int, Int) -> TextEdit = { text, start, end ->
        RichText.wrapSelection(text, start, end, marker)
            ?: Delimiters.wrap(text, start, end, Delimiters.Pair(marker, marker))
    }

    /** Alignment for the focused block, stored in its data; images align through their meta. */
    fun applyAlign(align: BlockAlign) {
        if (!blocksReady) return
        val open = page ?: return
        val block = focusedBlock() ?: return
        // Data-only change: its own undo step, like every style change.
        history?.record(pageValue(), currentBlockData(), force = true)
        if (block.kind == com.blife_os.bisto.core.BlockSplit.Kind.IMAGE.name) {
            val meta = com.blife_os.bisto.core.ImageSize.parseMeta(block.data)
            viewModel.setBlockData(
                open.id, block.id,
                com.blife_os.bisto.core.ImageSize.encodeMeta(
                    block.data, meta.scale,
                    when (align) {
                        BlockAlign.START -> ImageAlign.START
                        BlockAlign.CENTER -> ImageAlign.CENTER
                        BlockAlign.END -> ImageAlign.END
                        // An image cannot be justified; it sits at the start.
                        BlockAlign.JUSTIFY -> ImageAlign.START
                    }
                )
            )
        } else {
            viewModel.setBlockData(
                open.id, block.id,
                BlockAlignCodec.encode(
                    block.data, align,
                    // Choosing start must be recorded when the page default
                    // is not start, or the block would fall back to it.
                    explicitStart = look.alignment != BlockAlign.START.name
                )
            )
        }
    }

    // History snapshots are page text: undoing an object delete brings
    // back its content and position, but the block is recreated with
    // empty data (table colours/widths, image size/alignment). Remember
    // deleted objects' data here and put it back on the recreated block
    // (core DeletedObjectData decides the match), so delete + undo is
    // whole. Data-only style changes are history steps of their own
    // (snapshots carry block data by id); this stash covers only the
    // recreated-under-a-new-id case above.
    val deletedObjectData = remember {
        mutableListOf<com.blife_os.bisto.core.DeletedObjectData.Remembered>()
    }

    fun rememberDeletedObject(index: Int) {
        val block = blocks.getOrNull(index) ?: return
        if (block.data.isBlank()) return
        deletedObjectData += com.blife_os.bisto.core.DeletedObjectData.Remembered(
            kind = block.kind,
            content = block.content,
            data = block.data,
            index = index
        )
    }

    /** Objects a history rewrite is about to remove: remember their data. */
    fun rememberObjectsLeaving(nextText: String) {
        blocks.forEachIndexed { index, block ->
            if (block.data.isNotBlank() && block.content !in nextText) {
                rememberDeletedObject(index)
            }
        }
    }

    fun restoreDeletedObjectData(
        pageId: Long,
        made: List<com.blife_os.bisto.data.entity.NoteBlockEntity>
    ) {
        if (deletedObjectData.isEmpty()) return
        val candidates = made.map {
            com.blife_os.bisto.core.DeletedObjectData.Candidate(
                id = it.id, kind = it.kind, content = it.content, data = it.data
            )
        }
        val restored = mutableListOf<Int>()
        deletedObjectData.forEachIndexed { stashIndex, remembered ->
            val match = com.blife_os.bisto.core.DeletedObjectData
                .match(remembered, candidates) ?: return@forEachIndexed
            viewModel.setBlockData(pageId, match.id, remembered.data)
            restored += stashIndex
        }
        restored.sortedDescending().forEach { deletedObjectData.removeAt(it) }
    }

    /**
     * Put a history step's block data back on the blocks that are
     * here now (matched by stable id). Empty means the step was
     * recorded without data: leave every block's data untouched.
     * Blocks recreated under a new id (undoing a delete) are handled
     * by [restoreDeletedObjectData] instead.
     */
    fun applyHistoryBlockData(
        pageId: Long,
        blockData: Map<String, String>,
        made: List<NoteBlockEntity>
    ) {
        if (blockData.isEmpty()) return
        made.forEach { block ->
            val data = blockData[block.id] ?: return@forEach
            if (data != block.data) {
                viewModel.setBlockData(pageId, block.id, data)
            }
        }
    }

    fun undo() {
        if (!blocksReady) return
        val open = page ?: return
        val back = history?.undo(pageValue(), currentBlockData()) ?: return
        rememberObjectsLeaving(back.value.text)
        if (back.value.text == pageText) {
            // Data-only step (a style change): no rewrite, just the
            // block data goes back. The caret stays where it is.
            applyHistoryBlockData(open.id, back.blockData, blocks)
            return
        }
        viewModel.rewriteBlocks(open.id, back.value.text) { made ->
            restoreDeletedObjectData(open.id, made)
            applyHistoryBlockData(open.id, back.blockData, made)
            restoreCaret(made, back.value.selection.start) { id, sel ->
                focusBlockId = id
                selection = sel
                focusSelection = sel
            }
        }
    }

    fun redo() {
        if (!blocksReady) return
        val open = page ?: return
        val forward = history?.redo(pageValue(), currentBlockData()) ?: return
        rememberObjectsLeaving(forward.value.text)
        if (forward.value.text == pageText) {
            applyHistoryBlockData(open.id, forward.blockData, blocks)
            return
        }
        viewModel.rewriteBlocks(open.id, forward.value.text) { made ->
            restoreDeletedObjectData(open.id, made)
            applyHistoryBlockData(open.id, forward.blockData, made)
            restoreCaret(made, forward.value.selection.start) { id, sel ->
                focusBlockId = id
                selection = sel
                focusSelection = sel
            }
        }
    }

    fun goPage(index: Int) {
        rememberCaret()
        viewModel.goToPage(index)
    }

    fun previousPage() {
        PageOrder.previousIndex(pageIndex)?.let { goPage(it) }
    }

    fun nextPage() {
        val next = PageOrder.nextIndex(pages.size, pageIndex)
        if (next != null) goPage(next) else {
            rememberCaret()
            viewModel.addPage(documentId)
            lastPageCreatedAt = System.currentTimeMillis()
        }
    }

    // The link under the caret, when there is one: tapping a link lands the caret in it and
    // this is what offers to open or edit it, without hijacking the tap itself.
    val caretBlock = blocks.firstOrNull { it.id == focusBlockId }
    val caretLink: String? = if (!readingMood && caretBlock != null &&
        selection.min == selection.max
    ) {
        RichText.linkAt(shownOf(caretBlock), selection.min)
    } else {
        null
    }

    // What formatting is in effect at the caret, for the toolbar's active states and the
    // heading/alignment/colour panels. Only read from the focused block of the page whose
    // blocks are actually loaded, so a switch in flight never shows the old page's state.
    val focusedBlockNow = blocks.firstOrNull { it.id == focusBlockId }
    val activeFormats = if (focusedBlockNow != null && blocksReady) {
        FormatState.detect(shownOf(focusedBlockNow), selection.min, selection.max)
    } else {
        ActiveFormats()
    }
    val focusedAlign = focusedBlockNow?.let { BlockAlignCodec.parseOrNull(it.data) }
        ?: BlockAlign.entries.firstOrNull { it.name == look.alignment }
        ?: BlockAlign.START

    // ---------- slash commands & @-mentions ----------
    val triggerBlock = focusedBlockNow
    val triggerText = triggerBlock?.let { shownOf(it) }.orEmpty()
    // Slash/mention menus can never open while reading: no typing
    // reaches a field, and the trigger itself is not even derived.
    val rawTrigger = if (!readingMood && blocksReady && triggerBlock != null &&
        selection.min == selection.max
    ) {
        EditorTriggers.detect(
            triggerText, selection.min, triggerBlock.kind,
            slashEnabled = editorAssist.slashEnabled,
            mentionsEnabled = editorAssist.mentionsEnabled
        )
    } else {
        null
    }
    val triggerKey = rawTrigger?.let { "${triggerBlock?.id}:${it.kind}:${it.start}" }
    val activeTrigger = rawTrigger?.takeIf { triggerKey != dismissedTrigger }
    LaunchedEffect(triggerKey) {
        if (rawTrigger?.kind != EditorTriggerKind.MENTION) mentionKind = null
    }
    LaunchedEffect(mentionKind, activeTrigger?.query, activeTrigger?.kind) {
        val kind = mentionKind
        val trigger = activeTrigger
        if (kind != null && trigger?.kind == EditorTriggerKind.MENTION) {
            mentionCandidates = runCatching {
                mentionResolver.search(kind, trigger.query)
            }.getOrDefault(emptyList())
        }
    }
    // Mention card titles for this page, resolved once per reference; a
    // null value is a known-unavailable target, not "still loading".
    val pageMentionRefs = remember(blocks) {
        blocks.flatMap { block -> Mentions.findAll(block.content).map { it.ref } }
            .distinct()
    }
    LaunchedEffect(pageMentionRefs, notesThemes) {
        // Re-resolve every reference on the page (not only new ones), so
        // a target renamed or deleted since the page opened shows its
        // live title / unavailable state in the inline chip and card.
        if (pageMentionRefs.isNotEmpty()) {
            val resolved = pageMentionRefs.associate { ref ->
                ref.toString() to runCatching { mentionResolver.titleOf(ref) }
                    .getOrNull()
            }
            if (resolved != mentionLabels) mentionLabels = resolved
        } else if (mentionLabels.isNotEmpty()) {
            mentionLabels = emptyMap()
        }
    }
    LaunchedEffect(mentionPreviewRef) {
        val ref = mentionPreviewRef ?: return@LaunchedEffect
        mentionPreview = runCatching { mentionResolver.resolve(ref) }
            .getOrDefault(MentionPreview.unavailable(ref))
    }
    // Back closes an open menu before it leaves the page.
    BackHandler(enabled = activeTrigger != null) {
        dismissedTrigger = triggerKey
    }

    fun commandFailed() {
        message = context.getString(R.string.editor_command_failed)
    }

    /** One block edit from a command/mention: history first, caret restored. */
    fun writeBlockEdit(block: NoteBlockEntity, edit: TextEdit) {
        val open = page ?: return
        history?.record(pageValue(), currentBlockData(), force = true)
        viewModel.setBlockContent(open.id, block.id, edit.text + separatorOf(block))
        focusBlockId = block.id
        selection = TextRange(
            edit.selectionStart.coerceIn(0, edit.text.length),
            edit.selectionEnd.coerceIn(0, edit.text.length)
        )
        focusSelection = selection
        rememberCaret()
    }

    /**
     * Executes one slash command through the editor's existing actions:
     * the `/query` is removed first, then the same transform/panel/picker
     * the toolbar uses runs at the caret the query stood at.
     */
    fun executeCommand(def: EditorCommandDef) {
        val trigger = activeTrigger
        val block = triggerBlock
        val open = page
        if (trigger == null || block == null || open == null || !blocksReady) {
            commandFailed()
            return
        }
        val cleaned = EditorTriggers.remove(triggerText, trigger)
        fun local(transform: (String, Int, Int) -> TextEdit) {
            writeBlockEdit(
                block,
                transform(cleaned.text, cleaned.selectionStart, cleaned.selectionEnd)
            )
        }
        fun globalCleaned(): Pair<String, Int> {
            val blockOffset = blocks.takeWhile { it.id != block.id }
                .sumOf { it.content.length }
            val text = pageText.substring(0, blockOffset) + cleaned.text +
                separatorOf(block) +
                pageText.substring(blockOffset + block.content.length)
            return text to blockOffset + cleaned.selectionStart
        }
        when (def.id) {
            "bold" -> local(wrapOrPair("**"))
            "italic" -> local(wrapOrPair("*"))
            "underline" -> local { text, start, end ->
                RichText.wrapUnderline(text, start, end) ?: TextEdit(
                    text.substring(0, start) + "<u></u>" + text.substring(end),
                    start + 3, start + 3
                )
            }
            "strike" -> local(wrapOrPair("~~"))
            "highlight" -> local(wrapOrPair("=="))
            "heading1" -> local { t, s, e -> RichText.setHeading(t, s, e, 1) }
            "heading2" -> local { t, s, e -> RichText.setHeading(t, s, e, 2) }
            "heading3" -> local { t, s, e -> RichText.setHeading(t, s, e, 3) }
            "text" -> local { t, s, e -> RichText.setHeading(t, s, e, 0) }
            "bullet" -> local { t, s, e -> ListFormat.apply(t, s, e, ListStyle.DOT) }
            "todo" -> local { t, s, _ -> RichText.toggleCheck(t, s) }
            "quote" -> local { t, s, e -> RichText.togglePrefix(t, s, e, "> ") }
            "color" -> {
                writeBlockEdit(block, cleaned)
                toolbarPanel = EditorAction.COLOUR
            }
            "number" -> {
                writeBlockEdit(block, cleaned)
                toolbarPanel = EditorAction.NUMBER
            }
            "align" -> {
                writeBlockEdit(block, cleaned)
                toolbarPanel = EditorAction.ALIGN
            }
            "help" -> {
                writeBlockEdit(block, cleaned)
                commandHelpOpen = true
            }
            "mention" -> {
                if (!editorAssist.mentionsEnabled) {
                    commandFailed()
                } else {
                    writeBlockEdit(
                        block, EditorTriggers.replace(triggerText, trigger, "@")
                    )
                }
            }
            "table" -> {
                writeBlockEdit(block, cleaned)
                tableSheet = true
            }
            "image" -> {
                writeBlockEdit(block, cleaned)
                // Blocks and selection already hold the cleaned text, so the
                // global caret is exactly where the query stood.
                pendingImage = open.id to globalCaret(blocks, focusBlockId, selection)
                imagePicker.launch("image/*")
            }
            "divider" -> {
                val (text, caret) = globalCleaned()
                val divider = "\n" + "─".repeat(26) + "\n"
                applyWhole(
                    TextEdit(
                        text.substring(0, caret) + divider + text.substring(caret),
                        caret + divider.length, caret + divider.length
                    )
                )
            }
            "toggle" -> {
                val (text, caret) = globalCleaned()
                applyWhole(
                    com.blife_os.bisto.core.Toggles.toggleAction(text, caret, toggleTitle)
                )
            }
            "indent", "outdent" -> {
                val (text, caret) = globalCleaned()
                val edit = com.blife_os.bisto.core.Toggles
                    .shiftDepth(text, caret, if (def.id == "indent") 1 else -1)
                if (edit != null) applyWhole(edit) else commandFailed()
            }
            "block" -> {
                val (text, caret) = globalCleaned()
                applyWhole(com.blife_os.bisto.core.Blocks.insertAt(text, caret))
            }
            // Undo/redo act on the recorded history, which includes the
            // typed query: undoing removes it with the edit it belongs to.
            "undo" -> undo()
            "redo" -> redo()
            else -> commandFailed()
        }
    }

    fun insertMention(candidate: MentionCandidate) {
        val trigger = activeTrigger
        val block = triggerBlock
        if (trigger == null || block == null || !blocksReady) {
            commandFailed()
            return
        }
        writeBlockEdit(
            block,
            EditorTriggers.replace(
                triggerText, trigger, Mentions.token(candidate.ref) + " "
            )
        )
        // The chip reads @Title from the first frame, not after a reload.
        mentionLabels = mentionLabels +
            (candidate.ref.toString() to candidate.title)
        mentionKind = null
    }

    fun onMentionCardTap(ref: EntityRef) {
        val knownUnavailable = ref.toString() in mentionLabels &&
            mentionLabels[ref.toString()] == null
        when {
            editorAssist.mentionPreview || onOpenRelated == null -> {
                mentionPreview = null
                mentionPreviewRef = ref
            }
            knownUnavailable -> message = context.getString(
                R.string.editor_mention_unavailable
            )
            // A theme has no screen of its own to open: Open goes to the
            // saved-themes popup, where applying uses the existing flow.
            ref.kind == EntityKind.THEME -> mentionThemesOpen = true
            else -> onOpenRelated.invoke(ref)
        }
    }

    val slashCommands = if (activeTrigger?.kind == EditorTriggerKind.SLASH) {
        EditorCommands.search(
            activeTrigger.query,
            editorAssist.visibleCommands().filter { def ->
                EditorCommands.isAvailable(
                    def,
                    EditorCommandContext(
                        blockKind = triggerBlock?.kind,
                        hasSelection = selection.min != selection.max,
                        canUndo = history?.canUndo == true,
                        canRedo = history?.canRedo == true
                    )
                )
            }
        )
    } else {
        emptyList()
    }

    var transitionRunning by remember { mutableStateOf(false) }
    val scroll = remember(blocksPageId) {
        ScrollState(viewModel.scrollByPage[blocksPageId] ?: 0)
    }
    LaunchedEffect(scroll, blocksPageId) {
        if (blocksPageId == 0L) return@LaunchedEffect
        snapshotFlow { scroll.value }.collect { viewModel.scrollByPage[blocksPageId] = it }
    }

    // ---------- Reading Mood (Phase 5) ----------
    //
    // Entry snapshots the editor exactly as it is — focused block,
    // selection, scroll — flushes autosave, closes every editing
    // surface and drops focus/keyboard. The canvas itself never leaves
    // composition, so content, layout and formatting are the page's own;
    // BlockPage just renders it read-only. Exit clears the session's
    // temporary highlights and puts the snapshot back: same scroll,
    // same selection, document model untouched throughout.
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun enterReading() {
        if (!readingSettings.enabled || readingMood || !loaded) return
        rememberCaret()
        viewModel.flushNow()
        savedFocusBlockId = focusBlockId
        savedSelection = selection
        savedScroll = scroll.value
        // Every editing surface closes: panels, menus, sheets, dialogs.
        toolbarPanel = null
        menu = false
        overview = false
        tableSheet = false
        settingsOpen = false
        exportDialog = false
        relatedDialog = false
        historySheet = false
        commandHelpOpen = false
        mentionKind = null
        mentionPreviewRef = null
        linkEditing = null
        customInkPicking = false
        confirmingDelete = false
        dismissedTrigger = triggerKey
        // A stale requested selection must not re-apply inside reading;
        // exit writes the saved one back, which is what restores it.
        focusSelection = null
        tempHighlights = com.blife_os.bisto.core.TempHighlights.clear()
        tempCellHighlights =
            com.blife_os.bisto.core.TempHighlights.clearCells()
        readingSelection = null
        focusManager.clearFocus()
        keyboardController?.hide()
        readingMood = true
    }

    fun exitReading() {
        if (!readingMood) return
        readingMood = false
        tempHighlights = com.blife_os.bisto.core.TempHighlights.clear()
        tempCellHighlights =
            com.blife_os.bisto.core.TempHighlights.clearCells()
        readingSelection = null
        focusBlockId = savedFocusBlockId
        selection = savedSelection
        focusSelection = savedSelection
        focusManager.clearFocus()
        keyboardController?.hide()
        // The bars returning shrink the viewport; put the scroll back
        // where the writer left it once the canvas has its old size
        // (scrolling before the relayout would clamp to reading's
        // smaller maximum and land short).
        scope.launch {
            repeat(2) {
                androidx.compose.runtime.withFrameNanos { }
            }
            scroll.scrollTo(savedScroll)
        }
    }

    // Back while reading returns to editing, never leaves the document.
    BackHandler(enabled = readingMood) { exitReading() }

    // Block geometry in canvas-content coordinates, reported by BlockPage as it lays out.
    var blockBounds by remember(blocksPageId) {
        mutableStateOf<Map<String, BlockTapBounds>>(emptyMap())
    }

    /**
     * Tap-to-write: the canvas gesture observer reports every tap; a tap on a block resolves
     * to None (the native field/object already handled it) and blank space resolves to the
     * logical position it sits at — beginning, between blocks, or end.
     */
    fun onCanvasTap(offset: Offset) {
        val open = displayedPage ?: return
        // Reading: a tap selects text natively or does nothing; it
        // never places a caret for writing and never inserts a block.
        if (!loaded || transitionRunning || readingMood) return
        val bounds = blocks.map { blockBounds[it.id] ?: return }
        when (val hit = TapInsertionResolver.resolve(offset.y + scroll.value, bounds)) {
            TapInsertion.None -> Unit
            is TapInsertion.FocusBlock -> blocks.getOrNull(hit.index)?.let { block ->
                requestBlockFocus(block.id, TextRange(shownOf(block).length))
            }
            is TapInsertion.InsertBlock -> {
                displayedHistory?.record(pageValue(), currentBlockData(), force = true)
                viewModel.insertBlock(open.id, hit.index, "\n\n") { made ->
                    requestBlockFocus(made, TextRange.Zero)
                }
            }
        }
    }

    // Page-change slide: duration follows the system animator scale, so animations-off
    // (and reduced-motion setups that zero it) get an instant change. While a slide runs,
    // tap-to-write is held — the content is translated, so a tap's offset would map to the
    // wrong block.
    val animatorScale = remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }
    // Reduced motion, two ways: the Notes-wide animation switch, and the system
    // animator scale Step 4 already honoured. Either one off = instant page change.
    val transitionMs = if (pageAnimations && transitionStyle != TransitionStyle.NONE) {
        (PageTransition.durationMs(animatorScale) * transitionSpeed.scale)
            .roundToInt().coerceAtLeast(0)
    } else {
        0
    }

    // Interactive horizontal page drag: the current page and its neighbour are
    // both drawn, translated by [dragOffsetPx], so stopping midway shows part
    // of each. Release settles by progress + velocity (PageTransition), the
    // completion slide runs from wherever the finger left the pages, and only
    // then does the page actually change — with the AnimatedContent slide
    // suppressed, because the pages have already travelled.
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var canvasWidthPx by remember { mutableIntStateOf(0) }
    var dragSettling by remember { mutableStateOf(false) }
    var dragFromPageId by remember { mutableStateOf(0L) }
    var suppressSlide by remember { mutableStateOf(false) }
    var tableTouchActive by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    fun settleDrag(offsetPx: Float, velocityPxPerSec: Float) {
        val width = canvasWidthPx.toFloat()
        if (width <= 0f || dragSettling) {
            dragOffsetPx = 0f
            return
        }
        val hasPrevious = displayedIndex > 0
        // Past the last page the neighbour is a fresh page, as swipe-to-create
        // has always promised; its preview is the blank page being created.
        val decision = PageTransition.settleDirection(
            offsetPx = offsetPx,
            widthPx = width,
            velocityPxPerSec = velocityPxPerSec,
            hasPrevious = hasPrevious,
            hasNext = pages.isNotEmpty()
        )
        val target = when (decision) {
            1 -> -width
            -1 -> width
            else -> 0f
        }
        val duration = PageTransition.settleDurationMs(
            remainingPx = target - dragOffsetPx,
            widthPx = width,
            velocityPxPerSec = velocityPxPerSec,
            baseMs = transitionMs
        )
        val fromIndex = displayedIndex
        val fromPageId = blocksPageId
        // Settling from the moment of release: a new touch during the completion
        // slide cannot start a second drag from a translated canvas and jump.
        dragFromPageId = fromPageId
        if (decision != 0) suppressSlide = true
        dragSettling = true
        settleJob?.cancel()
        settleJob = scope.launch {
            if (duration > 0) {
                animate(
                    initialValue = dragOffsetPx,
                    targetValue = target,
                    initialVelocity = velocityPxPerSec,
                    animationSpec = tween(duration, easing = FastOutSlowInEasing)
                ) { value, _ -> dragOffsetPx = value }
            } else {
                dragOffsetPx = target
            }
            if (decision == 0) {
                dragOffsetPx = 0f
                dragSettling = false
            } else {
                // Keep the neighbour covering the canvas until its blocks are
                // loaded; the blocksPageId effect then resets the offset with
                // no second slide and no flash of the page just left.
                rememberCaret()
                when {
                    decision < 0 -> goPage(fromIndex - 1)
                    fromIndex + 1 in pages.indices -> goPage(fromIndex + 1)
                    else -> {
                        viewModel.addPage(documentId)
                        lastPageCreatedAt = System.currentTimeMillis()
                    }
                }
                // Safety net: a load that never lands must not strand the
                // canvas translated with the neighbour frozen over it.
                delay(1500)
                if (dragSettling && blocksPageId == dragFromPageId) {
                    dragSettling = false
                    suppressSlide = false
                    dragOffsetPx = 0f
                }
            }
        }
    }

    // Tap-to-write + full-page swipe, observed from the canvas ancestor (see
    // PageCanvasGestures for why the old overlay sibling ate every tap). Inert for page
    // turns while text is selected, while a table grid has the finger (scrolling
    // or resizing it must not flip pages), and while a drag is settling; taps
    // still resolve so blank space can place the caret.
    val canvasGestures = rememberPageCanvasGestures(
        vertical = defaults.nav == PageNav.VERTICAL,
        // No page-turn swipe while reading either: past the last page
        // that swipe creates a page, and reading must not modify
        // anything. Scrolling the page itself still works.
        swipeEnabled = swipeEnabled && !readingMood &&
            pageMovingMode == PageMovingMode.SWIPE &&
            selection.min == selection.max &&
            blocksReady && !dragSettling && !tableTouchActive,
        atTop = scroll.value == 0,
        atBottom = scroll.value >= scroll.maxValue,
        onPrevious = { previousPage() },
        onNext = { nextPage() },
        onTap = { offset -> if (!dragSettling && dragOffsetPx == 0f) onCanvasTap(offset) },
        onHorizontalDrag = { raw ->
            if (!dragSettling) {
                settleJob?.cancel()
                dragOffsetPx = PageTransition.clampDragOffset(
                    offsetPx = raw,
                    widthPx = canvasWidthPx.toFloat(),
                    hasPrevious = displayedIndex > 0,
                    hasNext = pages.isNotEmpty()
                )
            }
        },
        onHorizontalDragEnd = { offsetPx, velocity ->
            settleDrag(
                PageTransition.clampDragOffset(
                    offsetPx = offsetPx,
                    widthPx = canvasWidthPx.toFloat(),
                    hasPrevious = displayedIndex > 0,
                    hasNext = pages.isNotEmpty()
                ),
                velocity
            )
        },
        onHorizontalDragCancel = { settleDrag(0f, 0f) }
    )

    var lastDisplayedId by remember(documentId) { mutableStateOf(0L) }
    LaunchedEffect(blocksPageId) {
        val previous = lastDisplayedId
        lastDisplayedId = blocksPageId
        if (dragSettling && blocksPageId != 0L && blocksPageId != dragFromPageId) {
            // The dragged-to page is loaded and already covering the canvas:
            // drop the translation and the neighbour preview in the same frame.
            dragSettling = false
            suppressSlide = false
            dragOffsetPx = 0f
        } else if (previous != 0L && blocksPageId != 0L && previous != blocksPageId &&
            transitionMs > 0 && !suppressSlide
        ) {
            transitionRunning = true
            delay(transitionMs.toLong())
            transitionRunning = false
        }
    }
    // Frozen copies of pages as they were last live, for the outgoing half of the slide.
    var pageSnapshots by remember(documentId) {
        mutableStateOf<Map<Long, PageSnapshot>>(emptyMap())
    }
    SideEffect {
        if (blocksPageId != 0L) {
            val snapshot = PageSnapshot(
                blocks = blocks,
                colours = canvasColours,
                textColor = canvasTextColor,
                fontSp = canvasLook.fontSp,
                lettering = canvasLettering,
                background = canvasBackground,
                paper = PaperStyle.fromKey(canvasLook.paper),
                backgroundImage = canvasLook.backgroundImage,
                alignment = BlockAlign.entries
                    .firstOrNull { it.name == canvasLook.alignment }
                    ?: BlockAlign.START,
                lineSpacing = canvasLineSpacing,
                headingScale = canvasLook.headingScale
            )
            if (pageSnapshots[blocksPageId] != snapshot) {
                pageSnapshots = pageSnapshots + (blocksPageId to snapshot)
            }
        }
    }

    // Export actions shared by the overflow menu and the settings Import/Export category.
    fun exportPageMarkdown() {
        viewModel.flushNow()
        val exportTitle = title
        val exportPage = pageText
        val pageNumber = pageIndex + 1
        scope.launch {
            val labels = viewModel.mentionLabelsFor(listOf(exportPage))
            val colors = viewModel.tableColorsForOpenDocument()
                .getOrElse(pageNumber - 1) { emptyList() }
            val merges = viewModel.tableMergesForOpenDocument()
                .getOrElse(pageNumber - 1) { emptyList() }
            markdownText = MarkdownFile.export(
                exportTitle, listOf(exportPage),
                mentionLabel = { ref -> labels[ref.toString()] },
                tableColors = listOf(colors),
                tableMerges = listOf(merges)
            )
            val name = DocumentExport.safeName(exportTitle.ifBlank { "Blife" })
            markdownSaver.launch("$name-page-$pageNumber.md")
        }
    }
    fun exportPagePdf() {
        viewModel.flushNow()
        val exportTitle = title
        val exportPage = pageText
        val pageNumber = pageIndex + 1
        scope.launch {
            val labels = viewModel.mentionLabelsFor(listOf(exportPage))
            pdfBytes = withContext(Dispatchers.IO) {
                NotePdf.build(context, exportTitle, listOf(exportPage)) { ref ->
                    labels[ref.toString()]
                }
            }
            val name = DocumentExport.safeName(exportTitle.ifBlank { "Blife" })
            pdfSaver.launch("$name-page-$pageNumber.pdf")
        }
    }
    fun exportDocumentPdf() {
        viewModel.flushNow()
        // Every page goes into the PDF, images included.
        val exportTitle = title
        val exportPages = allPageTexts()
        scope.launch {
            val labels = viewModel.mentionLabelsFor(exportPages)
            pdfBytes = withContext(Dispatchers.IO) {
                NotePdf.build(context, exportTitle, exportPages) { ref ->
                    labels[ref.toString()]
                }
            }
            val name = DocumentExport.safeName(exportTitle.ifBlank { "Blife" })
            pdfSaver.launch("$name.pdf")
        }
    }

    // Exactly three regions: the fixed top bar, the scrolling page canvas, and the bottom
    // editing toolbar. The activity is edge-to-edge, so insets are owned explicitly here
    // instead of Scaffold's defaults (which assume Material bars that inset themselves):
    // NoteTopBar applies statusBars+displayCutout, the bottom region applies
    // navigationBars union ime (clear of the nav bar, above the keyboard, never double-counted),
    // and the content padding Scaffold hands back is exactly those two bars' heights.
    Box(
        Modifier
            .fillMaxSize()
            .background(
                blifeColorOrNull(externalColor)
                    ?: MaterialTheme.colorScheme.background
            )
    ) {
    if (externalImage != null) {
        UriImage(
            uri = externalImage,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (readingMood) {
                // Reading Mood: the whole editing top bar (title field,
                // page selector, gear, overflow) is gone. The only
                // controls are the obvious way back to editing and, while
                // text is selected, the temporary-highlight actions.
                val sel = readingSelection
                val selBlock = sel?.let { (id, _) ->
                    blocks.firstOrNull { it.id == id }
                }
                val canHighlight = readingSettings.tempHighlightEnabled &&
                    sel != null && selBlock != null &&
                    sel.second.min != sel.second.max
                ReadingTopBar(
                    containerColor = blifeColorOrNull(topToolbarColor),
                    highlightColor = readingSettings.defaultHighlightColor,
                    showHighlightActions = canHighlight,
                    selectionHighlighted = canHighlight && sel != null &&
                        com.blife_os.bisto.core.TempHighlights.overlapsAny(
                            tempHighlights, sel.first,
                            sel.second.min, sel.second.max
                        ),
                    onApplyHighlight = {
                        if (sel != null && selBlock != null) {
                            tempHighlights =
                                com.blife_os.bisto.core.TempHighlights.add(
                                    tempHighlights, sel.first,
                                    sel.second.min, sel.second.max,
                                    readingSettings.defaultHighlightColor,
                                    shownOf(selBlock).length
                                )
                        }
                    },
                    onRemoveHighlight = {
                        if (sel != null) {
                            tempHighlights =
                                com.blife_os.bisto.core.TempHighlights.remove(
                                    tempHighlights, sel.first,
                                    sel.second.min, sel.second.max
                                )
                        }
                    },
                    onExit = { exitReading() }
                )
            } else NoteTopBar(
                title = title,
                placeholder = stringResource(placeholderRes),
                onTitleChange = onTitleChange,
                onBack = { leave() },
                containerColor = blifeColorOrNull(topToolbarColor)
            ) {
                extraTopActions()
                // Reading Mood entry, in the upper editor area. A
                // labelled pill like the page selector beside it: no
                // icon guessing, and hidden entirely when the writer
                // turned Reading Mood off in settings.
                if (readingSettings.enabled) {
                    val enterLabel = stringResource(R.string.reading_enter)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { enterReading() }
                            .semantics { contentDescription = enterLabel }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.reading_enter_short),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Spacer(Modifier.size(4.dp))
                }
                PageSelector(
                    current = (pageIndex + 1).coerceIn(1, pages.size.coerceAtLeast(1)),
                    total = pages.size.coerceAtLeast(1),
                    onClick = { overview = true }
                )
                Spacer(Modifier.size(4.dp))
                // Gear = settings only: the full-screen categorized settings page.
                // Flush first so nothing unsaved is at risk while it is open.
                IconButton(onClick = {
                    rememberCaret()
                    viewModel.flushNow()
                    settingsOpen = true
                }) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.settings_action),
                        tint = androidx.compose.material3.LocalContentColor.current
                    )
                }
                // Overflow = document actions that are not settings.
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.notes_overflow),
                            tint = androidx.compose.material3.LocalContentColor.current
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.pages_title)) },
                            onClick = {
                                menu = false
                                overview = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.a11y_editor_add_page)) },
                            onClick = {
                                menu = false
                                rememberCaret()
                                viewModel.addPage(documentId)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_attach)) },
                            onClick = {
                                menu = false
                                attachPicker.launch(arrayOf("*/*"))
                            }
                        )
                        if (showMarkdown) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_md_title)) },
                                onClick = {
                                    menu = false
                                    viewModel.flushNow()
                                    exportDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.import_md_file)) },
                                onClick = {
                                    menu = false
                                    markdownPicker.launch(
                                        arrayOf("text/*", "application/octet-stream")
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.import_md_folder)) },
                                onClick = {
                                    menu = false
                                    importTreePicker.launch(null)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.note_export_pdf)) },
                            onClick = {
                                menu = false
                                exportDocumentPdf()
                            }
                        )
                        if (relatedRef != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.idea_related)) },
                                onClick = {
                                    menu = false
                                    relatedDialog = true
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.history_save_version)) },
                            onClick = {
                                menu = false
                                historySheet = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.history_title)) },
                            onClick = {
                                menu = false
                                historySheet = true
                            }
                        )
                        if (pinned != null && onPinToggle != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.note_pin)) },
                                onClick = {
                                    menu = false
                                    onPinToggle()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.common_delete)) },
                            onClick = {
                                menu = false
                                if (confirmDelete) {
                                    confirmingDelete = true
                                    scope.launch {
                                        deleteHistoryCount = viewModel
                                            .historyCountFor(listOf(documentId))
                                    }
                                } else {
                                    onDelete()
                                }
                            }
                        )
                    }
                }
            }
        },
        bottomBar = {
            // Reading Mood hides the whole bottom region: formatting
            // toolbar, panels, slash/mention menus and the link row.
            if (loaded && !readingMood) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            blifeColorOrNull(toolbarColor)
                                ?: MaterialTheme.colorScheme.surface
                        )
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.union(WindowInsets.ime)
                        )
                        .padding(horizontal = 18.dp)
                ) {
                // Slash / mention menus, anchored above the toolbar: the
                // keyboard stays up and typing filters through the query
                // already in the block.
                if (activeTrigger?.kind == EditorTriggerKind.SLASH) {
                    SlashCommandMenu(
                        commands = slashCommands,
                        onPick = { executeCommand(it) }
                    )
                }
                if (activeTrigger?.kind == EditorTriggerKind.MENTION) {
                    MentionMenu(
                        kind = mentionKind,
                        kinds = Mentions.mentionableKinds,
                        candidates = mentionCandidates,
                        onPickKind = { mentionKind = it },
                        onBackToSections = { mentionKind = null },
                        onPick = { insertMention(it) }
                    )
                }
                AnimatedVisibility(visible = caretLink != null) {
                    val target = caretLink.orEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = target,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            if (!DocumentLinks.open(context, target)) {
                                message = context.getString(
                                    if (DocumentLinks.normalise(target) == null) {
                                        R.string.editor_link_invalid
                                    } else {
                                        R.string.editor_link_open_failed
                                    }
                                )
                            }
                        }) { Text(stringResource(R.string.editor_open_link)) }
                        // Edit only for a real markdown link; an auto-recognised URL
                        // or phone number is opened (https/tel) as written.
                        val markdownLink = caretBlock?.let { block ->
                            findLinkEdit(block.id, shownOf(block), selection.min)
                        }
                        if (markdownLink != null) {
                            TextButton(onClick = { linkEditing = markdownLink }) {
                                Text(stringResource(R.string.editor_edit_link))
                            }
                        }
                    }
                }
                // Expandable editing panels above the toolbar: heading level, alignment,
                // text colour. Each shows the state in effect at the caret.
                AnimatedVisibility(visible = toolbarPanel != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        when (toolbarPanel) {
                            EditorAction.HEADING -> {
                                PanelChoice(
                                    label = stringResource(R.string.editor_heading_normal),
                                    selected = activeFormats.headingLevel == 0
                                ) {
                                    applyFocused { t, s, e -> RichText.setHeading(t, s, e, 0) }
                                    toolbarPanel = null
                                }
                                (1..3).forEach { level ->
                                    PanelChoice(
                                        label = "H$level",
                                        selected = activeFormats.headingLevel == level
                                    ) {
                                        applyFocused { t, s, e ->
                                            RichText.setHeading(t, s, e, level)
                                        }
                                        toolbarPanel = null
                                    }
                                }
                            }
                            EditorAction.NUMBER -> {
                                // Ordered styles side by side; the caret line's own
                                // style draws selected, applying one renumbers in it.
                                listOf(
                                    ListStyle.NUMBER to "1.",
                                    ListStyle.ROMAN to "I.",
                                    ListStyle.LOWER_ALPHA to "a.",
                                    ListStyle.UPPER_ALPHA to "A.",
                                    ListStyle.ARABIC_ALPHA to "أ."
                                ).forEach { (style, label) ->
                                    PanelChoice(
                                        label = label,
                                        selected = activeFormats.listStyle == style
                                    ) {
                                        applyFocused { t, s, e ->
                                            ListFormat.apply(t, s, e, style)
                                        }
                                        toolbarPanel = null
                                    }
                                }
                            }
                            EditorAction.ALIGN -> {
                                listOf(
                                    BlockAlign.START to R.string.editor_align_start,
                                    BlockAlign.CENTER to R.string.editor_align_center,
                                    BlockAlign.END to R.string.editor_align_end,
                                    BlockAlign.JUSTIFY to
                                        R.string.settings_align_justify
                                ).forEach { (align, labelRes) ->
                                    PanelChoice(
                                        label = stringResource(labelRes),
                                        selected = focusedAlign == align
                                    ) {
                                        applyAlign(align)
                                        toolbarPanel = null
                                    }
                                }
                            }
                            EditorAction.COLOUR -> {
                                PanelChoice(
                                    label = stringResource(R.string.editor_colour_default),
                                    selected = activeFormats.ink == null
                                ) {
                                    applyFocused { text, start, end ->
                                        NoteInkMarkup.clear(text, start, end)
                                    }
                                }
                                (palette.ifEmpty { NoteInk.entries }).forEach { ink ->
                                    val isActive = activeFormats.ink == ink
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Color(Contrast.adjust(ink.argb, ground))
                                            )
                                            .border(
                                                width = if (isActive) 2.dp else 1.dp,
                                                color = if (isActive) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outline
                                                },
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                // Selected words only; with no selection the
                                                // colour waits at the caret for what is typed
                                                // next. The page/block is never recoloured.
                                                applyFocused { text, start, end ->
                                                    if (start == end) {
                                                        NoteInkMarkup.paintCaret(text, start, ink)
                                                    } else {
                                                        NoteInkMarkup.paint(text, start, end, ink)
                                                            ?: TextEdit(text, start, end)
                                                    }
                                                }
                                            }
                                            .semantics {
                                                contentDescription = ink.name
                                                selected = isActive
                                            }
                                    )
                                }
                                // Any colour at all, through the shared
                                // picker; painted as [[#RRGGBB]] markup.
                                val customActive = activeFormats.inkHex
                                if (customActive != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(
                                                blifeColorOrNull(customActive)
                                                    ?: Color.Transparent
                                            )
                                            .border(
                                                2.dp,
                                                MaterialTheme.colorScheme.primary,
                                                CircleShape
                                            )
                                    )
                                }
                                TextButton(onClick = { customInkPicking = true }) {
                                    Text(stringResource(R.string.color_custom))
                                }
                            }
                            else -> Unit
                        }
                    }
                }
                EditorToolbar(
                    containerColor = blifeColorOrNull(toolbarColor),
                    canUndo = history?.canUndo == true,
                    canRedo = history?.canRedo == true,
                    onUndo = { undo() },
                    onRedo = { redo() },
                    onColour = { toolbarPanel = if (toolbarPanel == EditorAction.COLOUR) null else EditorAction.COLOUR },
                    onHeading = { toolbarPanel = if (toolbarPanel == EditorAction.HEADING) null else EditorAction.HEADING },
                    onBullet = { applyFocused { t, s, e -> ListFormat.apply(t, s, e, ListStyle.DOT) } },
                    onNumber = { toolbarPanel = if (toolbarPanel == EditorAction.NUMBER) null else EditorAction.NUMBER },
                    onCheck = { applyFocused { t, s, _ -> RichText.toggleCheck(t, s) } },
                    onQuote = { applyFocused { t, s, e -> RichText.togglePrefix(t, s, e, "> ") } },
                    onAlign = { toolbarPanel = if (toolbarPanel == EditorAction.ALIGN) null else EditorAction.ALIGN },
                    onHighlight = { applyFocused(wrapOrPair("==")) },
                    onBold = { applyFocused(wrapOrPair("**")) },
                    onItalic = { applyFocused(wrapOrPair("*")) },
                    onUnderline = {
                        applyFocused { text, start, end ->
                            RichText.wrapUnderline(text, start, end) ?: TextEdit(
                                text.substring(0, start) + "<u></u>" + text.substring(end),
                                start + 3, start + 3
                            )
                        }
                    },
                    onStrike = { applyFocused(wrapOrPair("~~")) },
                    onDivider = {
                        val caret = globalCaret(blocks, focusBlockId, selection)
                        val block = "\n" + "─".repeat(26) + "\n"
                        val next = pageText.substring(0, caret) + block + pageText.substring(caret)
                        applyWhole(TextEdit(next, caret + block.length, caret + block.length))
                    },
                    onTable = { tableSheet = true },
                    onToggle = {
                        val caret = globalCaret(blocks, focusBlockId, selection)
                        applyWhole(
                            com.blife_os.bisto.core.Toggles
                                .toggleAction(pageText, caret, toggleTitle)
                        )
                    },
                    onIndent = {
                        val caret = globalCaret(blocks, focusBlockId, selection)
                        com.blife_os.bisto.core.Toggles.indent(pageText, caret)
                            ?.let { applyWhole(it) }
                    },
                    onOutdent = {
                        val caret = globalCaret(blocks, focusBlockId, selection)
                        com.blife_os.bisto.core.Toggles.outdent(pageText, caret)
                            ?.let { applyWhole(it) }
                    },
                    onBlock = {
                        val caret = globalCaret(blocks, focusBlockId, selection)
                        applyWhole(com.blife_os.bisto.core.Blocks.insertAt(pageText, caret))
                    },
                    onImage = {
                        val open = page
                        if (open != null && blocksReady) {
                            pendingImage = open.id to
                                globalCaret(blocks, focusBlockId, selection)
                            imagePicker.launch("image/*")
                        }
                    },
                    actions = bar,
                    compact = toolbarCompact,
                    iconSizeSp = toolbarIconSize.glyphSp,
                    activeActions = activeFormats.activeActions() +
                        listOfNotNull(toolbarPanel) +
                        if (focusedAlign != BlockAlign.START) {
                            setOf(EditorAction.ALIGN)
                        } else {
                            emptySet()
                        }
                )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(top = 10.dp)
        ) {
            if (!loaded) {
                Box(Modifier.fillMaxSize())
            } else {
                // Tags are editing UI; reading shows content only.
                if (!readingMood) Box(Modifier.padding(horizontal = pageMarginDp.dp)) {
                TagRow(
                    tags = tags,
                    onAdd = { tag -> onTagsChange(com.blife_os.bisto.core.Tags.add(tags, tag)) },
                    onRemove = { tag -> onTagsChange(com.blife_os.bisto.core.Tags.remove(tags, tag)) }
                )
                }
                // The margin frame: its own colour, independent of the page
                // colour inside it and the external ground behind it.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(
                            blifeColorOrNull(canvasLook.marginColor)
                                ?: Color.Transparent
                        )
                        .padding(horizontal = pageMarginDp.dp)
                ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .onSizeChanged { canvasWidthPx = it.width }
                        .then(canvasGestures)
                ) {
                    when (defaults.separator) {
                        PageSeparator.VERTICAL -> Box(
                            Modifier
                                .align(Alignment.CenterEnd)
                                .width(1.5.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outline)
                        )
                        PageSeparator.HORIZONTAL -> Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .height(1.5.dp)
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.outline)
                        )
                        PageSeparator.NONE -> Unit
                    }
                    // The page slide. Keyed by page id (reorder keeps the same page current
                    // and does not slide), direction from the index delta, so swipe, the
                    // selector, go-to-page and add/duplicate/delete all travel the same way.
                    // The outgoing page is its frozen snapshot — read-only, so it cannot be
                    // typed into mid-slide — and each page carries its own opaque ground, so
                    // the two never show through each other. A rapid second swipe retargets
                    // this animation to the newest page; the skipped page never flashes.
                    // The neighbour page during an interactive drag, drawn beside
                    // the current one so both are visible at once and stopping
                    // midway shows part of each. It is a frozen preview built from
                    // the neighbour's stored text (its blocks load for real only
                    // when the drag settles onto it); past the last page it is the
                    // blank fresh page a release would create.
                    if (dragOffsetPx != 0f && defaults.nav != PageNav.VERTICAL &&
                        canvasWidthPx > 0
                    ) {
                        val neighbourIndex = if (dragOffsetPx < 0f) {
                            displayedIndex + 1
                        } else {
                            displayedIndex - 1
                        }
                        val neighbour = pages.getOrNull(neighbourIndex)
                        val creating = dragOffsetPx < 0f && neighbour == null &&
                            displayedIndex == pages.lastIndex
                        if (neighbour != null || creating) {
                            val neighbourLook = PageDefaults.resolvePageLook(
                                defaults.look,
                                PageOverrides.fromDocument(documentInk, documentFontSp),
                                PageOverrides(
                                    paper = neighbour?.paper,
                                    background = neighbour?.background,
                                    ink = neighbour?.ink,
                                    fontSp = neighbour?.fontSp,
                                    font = neighbour?.font,
                                    marginColor = neighbour?.marginColor,
                                    backgroundImage = neighbour?.backgroundImage,
                                    alignment = neighbour?.alignment,
                                    lineSpacing = neighbour?.lineSpacing,
                                    headingScale = neighbour?.headingScale,
                                    accentColor = neighbour?.accentColor
                                )
                            )
                            val neighbourTextColor = Color(
                                TextInk.resolveValue(
                                    neighbourLook.ink,
                                    com.blife_os.bisto.core.BlifeColor
                                        .argb(neighbourLook.background) ?: ground
                                )
                            )
                            val neighbourLettering = when (neighbourLook.font) {
                                "serif" -> FontFamily.Serif
                                "mono" -> FontFamily.Monospace
                                else -> FontFamily.SansSerif
                            }
                            val neighbourBackground = com.blife_os.bisto.core.SheetTints
                                .parseHex(neighbourLook.background)
                                ?.let { Color(it) } ?: MaterialTheme.colorScheme.background
                            val neighbourBlocks = remember(neighbour?.id, neighbour?.text) {
                                val text = neighbour?.text.orEmpty()
                                val seeds = com.blife_os.bisto.core.BlockSplit.split(text)
                                if (seeds.isEmpty()) {
                                    listOf(
                                        NoteBlockEntity(
                                            id = "preview-empty",
                                            pageId = neighbour?.id ?: 0L,
                                            position = 0,
                                            kind = com.blife_os.bisto.core.BlockSplit
                                                .Kind.TEXT.name,
                                            content = ""
                                        )
                                    )
                                } else {
                                    seeds.mapIndexed { index, seed ->
                                        NoteBlockEntity(
                                            id = "preview-${neighbour?.id}-$index",
                                            pageId = neighbour?.id ?: 0L,
                                            position = index,
                                            kind = seed.kind.name,
                                            content = seed.content
                                        )
                                    }
                                }
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .offset {
                                        IntOffset(
                                            (dragOffsetPx + if (dragOffsetPx < 0f) {
                                                canvasWidthPx
                                            } else {
                                                -canvasWidthPx
                                            }).roundToInt(),
                                            0
                                        )
                                    }
                                    .background(neighbourBackground)
                            ) {
                                if (neighbourLook.backgroundImage != null) {
                                    UriImage(
                                        uri = neighbourLook.backgroundImage,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                PagePaper(
                                    style = PaperStyle.fromKey(neighbourLook.paper),
                                    colour = MaterialTheme.colorScheme.onSurface
                                        .copy(alpha = 0.12f)
                                )
                                BoxWithConstraints(Modifier.fillMaxSize()) {
                                    val neighbourHeight = maxHeight
                                    Box(
                                        Modifier.fillMaxSize().verticalScroll(
                                            rememberScrollState(
                                                neighbour?.let {
                                                    viewModel.scrollByPage[it.id]
                                                } ?: 0
                                            )
                                        )
                                    ) {
                                        Column(Modifier.heightIn(min = neighbourHeight)) {
                                            BlockPage(
                                                blocks = neighbourBlocks,
                                                colours = colours.copy(
                                                    text = neighbourTextColor,
                                                    accent = com.blife_os.bisto
                                                        .core.BlifeColor
                                                        .argb(neighbourLook.accentColor)
                                                        ?.let { Color(it) }
                                                        ?: colours.accent,
                                                    highlight = (
                                                        com.blife_os.bisto.core
                                                            .BlifeColor
                                                            .argb(
                                                                neighbourLook
                                                                    .accentColor
                                                            )?.let { Color(it) }
                                                            ?: colours.accent
                                                        ).copy(alpha = 0.30f)
                                                ),
                                                textColor = neighbourTextColor,
                                                fontSp = neighbourLook.fontSp,
                                                lettering = neighbourLettering,
                                                lineSpacing = PageDefaults
                                                    .resolveLineSpacing(
                                                        lineSpacing,
                                                        PageOverrides(
                                                            lineSpacing =
                                                                neighbour?.lineSpacing
                                                        )
                                                    ),
                                                headingScale =
                                                    neighbourLook.headingScale,
                                                defaultAlign = BlockAlign.entries
                                                    .firstOrNull {
                                                        it.name ==
                                                            neighbourLook.alignment
                                                    } ?: BlockAlign.START,
                                                onTextChange = { _, _, _ -> },
                                                onSelectionChange = { _, _ -> },
                                                onEnterAfter = {},
                                                onBackspaceInEmpty = {},
                                                onInsertBetween = {},
                                                readOnly = true
                                            )
                                            Spacer(Modifier.height(160.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    key(documentId) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
                    ) {
                    AnimatedContent(
                        targetState = PageKey(blocksPageId, displayedIndex),
                        contentKey = { it.id },
                        transitionSpec = {
                            val direction = PageTransition.direction(
                                initialState.index, targetState.index,
                                samePage = initialState.id == targetState.id
                            )
                            if (transitionMs == 0 || initialState.id == 0L ||
                                direction == PageTransitionDirection.NONE || suppressSlide
                            ) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else if (transitionStyle == TransitionStyle.FADE) {
                                fadeIn(tween(transitionMs)) togetherWith
                                    fadeOut(tween(transitionMs))
                            } else if (defaults.nav == PageNav.VERTICAL) {
                                slideInVertically(
                                    tween(transitionMs, easing = FastOutSlowInEasing)
                                ) { height -> PageTransition.enterFrom(direction) * height } togetherWith
                                    slideOutVertically(
                                        tween(transitionMs, easing = FastOutSlowInEasing)
                                    ) { height -> PageTransition.exitTo(direction) * height }
                            } else {
                                slideInHorizontally(
                                    tween(transitionMs, easing = FastOutSlowInEasing)
                                ) { width -> PageTransition.enterFrom(direction) * width } togetherWith
                                    slideOutHorizontally(
                                        tween(transitionMs, easing = FastOutSlowInEasing)
                                    ) { width -> PageTransition.exitTo(direction) * width }
                            } using SizeTransform(clip = true)
                        },
                        label = "pageTransition"
                    ) { shown ->
                      if (shown.id == blocksPageId && shown.id != 0L) {
                    Box(Modifier.fillMaxSize().background(canvasBackground)) {
                    if (canvasLook.backgroundImage != null) {
                        UriImage(
                            uri = canvasLook.backgroundImage,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    PagePaper(
                        style = PaperStyle.fromKey(canvasLook.paper),
                        colour = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    )
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                      val pageViewportHeight = maxHeight
                      Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                        Column(Modifier.heightIn(min = pageViewportHeight)) {
                            BlockPage(
                                blocks = blocks,
                                colours = canvasColours,
                                textColor = canvasTextColor,
                                fontSp = canvasLook.fontSp,
                                lettering = canvasLettering,
                                lineSpacing = canvasLineSpacing,
                                headingScale = canvasLook.headingScale,
                                defaultAlign = BlockAlign.entries
                                    .firstOrNull { it.name == canvasLook.alignment }
                                    ?: BlockAlign.START,
                                onTabKey = { shift ->
                                    if (readingMood) {
                                        false
                                    } else {
                                        val caret = globalCaret(
                                            blocks, focusBlockId, selection
                                        )
                                        val edit = com.blife_os.bisto.core.Toggles
                                            .shiftDepth(pageText, caret, if (shift) -1 else 1)
                                        if (edit != null) {
                                            applyWhole(edit)
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                },
                                onTextChange = { id, text, sel ->
                                    // Defence in depth: BlockPage cannot
                                    // emit edits while reading, and if it
                                    // ever did they would stop here —
                                    // no history, no autosave, no change.
                                    if (readingMood) return@BlockPage
                                    val open = displayedPage ?: return@BlockPage
                                    displayedHistory?.record(pageValue(), currentBlockData())
                                    focusBlockId = id
                                    selection = sel
                                    // A requested selection is one-shot: once the field
                                    // reports its own, the stale request must never be
                                    // re-applied to this or another block (caret jump).
                                    if (focusSelection != null && focusSelection != sel) {
                                        focusSelection = null
                                    }
                                    focusedIndex = blocks.indexOfFirst { it.id == id }.coerceAtLeast(0)
                                    viewModel.setBlockContent(open.id, id, text)
                                    rememberCaret()
                                },
                                onSelectionChange = { id, sel ->
                                    if (readingMood) return@BlockPage
                                    focusBlockId = id
                                    selection = sel
                                    if (focusSelection != null && focusSelection != sel) {
                                        focusSelection = null
                                    }
                                    focusedIndex = blocks.indexOfFirst { it.id == id }.coerceAtLeast(0)
                                    rememberCaret()
                                },
                                onEnterAfter = { index ->
                                    val open = displayedPage ?: return@BlockPage
                                    displayedHistory?.record(pageValue(), currentBlockData(), force = true)
                                    viewModel.insertBlock(open.id, index + 1, "\n\n") { made ->
                                        requestBlockFocus(made, TextRange.Zero)
                                    }
                                },
                                onBackspaceInEmpty = { index ->
                                    val open = displayedPage ?: return@BlockPage
                                    if (blocks.size <= 1) return@BlockPage
                                    displayedHistory?.record(pageValue(), currentBlockData(), force = true)
                                    val previous = blocks.getOrNull(index - 1)
                                    blocks.getOrNull(index)?.let { viewModel.deleteBlock(open.id, it.id) }
                                    if (previous != null) {
                                        requestBlockFocus(
                                            previous.id,
                                            TextRange(shownOf(previous).length)
                                        )
                                    }
                                },
                                onInsertBetween = { index ->
                                    val open = displayedPage ?: return@BlockPage
                                    displayedHistory?.record(pageValue(), currentBlockData(), force = true)
                                    viewModel.insertBlock(open.id, index, "\n\n") { made ->
                                        requestBlockFocus(made, TextRange.Zero)
                                    }
                                },
                                onBlockBounds = { reported ->
                                    if (reported != blockBounds) blockBounds = reported
                                },
                                focusBlockId = focusBlockId,
                                focusNonce = focusNonce,
                                focusSelection = focusSelection,
                                onFocusBlock = { index -> focusedIndex = index },
                                onImageResize = { index, wider ->
                                    val open = displayedPage ?: return@BlockPage
                                    val block = blocks.getOrNull(index) ?: return@BlockPage
                                    displayedHistory?.record(
                                        pageValue(), currentBlockData(),
                                        force = true
                                    )
                                    val meta = com.blife_os.bisto.core.ImageSize
                                        .parseMeta(block.data)
                                    viewModel.setBlockData(
                                        open.id, block.id,
                                        com.blife_os.bisto.core.ImageSize.encodeMeta(
                                            block.data,
                                            com.blife_os.bisto.core.ImageSize
                                                .step(meta.scale, wider),
                                            meta.align
                                        )
                                    )
                                },
                                onImageAlign = { index, align ->
                                    val open = displayedPage ?: return@BlockPage
                                    val block = blocks.getOrNull(index) ?: return@BlockPage
                                    displayedHistory?.record(
                                        pageValue(), currentBlockData(),
                                        force = true
                                    )
                                    val meta = com.blife_os.bisto.core.ImageSize
                                        .parseMeta(block.data)
                                    viewModel.setBlockData(
                                        open.id, block.id,
                                        com.blife_os.bisto.core.ImageSize.encodeMeta(
                                            block.data, meta.scale, align
                                        )
                                    )
                                },
                                onImageAlt = { index, alt ->
                                    val open = displayedPage ?: return@BlockPage
                                    val block = blocks.getOrNull(index) ?: return@BlockPage
                                    val lines = shownOf(block).split("\n").toMutableList()
                                    val first = lines.indexOfFirst { it.isNotBlank() }
                                    if (first >= 0) {
                                        lines[first] = com.blife_os.bisto.core.ImageMarkdown
                                            .withAlt(lines[first], alt)
                                        displayedHistory?.record(pageValue(), currentBlockData(), force = true)
                                        viewModel.setBlockContent(
                                            open.id, block.id,
                                            lines.joinToString("\n") + separatorOf(block)
                                        )
                                    }
                                },
                                onImageCrop = { index, crop ->
                                    val open = displayedPage ?: return@BlockPage
                                    val block = blocks.getOrNull(index)
                                        ?: return@BlockPage
                                    displayedHistory?.record(
                                        pageValue(), currentBlockData(),
                                        force = true
                                    )
                                    viewModel.setBlockData(
                                        open.id, block.id,
                                        com.blife_os.bisto.core.ImageCrop
                                            .encode(block.data, crop)
                                    )
                                },
                                onImageRelink = { index ->
                                    relinkIndex = index
                                    relinkPicker.launch("image/*")
                                },
                                onMessage = { res -> message = context.getString(res) },
                                mentionLabels = mentionLabels,
                                // No mention cards while reading (the
                                // inline @kind chip stays as content).
                                onMentionTap = if (readingMood) {
                                    null
                                } else {
                                    { ref -> onMentionCardTap(ref) }
                                },
                                onEscape = {
                                    when {
                                        readingMood -> {
                                            exitReading()
                                            true
                                        }
                                        activeTrigger != null -> {
                                            dismissedTrigger = triggerKey
                                            true
                                        }
                                        else -> false
                                    }
                                },
                                reading = readingMood,
                                tempHighlights = tempHighlights,
                                onReadingSelection = { id, sel ->
                                    readingSelection = id to sel
                                },
                                tempCellHighlights = tempCellHighlights,
                                onReadingCellTap = if (readingMood &&
                                    readingSettings.tempHighlightEnabled
                                ) {
                                    { id, row, column ->
                                        tempCellHighlights =
                                            com.blife_os.bisto.core
                                                .TempHighlights.toggleCell(
                                                    tempCellHighlights,
                                                    id, row, column,
                                                    readingSettings
                                                        .defaultHighlightColor
                                                )
                                    }
                                } else {
                                    null
                                },
                                onTableDataChange = { index, data ->
                                    val open = displayedPage ?: return@BlockPage
                                    blocks.getOrNull(index)?.let { block ->
                                        if (data != block.data) {
                                            displayedHistory?.record(
                                                pageValue(),
                                                currentBlockData(),
                                                force = true
                                            )
                                            viewModel.setBlockData(
                                                open.id, block.id, data
                                            )
                                        }
                                    }
                                },
                                onTableTextAndDataChange = { index, text, data ->
                                    // One structural change (row/column
                                    // plus spans/widths): one undo step.
                                    val open = displayedPage ?: return@BlockPage
                                    blocks.getOrNull(index)?.let { block ->
                                        displayedHistory?.record(
                                            pageValue(), currentBlockData(),
                                            force = true
                                        )
                                        viewModel.setBlockData(
                                            open.id, block.id, data
                                        )
                                        viewModel.setBlockContent(
                                            open.id, block.id, text
                                        )
                                    }
                                },
                                onTableTouch = { active -> tableTouchActive = active },
                                interactions = interactions,
                                pageScrolling = scroll.isScrollInProgress,
                                onObjectRemove = { index ->
                                    val open = displayedPage ?: return@BlockPage
                                    displayedHistory?.record(
                                        pageValue(), currentBlockData(),
                                        force = true
                                    )
                                    rememberDeletedObject(index)
                                    blocks.getOrNull(index)?.let {
                                        viewModel.deleteBlock(open.id, it.id)
                                    }
                                },
                                onImageMove = { index, up ->
                                    val open = displayedPage ?: return@BlockPage
                                    val to = if (up) index - 1 else index + 1
                                    if (to in blocks.indices) {
                                        displayedHistory?.record(pageValue(), currentBlockData(), force = true)
                                        viewModel.moveBlock(open.id, index, to)
                                    }
                                },
                                onImageRemove = { index ->
                                    val open = displayedPage ?: return@BlockPage
                                    displayedHistory?.record(pageValue(), currentBlockData(), force = true)
                                    rememberDeletedObject(index)
                                    blocks.getOrNull(index)?.let { viewModel.deleteBlock(open.id, it.id) }
                                }
                            )
                            // Scroll room below the last block, so it can be brought
                            // clear of the keyboard/toolbar. Taps in this blank space
                            // are handled by the canvas gesture observer + tap mapping.
                            Spacer(Modifier.height(160.dp))
                        }
                      }
                    }
                    }
                      } else {
                        // Outgoing (or not-yet-loaded) page: the frozen snapshot, read-only.
                        val snapshot = pageSnapshots[shown.id]
                        if (snapshot == null) {
                            Box(Modifier.fillMaxSize().background(canvasBackground))
                        } else {
                            Box(Modifier.fillMaxSize().background(snapshot.background)) {
                                if (snapshot.backgroundImage != null) {
                                    UriImage(
                                        uri = snapshot.backgroundImage,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                PagePaper(
                                    style = snapshot.paper,
                                    colour = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                )
                                BoxWithConstraints(Modifier.fillMaxSize()) {
                                    val frozenHeight = maxHeight
                                    Box(
                                        Modifier.fillMaxSize().verticalScroll(
                                            rememberScrollState(
                                                viewModel.scrollByPage[shown.id] ?: 0
                                            )
                                        )
                                    ) {
                                        Column(Modifier.heightIn(min = frozenHeight)) {
                                            BlockPage(
                                                blocks = snapshot.blocks,
                                                colours = snapshot.colours,
                                                textColor = snapshot.textColor,
                                                fontSp = snapshot.fontSp,
                                                lettering = snapshot.lettering,
                                                lineSpacing = snapshot.lineSpacing,
                                                headingScale = snapshot.headingScale,
                                                defaultAlign = snapshot.alignment,
                                                onTextChange = { _, _, _ -> },
                                                onSelectionChange = { _, _ -> },
                                                onEnterAfter = {},
                                                onBackspaceInEmpty = {},
                                                onInsertBetween = {},
                                                readOnly = true
                                            )
                                            Spacer(Modifier.height(160.dp))
                                        }
                                    }
                                }
                            }
                        }
                      }
                    }
                    }
                    }
                    // Overlay, not layout: saving state never moves the page.
                    if (!readingMood &&
                        (saveState != SaveState.SAVED ||
                            (page != null && page.id in heldBack))
                    ) {
                        Box(Modifier.align(Alignment.TopEnd)) {
                            SaveStateRow(
                                state = saveState,
                                heldBack = page != null && page.id in heldBack,
                                onRetry = { viewModel.retrySave() }
                            )
                        }
                    }
                    // Buttons page-moving mode: explicit previous/next,
                    // shown instead of swipe (never both at once).
                    if (!readingMood &&
                        pageMovingMode == PageMovingMode.BUTTONS
                    ) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { previousPage() },
                                enabled = displayedIndex > 0,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.surface
                                            .copy(alpha = 0.92f)
                                    )
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(
                                        R.string.action_prev
                                    )
                                )
                            }
                            IconButton(
                                onClick = { nextPage() },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.surface
                                            .copy(alpha = 0.92f)
                                    )
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = stringResource(
                                        R.string.action_next
                                    )
                                )
                            }
                        }
                    }
                }
                }
                if (overview) {
                    ModalBottomSheet(
                        onDismissRequest = { overview = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ) {
                        PageOverviewContent(
                            pages = pages,
                            currentIndex = pageIndex,
                            onOpen = { index -> goPage(index); overview = false },
                            onAddPage = {
                                rememberCaret()
                                overview = false
                                viewModel.addPage(documentId)
                            },
                            onRename = { pageId, title -> viewModel.renamePage(pageId, title) },
                            onDuplicate = { index -> viewModel.duplicatePage(documentId, index) },
                            onDelete = { index -> viewModel.deletePage(documentId, index) },
                            onDeleteMany = { ids -> viewModel.deletePages(documentId, ids) },
                            onMove = { from, to -> viewModel.movePage(documentId, from, to) },
                            onBulk = { ids, field, value, mode ->
                                viewModel.applyBulk(documentId, ids, field, value, mode)
                            },
                            hasCustomisation = { ids, field -> viewModel.hasCustomisation(ids, field) }
                        )
                    }
                }
                if (tableSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { tableSheet = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ) {
                        val sheetTableBlock = blocks.firstOrNull {
                            it.id == focusBlockId &&
                                it.kind == com.blife_os.bisto.core.BlockSplit
                                    .Kind.TABLE.name
                        } ?: blocks.firstOrNull {
                            it.kind == com.blife_os.bisto.core.BlockSplit
                                .Kind.TABLE.name
                        }
                        TableEditorContent(
                            text = pageText,
                            caret = globalCaret(blocks, focusBlockId, selection),
                            onEdit = { edit, _ -> applyWhole(edit) },
                            onDismiss = { tableSheet = false },
                            tableData = sheetTableBlock?.data.orEmpty(),
                            onTableData = { data ->
                                val open = page
                                if (open != null && sheetTableBlock != null) {
                                    viewModel.setBlockData(
                                        open.id, sheetTableBlock.id, data
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Full-screen settings over the still-composed editor: closing it returns to the
    // exact page, caret, selection and scroll, because the editor never left.
    if (settingsOpen) {
        NotesSettingsScreen(
            overrides = overrides,
            defaults = defaults,
            onOverride = { field, value ->
                page?.let { viewModel.setPageOverride(documentId, it.id, field, value) }
            },
            onResetPage = { page?.let { viewModel.resetPageOverrides(it.id) } },
            onDefaults = { block -> viewModel.updatePageDefaults(block) },
            onResetDefaults = { viewModel.resetDefaultPageLook() },
            swipeEnabled = swipeEnabled,
            onSwipeEnabled = { viewModel.setSwipeEnabled(it) },
            animationsEnabled = pageAnimations,
            onAnimationsEnabled = { viewModel.setPageAnimations(it) },
            historyEnabled = historySettings.enabled,
            onHistoryEnabled = { viewModel.setHistoryEnabled(it) },
            pageMarginDp = pageMarginDp,
            onPageMarginDp = { viewModel.setPageMarginDp(it) },
            lineSpacing = lineSpacing,
            onLineSpacing = { viewModel.setLineSpacing(it) },
            toolbarCompact = toolbarCompact,
            onToolbarCompact = { viewModel.setToolbarCompact(it) },
            bar = bar,
            onToggleBarAction = { action ->
                viewModel.setBar(EditorToolbarModel.toggle(bar, action))
            },
            palette = pageStyle.palette,
            onTogglePalette = { key ->
                viewModel.updatePage { current ->
                    when {
                        key in current.palette && current.palette.size <= 1 -> current
                        key in current.palette ->
                            current.copy(palette = current.palette - key)
                        else -> current.copy(palette = current.palette + key)
                    }
                }
            },
            ground = ground,
            documentInk = documentInk,
            documentFontSp = documentFontSp,
            onDocumentInkFont = onInkFontChange,
            coverUri = coverUri,
            icon = icon,
            onPickCover = if (onCoverIconChange != null) {
                { coverPicker.launch("image/*") }
            } else {
                null
            },
            onClearCover = if (onCoverIconChange != null) {
                { onCoverIconChange(null, icon) }
            } else {
                null
            },
            onIconChange = if (onCoverIconChange != null) {
                { newIcon -> onCoverIconChange(coverUri, newIcon) }
            } else {
                null
            },
            showMarkdown = showMarkdown,
            onExportPageMarkdown = { exportPageMarkdown() },
            onExportPagePdf = { exportPagePdf() },
            onExportDocumentMarkdown = {
                viewModel.flushNow()
                exportDialog = true
            },
            onExportDocumentPdf = { exportDocumentPdf() },
            onImportMarkdownFile = {
                markdownPicker.launch(arrayOf("text/*", "application/octet-stream"))
            },
            onImportMarkdownFolder = { importTreePicker.launch(null) },
            documentPageCount = pages.size,
            documentTextBytes = allPageTexts().sumOf { it.toByteArray().size.toLong() },
            onMessage = { message = it },
            extras = NotesSettingsExtras(
                pageMovingMode = pageMovingMode,
                onPageMovingMode = { viewModel.setPageMovingMode(it) },
                transitionStyle = transitionStyle,
                onTransitionStyle = { viewModel.setTransitionStyle(it) },
                transitionSpeed = transitionSpeed,
                onTransitionSpeed = { viewModel.setTransitionSpeed(it) },
                externalColor = externalColor,
                onExternalColor = { viewModel.setNotesExternalColor(it) },
                externalImage = externalImage,
                onExternalImage = { viewModel.setNotesExternalImage(it) },
                onPickExternalImage = {
                    pendingBgImage = "external"
                    bgImagePicker.launch("image/*")
                },
                onPickPageImage = {
                    pendingBgImage = "page"
                    bgImagePicker.launch("image/*")
                },
                onPickDefaultImage = {
                    pendingBgImage = "default"
                    bgImagePicker.launch("image/*")
                },
                topToolbarColor = topToolbarColor,
                onTopToolbarColor = { viewModel.setTopToolbarColor(it) },
                toolbarColor = toolbarColor,
                onToolbarColor = { viewModel.setToolbarColor(it) },
                toolbarIconSize = toolbarIconSize,
                onToolbarIconSize = { viewModel.setToolbarIconSize(it) },
                confirmDelete = confirmDelete,
                onConfirmDelete = { viewModel.setConfirmDelete(it) },
                pageTemplate = pageTemplate,
                onPageTemplate = { viewModel.setPageTemplate(it) },
                notesThemes = notesThemes,
                onNotesThemes = { viewModel.setNotesThemes(it) },
                themeCategories = themeCategories,
                onThemeCategories = { viewModel.setThemeCategories(it) },
                onApplyToDocument = { field, value ->
                    viewModel.applyFieldToDocument(field, value)
                },
                documentScopeChanged = documentScopeChanged,
                onCancelDocumentScope = { viewModel.cancelDocumentScope() },
                onCommitDocumentScope = { viewModel.commitDocumentScope() },
                onPickDocumentImage = {
                    pendingBgImage = "document"
                    bgImagePicker.launch("image/*")
                },
                savedLooks = savedLooks,
                currentLook = currentLook,
                onApplyLookToApp = { viewModel.setLook(it) },
                onSetBar = { viewModel.setBar(it) },
                onResetBar = { viewModel.resetBar() },
                onSetPalette = { keys ->
                    viewModel.updatePage { it.copy(palette = keys) }
                },
                onCoverIconChange = onCoverIconChange,
                onExportAllNotes = { exportAllNotesPicker.launch(null) },
                onBackupSettings = {
                    settingsBackupText = notesSettingsBackupText(
                        viewModel.notesSettingsSnapshot()
                    )
                    settingsBackupSaver.launch("blife-notes-settings.json")
                },
                onRestoreSettings = {
                    settingsRestorePicker.launch(
                        arrayOf("application/json", "text/*")
                    )
                },
                onExportThemes = {
                    themesExportText =
                        com.blife_os.bisto.core.NotesThemes
                            .encodeSaved(notesThemes, themeCategories)
                    themesExportSaver.launch("blife-notes-themes.json")
                },
                onImportThemes = {
                    themesImportPicker.launch(
                        arrayOf("application/json", "text/*")
                    )
                },
                onResetNotesSettings = { viewModel.resetNotesSettings() },
                editorAssist = editorAssist,
                onEditorAssist = { viewModel.setEditorAssist(it) },
                interactions = interactions,
                onInteractions = { viewModel.setInteractions(it) },
                readingMood = readingSettings,
                onReadingMood = { viewModel.setReadingMood(it) },
                smartColors = smartColors,
                onSmartColors = { viewModel.setSmartColors(it) },
                tableDefaultStyle = tableDefaultStyle,
                onTableDefaultStyle = { viewModel.setTableDefaultStyle(it) },
                storageCounts = { viewModel.notesStorageCounts() },
                documentColors = documentColors,
            ),
            onClose = { settingsOpen = false }
        )
    }
    }

    if (customInkPicking) {
        com.blife_os.bisto.ui.components.BlifeColorPickerDialog(
            title = stringResource(R.string.action_colour),
            initial = activeFormats.inkHex
                ?: activeFormats.ink?.let {
                    com.blife_os.bisto.core.BlifeColor.hex(
                        Contrast.adjust(it.argb, ground)
                    )
                },
            contrastGround = com.blife_os.bisto.core.BlifeColor.hex(pageGround),
            sampleColors = documentColors,
            onDismiss = { customInkPicking = false },
            onDone = { chosen ->
                customInkPicking = false
                chosen?.let { hex ->
                    applyFocused { text, start, end ->
                        if (start == end) {
                            NoteInkMarkup.paintCaretHex(text, start, hex)
                        } else {
                            NoteInkMarkup.paintHex(text, start, end, hex)
                                ?: TextEdit(text, start, end)
                        }
                    }
                }
            }
        )
    }

    pendingSettingsRestore?.let { values ->
        AlertDialog(
            onDismissRequest = { pendingSettingsRestore = null },
            title = { Text(stringResource(R.string.settings_settings_restore)) },
            text = { Text(stringResource(R.string.settings_settings_restore_body)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingSettingsRestore = null
                    viewModel.restoreNotesSettings(values)
                    message = context.getString(
                        R.string.settings_settings_restored
                    )
                }) { Text(stringResource(R.string.settings_settings_restore)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingSettingsRestore = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (exportDialog) {
        val exportPages = allPageTexts()
        val warnings = MarkdownFile.exportWarnings(title, exportPages)
        AlertDialog(
            onDismissRequest = { exportDialog = false },
            title = { Text(stringResource(R.string.export_md_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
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
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.export_md_single_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    exportDialog = false
                    exportTreePicker.launch(null)
                }) { Text(stringResource(R.string.export_md_folder)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        exportDialog = false
                        val exportTitle = title
                        scope.launch {
                            val labels = viewModel
                                .mentionLabelsFor(exportPages)
                            val colors = viewModel
                                .tableColorsForOpenDocument()
                            val merges = viewModel
                                .tableMergesForOpenDocument()
                            markdownText = MarkdownFile.export(
                                exportTitle, exportPages,
                                mentionLabel = { ref ->
                                    labels[ref.toString()]
                                },
                                tableColors = colors,
                                tableMerges = merges
                            )
                            val name = DocumentExport
                                .safeName(exportTitle.ifBlank { "Blife" })
                            markdownSaver.launch("$name.md")
                        }
                    }) { Text(stringResource(R.string.export_md_single)) }
                    TextButton(onClick = { exportDialog = false }) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            }
        )
    }

    if (importChoices.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { importChoices = emptyList() },
            title = { Text(stringResource(R.string.import_choose_file)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    importChoices.forEach { (entry, folderUri) ->
                        TextButton(
                            onClick = {
                                val treeUri = importTreeUri
                                importChoices = emptyList()
                                scope.launch {
                                    val text = withContext(Dispatchers.IO) {
                                        SafTree.readText(context, entry.documentUri)
                                    }
                                    if (text == null) {
                                        message = context.getString(R.string.import_failed)
                                    } else {
                                        showImportPreview(
                                            MarkdownFile.import(text), treeUri, folderUri
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = entry.name,
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { importChoices = emptyList() }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    importPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { importPreview = null },
            title = { Text(stringResource(R.string.import_preview)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = preview.document.title.ifBlank {
                            stringResource(R.string.notes_untitled)
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(
                            R.string.import_pages_count, preview.document.pages.size
                        )
                    )
                    Text(
                        stringResource(
                            R.string.import_images, preview.document.imageTargets.size
                        )
                    )
                    preview.document.warnings.forEach { warning ->
                        Text(
                            text = "• " + warning.substringAfter(": ", warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (preview.unresolved.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                R.string.import_image_unresolved,
                                preview.unresolved.joinToString(", ")
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    importPreview = null
                    scope.launch {
                        val pages = resolveImportedImages(context, preview)
                        viewModel.importAsNewDocument(
                            preview.document.title, documentGroupId, pages,
                            preview.document.tableColors,
                            preview.document.tableMerges
                        )
                        message = context.getString(R.string.import_done_new)
                    }
                }) { Text(stringResource(R.string.import_as_new)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        importPreview = null
                        scope.launch {
                            val pages = resolveImportedImages(context, preview)
                            viewModel.importPages(
                                documentId, pages,
                                preview.document.tableColors,
                                preview.document.tableMerges
                            )
                            message = context.getString(R.string.import_done_append)
                        }
                    }) { Text(stringResource(R.string.import_append)) }
                    TextButton(onClick = { importPreview = null }) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            }
        )
    }

    if (commandHelpOpen) {
        ModalBottomSheet(
            onDismissRequest = { commandHelpOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            CommandHelpContent()
        }
    }

    mentionPreviewRef?.let { ref ->
        ModalBottomSheet(
            onDismissRequest = { mentionPreviewRef = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            MentionPreviewContent(
                preview = mentionPreview,
                heightFraction = editorAssist.mentionPreviewFraction,
                onOpenOriginal = if (mentionPreview?.unavailable == false &&
                    (onOpenRelated != null || ref.kind == EntityKind.THEME)
                ) {
                    {
                        mentionPreviewRef = null
                        if (ref.kind == EntityKind.THEME) {
                            mentionThemesOpen = true
                        } else {
                            onOpenRelated?.invoke(ref)
                        }
                    }
                } else {
                    null
                }
            )
        }
    }

    if (mentionThemesOpen) {
        ThemesPopupDialog(
            themes = notesThemes,
            categories = themeCategories,
            onThemes = { viewModel.setNotesThemes(it) },
            onCategories = { viewModel.setThemeCategories(it) },
            currentTheme = { name, category ->
                com.blife_os.bisto.core.NotesTheme(
                    name = name,
                    category = category,
                    look = defaults.look,
                    externalColor = externalColor,
                    topToolbarColor = topToolbarColor,
                    toolbarColor = toolbarColor,
                    lineSpacing = lineSpacing
                )
            },
            onApply = { theme ->
                // Section scope, exactly as in section settings: this
                // section's defaults and colours only, page overrides
                // untouched.
                viewModel.updatePageDefaults { it.copy(look = theme.look) }
                viewModel.setNotesExternalColor(theme.externalColor)
                viewModel.setTopToolbarColor(theme.topToolbarColor)
                viewModel.setToolbarColor(theme.toolbarColor)
                viewModel.setLineSpacing(
                    com.blife_os.bisto.core.NotesSettings
                        .clampLineSpacing(theme.lineSpacing)
                )
                mentionThemesOpen = false
            },
            onExport = {
                themesExportText = com.blife_os.bisto.core.NotesThemes
                    .encodeSaved(notesThemes, themeCategories)
                themesExportSaver.launch("blife-notes-themes.json")
            },
            onImport = {
                themesImportPicker.launch(
                    arrayOf("application/json", "text/*")
                )
            },
            onDismiss = { mentionThemesOpen = false }
        )
    }

    linkEditing?.let { edit ->
        var label by remember(edit) { mutableStateOf(edit.label) }
        var url by remember(edit) { mutableStateOf(edit.target) }
        AlertDialog(
            onDismissRequest = { linkEditing = null },
            title = { Text(stringResource(R.string.editor_edit_link)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text(stringResource(R.string.editor_link_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text(stringResource(R.string.editor_link_url)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (url.isNotBlank() && DocumentLinks.normalise(url) == null) {
                        Text(
                            text = stringResource(R.string.editor_link_invalid),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val open = page
                        val block = blocks.firstOrNull { it.id == edit.blockId }
                        if (open != null && block != null) {
                            val shown = shownOf(block)
                            val replacement = "[" + label.trim().ifBlank { url.trim() } +
                                "](" + url.trim() + ")"
                            val next = shown.substring(0, edit.start) + replacement +
                                shown.substring(edit.end)
                            history?.record(pageValue(), currentBlockData(), force = true)
                            viewModel.setBlockContent(
                                open.id, block.id, next + separatorOf(block)
                            )
                            selection = TextRange(edit.start + replacement.length)
                            focusSelection = selection
                        }
                        linkEditing = null
                    },
                    enabled = DocumentLinks.normalise(url) != null
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { linkEditing = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (historySheet) {
        ModalBottomSheet(
            onDismissRequest = { historySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            HistorySheetContent(
                viewModel = viewModel,
                onMessage = { message = it },
                onClose = { historySheet = false }
            )
        }
    }

    if (relatedDialog && relatedRef != null) {
        AlertDialog(
            onDismissRequest = { relatedDialog = false },
            title = { Text(stringResource(R.string.idea_related)) },
            text = {
                RelatedItemsSection(
                    ref = relatedRef,
                    onOpen = onOpenRelated?.let { open ->
                        { ref -> relatedDialog = false; open(ref) }
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { relatedDialog = false }) {
                    Text(stringResource(R.string.common_done))
                }
            }
        )
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.common_delete)) },
            text = {
                Column {
                    Text(stringResource(deleteBodyRes))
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
                    confirmingDelete = false
                    onDelete()
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

/**
 * Reading Mood's only chrome: one bar the same height as the editing
 * top bar (so the page does not jump), holding the obvious way back to
 * editing and — only while the reader has text selected and temporary
 * highlighting is on — apply/remove for the session highlight. No title
 * field, no page selector, no gear, no overflow.
 */
@Composable
private fun ReadingTopBar(
    containerColor: Color?,
    highlightColor: String,
    showHighlightActions: Boolean,
    selectionHighlighted: Boolean,
    onApplyHighlight: () -> Unit,
    onRemoveHighlight: () -> Unit,
    onExit: () -> Unit
) {
    val contentColor = containerColor?.let {
        Color(
            Contrast.readable(it.toArgb().toLong() and 0xFFFFFFFFL)
        )
    } ?: MaterialTheme.colorScheme.onBackground
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                containerColor ?: MaterialTheme.colorScheme.surface
            )
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.displayCutout)
            )
            .height(44.dp)
            .padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onExit) {
            Icon(
                Icons.Filled.Edit,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = stringResource(R.string.reading_exit),
                color = contentColor,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.weight(1f))
        if (showHighlightActions) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(
                        blifeColorOrNull(highlightColor)
                            ?: MaterialTheme.colorScheme.surfaceVariant
                    )
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        CircleShape
                    )
            )
            TextButton(onClick = onApplyHighlight) {
                Text(
                    text = stringResource(R.string.reading_highlight_apply),
                    color = contentColor
                )
            }
            if (selectionHighlighted) {
                TextButton(onClick = onRemoveHighlight) {
                    Text(
                        text = stringResource(
                            R.string.reading_highlight_remove
                        ),
                        color = contentColor
                    )
                }
            }
        }
    }
}

/**
 * The page selector in the top bar: a bordered pill showing `current / total` with a dropdown
 * indicator, deliberately a separate control from the gear beside it. Tapping it opens the
 * page selector list (every page by number and title, Go to Page, add page, and per-page
 * rename/duplicate/move/delete); the pill itself always reads the actual current/total.
 */
@Composable
private fun PageSelector(current: Int, total: Int, onClick: () -> Unit) {
    val label = stringResource(R.string.a11y_page_selector, current, total)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$current / $total",
            style = MaterialTheme.typography.labelLarge,
            color = androidx.compose.material3.LocalContentColor.current
        )
        Text(
            text = " \u25BE",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Saving/saved/failed as an overlay pill in the canvas corner, never a layout row:
 * appearing or disappearing must not push the page, caret or scroll position around
 * while typing (the old in-column row did exactly that on every autosave).
 */
@Composable
private fun SaveStateRow(state: SaveState, heldBack: Boolean, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(8.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
            .padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = when {
                heldBack -> stringResource(R.string.editor_held_back)
                state == SaveState.SAVING -> stringResource(R.string.editor_saving)
                state == SaveState.FAILED -> stringResource(R.string.editor_save_failed)
                else -> stringResource(R.string.editor_saved)
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (state == SaveState.FAILED || heldBack) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        if (state == SaveState.FAILED) {
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.editor_retry))
            }
        }
    }
}

/** One choice in an expandable toolbar panel, drawn filled when it is the state in effect. */
@Composable
private fun PanelChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .semantics { this.selected = selected }
    ) {
        Text(
            text = label,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

/** Identity of the page on the canvas: its id, and where it sits for slide direction. */
private data class PageKey(val id: Long, val index: Int)

/** A page exactly as it was last live, drawn frozen while it slides out. */
private data class PageSnapshot(
    val blocks: List<NoteBlockEntity>,
    val colours: EditorColours,
    val textColor: Color,
    val fontSp: Float,
    val lettering: FontFamily,
    val background: Color,
    val paper: PaperStyle,
    val backgroundImage: String? = null,
    val alignment: BlockAlign = BlockAlign.START,
    val lineSpacing: Float = 1.5f,
    val headingScale: Float = 1.0f
)

private fun separatorOf(block: NoteBlockEntity): String = block.content.takeLastWhile { it == '\n' }

private fun shownOf(block: NoteBlockEntity): String =
    block.content.dropLast(separatorOf(block).length)

/** Caret offset in the joined page text, from the focused block + its shown selection. */
private fun globalCaret(
    blocks: List<NoteBlockEntity>,
    focusBlockId: String?,
    selection: TextRange
): Int {
    var running = 0
    for (block in blocks) {
        if (block.id == focusBlockId) {
            return running + selection.min.coerceIn(0, shownOf(block).length)
        }
        running += block.content.length
    }
    return running
}

/** Lands a page-text offset back into the block that now holds it. */
private fun restoreCaret(
    blocks: List<NoteBlockEntity>,
    offset: Int,
    onLanded: (String, TextRange) -> Unit
) {
    var running = 0
    for (block in blocks) {
        val end = running + block.content.length
        if (offset in running..end) {
            val local = (offset - running).coerceIn(0, shownOf(block).length)
            onLanded(block.id, TextRange(local))
            return
        }
        running = end
    }
    blocks.lastOrNull()?.let { last ->
        onLanded(last.id, TextRange(shownOf(last).length))
    }
}

/** A Markdown file read and ready: what it holds, and which of its images were found. */
private data class ImportPreview(
    val document: MarkdownFile.Document,
    val resolved: Map<String, android.net.Uri>,
    val unresolved: List<String>
)

/** The link being edited: its block and its exact span in the block's shown text. */
private data class LinkEdit(
    val blockId: String,
    val start: Int,
    val end: Int,
    val label: String,
    val target: String
)

private fun findLinkEdit(blockId: String, shown: String, offset: Int): LinkEdit? {
    val pattern = Regex("\\[([^\\]]*)]\\(([^)]*)\\)")
    for (match in pattern.findAll(shown)) {
        if (match.range.first > 0 && shown[match.range.first - 1] == '!') continue
        if (offset in match.range.first..match.range.last) {
            return LinkEdit(
                blockId, match.range.first, match.range.last + 1,
                match.groupValues[1], match.groupValues[2]
            )
        }
    }
    return null
}

/**
 * Copies the import's found images into the app and rewrites their paths to the copies.
 * Images that were not found keep their written path and description, exactly as previewed.
 */
private suspend fun resolveImportedImages(
    context: android.content.Context,
    preview: ImportPreview
): List<String> {
    if (preview.resolved.isEmpty()) return preview.document.pages
    val replacements = mutableMapOf<String, String>()
    withContext(Dispatchers.IO) {
        preview.resolved.forEach { (target, uri) ->
            val bytes = SafTree.readBytes(context, uri) ?: return@forEach
            val name = target.substringAfterLast('/').ifBlank { "image.png" }
            NoteImages.store(context, name, bytes)?.let { stored ->
                replacements[target] = stored
            }
        }
    }
    if (replacements.isEmpty()) return preview.document.pages
    return preview.document.pages.map { page ->
        var next = page
        replacements.forEach { (target, stored) ->
            next = next.replace("](" + target + ")", "](" + stored + ")")
        }
        next
    }
}

/**
 * A Notes-settings backup file: `{"format":"blife.notesSettings","values":{…}}`
 * with plain JSON values. Anything else is refused whole — a restore never
 * half-applies a file it does not recognise.
 */
internal fun parseNotesSettingsBackup(text: String): Map<String, Any?>? =
    runCatching {
        val root = org.json.JSONObject(text)
        if (root.optString("format") != "blife.notesSettings") return null
        val values = root.optJSONObject("values") ?: return null
        buildMap {
            // Version 2 files know the separate Notes/Ideas stores; the
            // marker tells restore not to fold shared keys into Ideas.
            if (root.optInt("version", 1) >= 2) put("_section_split", true)
            val keys = values.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                when (val value = values.get(key)) {
                    is String, is Boolean, is Int, is Long -> put(key, value)
                    is Double -> put(
                        key,
                        if (value % 1.0 == 0.0) value.toLong() else value.toFloat()
                    )
                    else -> Unit
                }
            }
        }
    }.getOrNull()

internal fun notesSettingsBackupText(values: Map<String, Any?>): String {
    val json = org.json.JSONObject()
    json.put("format", "blife.notesSettings")
    // Version 2: values may carry the separate Ideas section keys; older
    // builds ignore the field, newer restores use it to skip the fold.
    json.put("version", 2)
    val body = org.json.JSONObject()
    values.forEach { (key, value) -> if (value != null) body.put(key, value) }
    json.put("values", body)
    return json.toString(2)
}
