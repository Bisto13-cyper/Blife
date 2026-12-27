package com.blife_os.bisto.ui.notes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Delimiters
import com.blife_os.bisto.core.EntityRef
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.ListStyle
import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.NoteInkMarkup
import com.blife_os.bisto.core.ImageAlign
import com.blife_os.bisto.core.MarkdownFile
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PageNav
import com.blife_os.bisto.core.PageOrder
import com.blife_os.bisto.core.PageOverrides
import com.blife_os.bisto.core.PageSeparator
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.RichText
import com.blife_os.bisto.core.TextEdit
import com.blife_os.bisto.core.TextInk
import com.blife_os.bisto.data.entity.NoteBlockEntity
import com.blife_os.bisto.ui.components.InkPaletteRow
import com.blife_os.bisto.ui.components.NoteTopBar
import com.blife_os.bisto.ui.components.RelatedItemsSection
import com.blife_os.bisto.ui.components.PageStyleDialog
import com.blife_os.bisto.ui.components.TagRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    onOpenRelated: ((EntityRef) -> Unit)? = null
) {
    val pageStyle by viewModel.pageStyle.collectAsStateWithLifecycle()
    val bar by viewModel.bar.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val blocks by viewModel.blocks.collectAsStateWithLifecycle()
    val pageIndex by viewModel.pageIndex.collectAsStateWithLifecycle()
    val defaults by viewModel.pageDefaults.collectAsStateWithLifecycle()
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()
    val heldBack by viewModel.heldBack.collectAsStateWithLifecycle()
    val swipeEnabled by viewModel.swipeEnabled.collectAsStateWithLifecycle()

    val page = pages.getOrNull(pageIndex)
    val pageText = remember(blocks) { blocks.joinToString("") { it.content } }
    val history = page?.let { viewModel.historyFor(it.id, pageText) }

    var lastPageCreatedAt by remember { mutableStateOf(0L) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var styling by remember { mutableStateOf(false) }
    var pageSettings by remember { mutableStateOf(false) }
    var overview by remember { mutableStateOf(false) }
    var tableSheet by remember { mutableStateOf(false) }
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
    LaunchedEffect(pages.size) {
        if (savedPageIndex in pages.indices && savedPageIndex != pageIndex) {
            viewModel.goToPage(savedPageIndex)
        }
    }
    LaunchedEffect(pageIndex) { savedPageIndex = pageIndex }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toggleTitle = stringResource(R.string.toggle_default_title)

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

    // ---------- export / import / image / attachment pickers ----------

    fun allPageTexts(): List<String> = pages.mapIndexed { index, p ->
        if (index == pageIndex) pageText else p.text
    }

    fun insertBlockHere(content: String) {
        val open = page ?: return
        val focused = blocks.getOrNull(focusedIndex)
        history?.record(
            TextFieldValue(pageText, TextRange(globalCaret(blocks, focusBlockId, selection))),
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
                val outcome = withContext(Dispatchers.IO) {
                    val root = TreeFolder(context, uri, SafTree.rootDocumentUri(uri))
                    DocumentExport.exportDocument(context, root, exportTitle, exportPages)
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

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null && page != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) { NoteImages.copyInto(context, uri) }
                if (copied != null) {
                    insertBlockHere(com.blife_os.bisto.core.Images.block(copied, ""))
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
                val copied = withContext(Dispatchers.IO) { NoteAttachments.copyInto(context, uri) }
                if (copied != null) {
                    insertBlockHere("[" + copied.second + "](" + copied.first + ")\n\n")
                } else {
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

    // ---------- look resolution: page override > document > global defaults ----------
    // The legacy per-tab look was folded into the defaults once (Preferences migration);
    // only its ink palette still lives on the tab style.

    val overrides = PageOverrides(
        paper = page?.paper, background = page?.background, ink = page?.ink,
        fontSp = page?.fontSp, font = page?.font
    )
    val look = PageDefaults.resolvePageLook(
        defaults.look,
        PageOverrides.fromDocument(documentInk, documentFontSp),
        overrides
    )
    val ground = MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL
    val textColor = Color(TextInk.fromKey(look.ink).resolve(ground))
    val lettering = when (look.font) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }
    val palette = pageStyle.palette.mapNotNull { key -> NoteInk.entries.firstOrNull { it.key == key } }
    val colours = EditorColours(
        text = textColor,
        muted = MaterialTheme.colorScheme.onSurfaceVariant,
        accent = MaterialTheme.colorScheme.primary,
        highlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
        code = MaterialTheme.colorScheme.surfaceVariant,
        ground = ground
    )

    // ---------- editing operations, all against blocks ----------

    fun pageValue(): TextFieldValue =
        TextFieldValue(pageText, TextRange(globalCaret(blocks, focusBlockId, selection)))

    fun focusedBlock(): NoteBlockEntity? =
        blocks.firstOrNull { it.id == focusBlockId } ?: blocks.firstOrNull { shownOf(it).isNotEmpty() }
            ?: blocks.firstOrNull()

    /** Toolbar edit inside the focused block, on its real selection. */
    fun applyFocused(transform: (String, Int, Int) -> TextEdit) {
        val open = page ?: return
        val block = focusedBlock() ?: return
        if (block.kind == com.blife_os.bisto.core.BlockSplit.Kind.IMAGE.name) return
        val shown = shownOf(block)
        val sel = if (block.id == focusBlockId) selection else TextRange(shown.length)
        val edit = transform(shown, sel.min.coerceIn(0, shown.length), sel.max.coerceIn(0, shown.length))
        history?.record(pageValue(), force = true)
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

    /** Whole-page transform (table, toggle, divider): identity-preserving rewrite. */
    fun applyWhole(edit: TextEdit) {
        val open = page ?: return
        history?.record(pageValue(), force = true)
        viewModel.rewriteBlocks(open.id, edit.text) { made ->
            restoreCaret(made, edit.selectionStart) { id, sel ->
                focusBlockId = id
                selection = sel
                focusSelection = sel
            }
        }
    }

    fun undo() {
        val open = page ?: return
        val back = history?.undo(pageValue()) ?: return
        viewModel.rewriteBlocks(open.id, back.text) { made ->
            restoreCaret(made, back.selection.start) { id, sel ->
                focusBlockId = id
                selection = sel
                focusSelection = sel
            }
        }
    }

    fun redo() {
        val open = page ?: return
        val forward = history?.redo(pageValue()) ?: return
        viewModel.rewriteBlocks(open.id, forward.text) { made ->
            restoreCaret(made, forward.selection.start) { id, sel ->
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
    val caretLink: String? = if (caretBlock != null && selection.min == selection.max) {
        RichText.linkAt(shownOf(caretBlock), selection.min)
    } else {
        null
    }

    val scroll = remember(page?.id) {
        ScrollState(page?.let { viewModel.scrollByPage[it.id] } ?: 0)
    }
    LaunchedEffect(scroll, page?.id) {
        val open = page ?: return@LaunchedEffect
        snapshotFlow { scroll.value }.collect { viewModel.scrollByPage[open.id] = it }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            NoteTopBar(
                title = title,
                placeholder = stringResource(placeholderRes),
                onTitleChange = onTitleChange,
                onBack = { leave() }
            ) {
                extraTopActions()
                Box {
                    IconButton(onClick = { menu = true }) {
                        Text(
                            text = "⋮",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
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
                                viewModel.flushNow()
                                // Every page goes into the PDF, images included.
                                val exportTitle = title
                                val exportPages = allPageTexts()
                                scope.launch {
                                    pdfBytes = withContext(Dispatchers.IO) {
                                        NotePdf.build(context, exportTitle, exportPages)
                                    }
                                    val name = DocumentExport.safeName(
                                        exportTitle.ifBlank { "Blife" }
                                    )
                                    pdfSaver.launch("$name.pdf")
                                }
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
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.page_settings_this_page)) },
                            onClick = {
                                menu = false
                                pageSettings = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Aa  " + stringResource(R.string.a11y_editor_style)) },
                            onClick = {
                                menu = false
                                styling = true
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
                                confirmingDelete = true
                                scope.launch {
                                    deleteHistoryCount =
                                        viewModel.historyCountFor(listOf(documentId))
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(start = 18.dp, end = 18.dp, top = 10.dp)
        ) {
            if (!loaded) {
                Box(Modifier.fillMaxSize())
            } else {
                TagRow(
                    tags = tags,
                    onAdd = { tag -> onTagsChange(com.blife_os.bisto.core.Tags.add(tags, tag)) },
                    onRemove = { tag -> onTagsChange(com.blife_os.bisto.core.Tags.remove(tags, tag)) }
                )
                if (saveState != SaveState.SAVED || (page != null && page.id in heldBack)) {
                    SaveStateRow(
                        state = saveState,
                        heldBack = page != null && page.id in heldBack,
                        onRetry = { viewModel.retrySave() }
                    )
                }
                val pageBackground = com.blife_os.bisto.core.SheetTints.parseHex(look.background)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(pageBackground?.let { Color(it) } ?: Color.Transparent)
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
                    PagePaper(
                        style = PaperStyle.fromKey(look.paper),
                        colour = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    )
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                      val pageViewportHeight = maxHeight
                      Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                        Column(Modifier.heightIn(min = pageViewportHeight)) {
                            BlockPage(
                                blocks = blocks,
                                colours = colours,
                                textColor = textColor,
                                fontSp = look.fontSp,
                                lettering = lettering,
                                onTextChange = { id, text, sel ->
                                    val open = page ?: return@BlockPage
                                    history?.record(pageValue())
                                    focusBlockId = id
                                    selection = sel
                                    focusedIndex = blocks.indexOfFirst { it.id == id }.coerceAtLeast(0)
                                    viewModel.setBlockContent(open.id, id, text)
                                    rememberCaret()
                                },
                                onSelectionChange = { id, sel ->
                                    focusBlockId = id
                                    selection = sel
                                    focusedIndex = blocks.indexOfFirst { it.id == id }.coerceAtLeast(0)
                                    rememberCaret()
                                },
                                onEnterAfter = { index ->
                                    val open = page ?: return@BlockPage
                                    history?.record(pageValue(), force = true)
                                    viewModel.insertBlock(open.id, index + 1, "\n\n") { made ->
                                        focusBlockId = made
                                        selection = TextRange.Zero
                                        focusSelection = TextRange.Zero
                                    }
                                },
                                onBackspaceInEmpty = { index ->
                                    val open = page ?: return@BlockPage
                                    if (blocks.size <= 1) return@BlockPage
                                    history?.record(pageValue(), force = true)
                                    val previous = blocks.getOrNull(index - 1)
                                    blocks.getOrNull(index)?.let { viewModel.deleteBlock(open.id, it.id) }
                                    if (previous != null) {
                                        focusBlockId = previous.id
                                        val end = shownOf(previous).length
                                        selection = TextRange(end)
                                        focusSelection = TextRange(end)
                                    }
                                },
                                onInsertBetween = { index ->
                                    val open = page ?: return@BlockPage
                                    history?.record(pageValue(), force = true)
                                    viewModel.insertBlock(open.id, index, "\n\n") { made ->
                                        focusBlockId = made
                                        selection = TextRange.Zero
                                        focusSelection = TextRange.Zero
                                    }
                                },
                                focusBlockId = focusBlockId,
                                focusNonce = focusNonce,
                                focusSelection = focusSelection,
                                onFocusBlock = { index -> focusedIndex = index },
                                onImageResize = { index, wider ->
                                    val open = page ?: return@BlockPage
                                    val block = blocks.getOrNull(index) ?: return@BlockPage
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
                                    val open = page ?: return@BlockPage
                                    val block = blocks.getOrNull(index) ?: return@BlockPage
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
                                    val open = page ?: return@BlockPage
                                    val block = blocks.getOrNull(index) ?: return@BlockPage
                                    val lines = shownOf(block).split("\n").toMutableList()
                                    val first = lines.indexOfFirst { it.isNotBlank() }
                                    if (first >= 0) {
                                        lines[first] = com.blife_os.bisto.core.ImageMarkdown
                                            .withAlt(lines[first], alt)
                                        history?.record(pageValue(), force = true)
                                        viewModel.setBlockContent(
                                            open.id, block.id,
                                            lines.joinToString("\n") + separatorOf(block)
                                        )
                                    }
                                },
                                onImageRelink = { index ->
                                    relinkIndex = index
                                    relinkPicker.launch("image/*")
                                },
                                onMessage = { res -> message = context.getString(res) },
                                onImageMove = { index, up ->
                                    val open = page ?: return@BlockPage
                                    val to = if (up) index - 1 else index + 1
                                    if (to in blocks.indices) {
                                        history?.record(pageValue(), force = true)
                                        viewModel.moveBlock(open.id, index, to)
                                    }
                                },
                                onImageRemove = { index ->
                                    val open = page ?: return@BlockPage
                                    history?.record(pageValue(), force = true)
                                    blocks.getOrNull(index)?.let { viewModel.deleteBlock(open.id, it.id) }
                                }
                            )
                            // Tapping under the last block writes there: focus it if it is
                            // empty, otherwise start a fresh block after it.
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 200.dp)
                                    .height(pageViewportHeight)
                                    .clickable {
                                        focusNonce++
                                        val open = page ?: return@clickable
                                        val last = blocks.lastOrNull()
                                        if (last == null || shownOf(last).isBlank()) {
                                            if (last != null) {
                                                focusBlockId = last.id
                                                selection = TextRange(shownOf(last).length)
                                                focusSelection = selection
                                            }
                                        } else {
                                            history?.record(pageValue(), force = true)
                                            viewModel.insertBlock(open.id, blocks.size, "\n\n") { made ->
                                                focusBlockId = made
                                                selection = TextRange.Zero
                                                focusSelection = TextRange.Zero
                                            }
                                        }
                                    }
                            )
                        }
                      }
                    }
                    // Full-page swipe turns the page; inert while text is selected.
                    PageFullSwipe(
                        vertical = defaults.nav == PageNav.VERTICAL,
                        enabled = swipeEnabled && selection.min == selection.max,
                        atTop = scroll.value == 0,
                        atBottom = scroll.value >= scroll.maxValue,
                        onPrevious = { previousPage() },
                        onNext = { nextPage() },
                        modifier = Modifier.fillMaxSize()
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
                        TextButton(onClick = {
                            val block = caretBlock
                            if (block != null) {
                                linkEditing = findLinkEdit(block.id, shownOf(block), selection.min)
                            }
                        }) { Text(stringResource(R.string.editor_edit_link)) }
                    }
                }
                AnimatedVisibility(visible = selection.min != selection.max) {
                    InkPaletteRow(
                        inks = palette,
                        ground = ground,
                        onPick = { ink ->
                            applyFocused { text, start, end ->
                                NoteInkMarkup.paint(text, start, end, ink)
                                    ?: TextEdit(text, start, end)
                            }
                        }
                    )
                }
                EditorToolbar(
                    canUndo = history?.canUndo == true,
                    canRedo = history?.canRedo == true,
                    onUndo = { undo() },
                    onRedo = { redo() },
                    onColour = { pageSettings = true },
                    onHeading = { applyFocused { t, s, e -> RichText.cycleHeading(t, s, e) } },
                    onBullet = { applyFocused { t, s, e -> ListFormat.apply(t, s, e, ListStyle.DOT) } },
                    onNumber = { applyFocused { t, s, e -> ListFormat.apply(t, s, e, ListStyle.NUMBER) } },
                    onCheck = { applyFocused { t, s, _ -> RichText.toggleCheck(t, s) } },
                    onQuote = { applyFocused { t, s, e -> RichText.togglePrefix(t, s, e, "> ") } },
                    onCode = { applyFocused(wrapOrPair("`")) },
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
                    onLink = { applyFocused { t, s, e -> RichText.insertLink(t, s, e) } },
                    onDivider = {
                        val caret = globalCaret(blocks, focusBlockId, selection)
                        val block = "\n" + "─".repeat(26) + "\n"
                        val next = pageText.substring(0, caret) + block + pageText.substring(caret)
                        applyWhole(TextEdit(next, caret + block.length, caret + block.length))
                    },
                    onTable = { tableSheet = true },
                    onToggle = {
                        val caret = globalCaret(blocks, focusBlockId, selection)
                        val existing = com.blife_os.bisto.core.Toggles.blockAt(pageText, caret)
                        if (existing != null) {
                            com.blife_os.bisto.core.Toggles
                                .setCollapsed(pageText, existing.startLine, !existing.collapsed)
                                ?.let { applyWhole(it) }
                        } else {
                            applyWhole(com.blife_os.bisto.core.Toggles.insert(pageText, caret, toggleTitle))
                        }
                    },
                    onBlock = {
                        val caret = globalCaret(blocks, focusBlockId, selection)
                        applyWhole(com.blife_os.bisto.core.Blocks.insertAt(pageText, caret))
                    },
                    onImage = { imagePicker.launch("image/*") },
                    pageLabel = PageOrder.label(pageIndex, pages.size),
                    onPrevPage = { previousPage() },
                    onNextPage = { nextPage() },
                    onAddPage = {
                        rememberCaret()
                        viewModel.addPage(documentId)
                    },
                    actions = bar,
                    onStyle = { styling = true }
                )
                if (overview) {
                    ModalBottomSheet(
                        onDismissRequest = { overview = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ) {
                        PageOverviewContent(
                            pages = pages,
                            currentIndex = pageIndex,
                            onOpen = { index -> goPage(index); overview = false },
                            onDuplicate = { index -> viewModel.duplicatePage(documentId, index) },
                            onDelete = { index -> viewModel.deletePage(documentId, index) },
                            onMove = { from, to -> viewModel.movePage(documentId, from, to) },
                            onBulk = { ids, field, value, mode ->
                                viewModel.applyBulk(documentId, ids, field, value, mode)
                            },
                            hasCustomisation = { ids, field -> viewModel.hasCustomisation(ids, field) }
                        )
                    }
                }
                if (pageSettings) {
                    ModalBottomSheet(
                        onDismissRequest = { pageSettings = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ) {
                        PageSettingsContent(
                            overrides = overrides,
                            defaults = defaults,
                            onOverride = { field, value ->
                                page?.let { viewModel.setPageOverride(documentId, it.id, field, value) }
                            },
                            onDefaults = { block -> viewModel.updatePageDefaults(block) },
                            swipeEnabled = swipeEnabled,
                            onSwipeEnabled = { viewModel.setSwipeEnabled(it) },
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
                            }
                        )
                    }
                }
                if (tableSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { tableSheet = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ) {
                        TableEditorContent(
                            text = pageText,
                            caret = globalCaret(blocks, focusBlockId, selection),
                            onEdit = { edit, _ -> applyWhole(edit) },
                            onDismiss = { tableSheet = false }
                        )
                    }
                }
                PageSwipeStrip(
                    pageIndex = pageIndex,
                    pageCount = pages.size,
                    vertical = defaults.nav == PageNav.VERTICAL,
                    swipeEnabled = swipeEnabled,
                    onPage = { index -> goPage(index) },
                    onOverview = { overview = true },
                    onDuplicate = { viewModel.duplicatePage(documentId, pageIndex) },
                    onDelete = { viewModel.deletePage(documentId, pageIndex) },
                    onMoveBack = { viewModel.movePage(documentId, pageIndex, pageIndex - 1) },
                    onMoveForward = { viewModel.movePage(documentId, pageIndex, pageIndex + 1) },
                    onAddPage = {
                        val now = System.currentTimeMillis()
                        val swipe = PageOrder.swipe(
                            count = pages.size, index = pageIndex, forward = true,
                            now = now, lastCreatedAt = lastPageCreatedAt
                        )
                        if (swipe != null && swipe.createPage) {
                            lastPageCreatedAt = now
                            rememberCaret()
                            viewModel.addPage(documentId)
                        }
                    }
                )
            }
        }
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
                        markdownText = MarkdownFile.export(title, exportPages)
                        val name = DocumentExport.safeName(title.ifBlank { "Blife" })
                        markdownSaver.launch("$name.md")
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
                            preview.document.title, documentGroupId, pages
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
                            viewModel.importPages(documentId, pages)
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
                            history?.record(pageValue(), force = true)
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

    if (styling) {
        PageStyleDialog(
            title = stringResource(R.string.note_style_title),
            ink = look.ink,
            fontSp = look.fontSp,
            ground = ground,
            onInk = { key -> onInkFontChange(key, documentFontSp) },
            onFont = { size -> onInkFontChange(documentInk, size) },
            onDismiss = { styling = false },
            paper = look.paper,
            onPaper = { key -> page?.let { viewModel.setPageOverride(documentId, it.id, com.blife_os.bisto.core.PageField.PAPER, key) } },
            lettering = look.font,
            onLettering = { key -> page?.let { viewModel.setPageOverride(documentId, it.id, com.blife_os.bisto.core.PageField.FONT, key) } },
            onFollowDefault = {
                onInkFontChange("", 0f)
                styling = false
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

@Composable
private fun SaveStateRow(state: SaveState, heldBack: Boolean, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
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
            },
            modifier = Modifier.weight(1f)
        )
        if (state == SaveState.FAILED) {
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.editor_retry))
            }
        }
    }
}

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
