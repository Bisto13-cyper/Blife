package com.blife_os.bisto.ui.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.ListStyle
import com.blife_os.bisto.core.RichText
import com.blife_os.bisto.core.TextEdit
import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.NoteInkMarkup
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.TextInk
import com.blife_os.bisto.ui.components.InkPaletteRow
import com.blife_os.bisto.ui.components.NoteTopBar
import com.blife_os.bisto.ui.components.PageStyleDialog
import com.blife_os.bisto.ui.notes.PagePaper
import com.blife_os.bisto.ui.components.rememberTextHistory

/**
 * A note is the whole screen: its title lives in the top bar next to the way out, and the body
 * fills the page. There is no toolbar, because the formatting happens while he types: "1.", "I.",
 * "•", "°" and "٭" become list items on their own, and "---" draws a line.
 *
 * Two things are always within reach at the bottom: undo and redo, and the colour list, which
 * appears the moment words are selected.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    noteId: Long,
    onBack: () -> Unit,
    viewModel: NotesTabViewModel = viewModel()
) {
    val note by viewModel.editing.collectAsStateWithLifecycle()
    val pageStyle by viewModel.pageStyle.collectAsStateWithLifecycle()
    val bar by viewModel.bar.collectAsStateWithLifecycle()
    val pages by viewModel.pages.collectAsStateWithLifecycle()
    val blocks by viewModel.blocks.collectAsStateWithLifecycle()
    val pageIndex by viewModel.pageIndex.collectAsStateWithLifecycle()
    val defaults by viewModel.pageDefaults.collectAsStateWithLifecycle()
    var lastPageCreatedAt by remember { mutableStateOf(0L) }
    var body by remember { mutableStateOf(TextFieldValue("")) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var styling by remember { mutableStateOf(false) }
    var pageSettings by remember { mutableStateOf(false) }
    var overview by remember { mutableStateOf(false) }
    var tableSheet by remember { mutableStateOf(false) }
    var focusBlockId by remember { mutableStateOf<String?>(null) }
    var focusedBlock by remember { mutableStateOf(0) }
    var pendingCaret by remember { mutableStateOf<Int?>(null) }
    var loaded by remember { mutableStateOf(false) }
    val history = rememberTextHistory()
    val toggleTitle = stringResource(R.string.toggle_default_title)
    val scroll = rememberScrollState()
    val editorFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val exportContext = androidx.compose.ui.platform.LocalContext.current
    var pdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    val markdownScope = androidx.compose.runtime.rememberCoroutineScope()
    var markdownText by remember { mutableStateOf<String?>(null) }
    val markdownSaver = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val text = markdownText
        if (uri != null && text != null) {
            runCatching {
                exportContext.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(text.toByteArray())
                }
            }
        }
        markdownText = null
    }
    val markdownPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            markdownScope.launch {
                val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        exportContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (text != null) {
                    val document = com.blife_os.bisto.core.MarkdownFile.import(text)
                    viewModel.importPages(noteId, document.pages)
                }
            }
        }
    }
    val imageScope = androidx.compose.runtime.rememberCoroutineScope()
    val imagePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        val open = pages.getOrNull(pageIndex)
        if (uri != null && open != null) {
            imageScope.launch {
                val copied = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.blife_os.bisto.ui.notes.NoteImages.copyInto(exportContext, uri)
                }
                if (copied != null) {
                    viewModel.insertBlock(
                        open.id,
                        (focusedBlock + 1).coerceAtLeast(0),
                        com.blife_os.bisto.core.Images.block(copied, "")
                    ) { made -> focusBlockId = made }
                }
            }
        }
    }
    val pdfSaver = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pdfBytes
        if (uri != null && bytes != null) {
            runCatching {
                exportContext.contentResolver.openOutputStream(uri)?.use { stream -> stream.write(bytes) }
            }
        }
        pdfBytes = null
    }
    // The ground the page is drawn on. Text colours are measured against this, not against a guess.
    val ground = MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL
    val current = note

    LaunchedEffect(noteId) {
        viewModel.load(noteId)
        viewModel.loadPages(noteId)
    }
    val page = pages.getOrNull(pageIndex)
    LaunchedEffect(current?.id, page?.id) {
        if (current == null) return@LaunchedEffect
        val text = page?.text ?: return@LaunchedEffect
        if (loaded && body.text == text) return@LaunchedEffect
        body = TextFieldValue(text, TextRange(text.length))
        history.start(text)
        viewModel.loadBlocks(page.id, text)
        loaded = true
    }

    // Writing is local state. The row is written once, half a second after the last keystroke,
    // instead of on every letter: that is what made typing feel heavy.
    LaunchedEffect(body.text, loaded, page?.id) {
        val openPage = page ?: return@LaunchedEffect
        if (!loaded) return@LaunchedEffect
        kotlinx.coroutines.delay(500)
        if (body.text != openPage.text) viewModel.setPageText(noteId, openPage.id, body.text)
    }

    val overrides = com.blife_os.bisto.core.PageOverrides(
        paper = page?.paper,
        background = page?.background,
        ink = page?.ink,
        fontSp = page?.fontSp,
        font = page?.font
    )
    val look = com.blife_os.bisto.core.PageDefaults.resolve(
        defaults.look.copy(
            paper = if (current?.ink.isNullOrEmpty()) defaults.look.paper else defaults.look.paper,
            ink = if (pageStyle.ink.isNotEmpty()) pageStyle.ink else defaults.look.ink,
            fontSp = pageStyle.fontSp.takeIf { it > 0f } ?: defaults.look.fontSp,
            font = pageStyle.font
        ),
        overrides
    )
    val inkKey = look.ink
    val textColor = Color(TextInk.fromKey(inkKey).resolve(ground))
    val fontSp = look.fontSp
    val lettering = when (look.font) {
        "serif" -> androidx.compose.ui.text.font.FontFamily.Serif
        "mono" -> androidx.compose.ui.text.font.FontFamily.Monospace
        else -> androidx.compose.ui.text.font.FontFamily.SansSerif
    }
    val palette = pageStyle.palette.mapNotNull { key -> NoteInk.entries.firstOrNull { it.key == key } }
    val hasSelection = body.selection.min != body.selection.max
    val colours = com.blife_os.bisto.ui.notes.EditorColours(
        text = textColor,
        muted = MaterialTheme.colorScheme.onSurfaceVariant,
        accent = MaterialTheme.colorScheme.primary,
        highlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
        code = MaterialTheme.colorScheme.surfaceVariant,
        ground = ground
    )
    val transformation = remember(colours) {
        com.blife_os.bisto.ui.notes.RichEditorTransformation(colours)
    }

    fun write(next: TextFieldValue) {
        body = next
    }

    /** One toolbar action: remembered as a single undo step, then written straight in. */
    fun apply(edit: TextEdit, structural: Boolean = true) {
        history.record(body, force = structural)
        write(TextFieldValue(edit.text, TextRange(edit.selectionStart, edit.selectionEnd)))
    }

    /**
     * A formatting button: with words selected it wraps them, and with nothing selected it writes
     * the pair and leaves the caret between the halves. Either way the button does something.
     */
    fun wrapOrPair(marker: String): TextEdit =
        RichText.wrapSelection(body.text, body.selection.min, body.selection.max, marker)
            ?: com.blife_os.bisto.core.Delimiters.wrap(
                body.text,
                body.selection.min,
                body.selection.max,
                com.blife_os.bisto.core.Delimiters.Pair(marker, marker)
            )

    fun insertDivider(value: TextFieldValue): TextEdit {
        val at = value.selection.min.coerceIn(0, value.text.length)
        val block = "\n" + "\u2500".repeat(26) + "\n"
        val next = value.text.substring(0, at) + block + value.text.substring(at)
        val caret = at + block.length
        return TextEdit(next, caret, caret)
    }

    // After an undo the page is cut into blocks again, so the block that was being written no
    // longer exists. The caret goes to whichever block now holds the text that changed.
    LaunchedEffect(blocks, pendingCaret) {
        val offset = pendingCaret ?: return@LaunchedEffect
        var running = 0
        var landed: String? = null
        for (block in blocks) {
            val end = running + block.content.length
            if (offset in running..end) {
                landed = block.id
                break
            }
            running = end
        }
        if (landed != null) focusBlockId = landed
        pendingCaret = null
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            NoteTopBar(
                title = current?.title.orEmpty(),
                placeholder = stringResource(R.string.notes_untitled),
                onTitleChange = { text -> viewModel.edit { it.copy(title = text) } },
                onBack = onBack
            ) {
                TextButton(onClick = { styling = true }) {
                    Text("Aa", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = {
                    val open = current ?: return@TextButton
                    markdownText = com.blife_os.bisto.core.MarkdownFile.export(
                        open.title,
                        pages.map { it.text }
                    )
                    val name = open.title.ifBlank { "Blife" }.replace('/', '-').replace(':', '-')
                    markdownSaver.launch("$name.md")
                }) {
                    Text("MD", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = { markdownPicker.launch(arrayOf("text/*", "application/octet-stream")) }) {
                    Text(stringResource(R.string.note_import_md), style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = {
                    val open = current ?: return@TextButton
                    pdfBytes = com.blife_os.bisto.ui.notes.NotePdf.build(open.title, body.text)
                    val name = open.title.ifBlank { "Blife" }.replace('/', '-').replace(':', '-')
                    pdfSaver.launch("$name.pdf")
                }) {
                    Text(stringResource(R.string.note_export_pdf), style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = {
                    val pinned = current?.pinned ?: return@IconButton
                    viewModel.edit { it.copy(pinned = !pinned) }
                }) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = stringResource(R.string.note_pin),
                        tint = if (current?.pinned == true) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { confirmingDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_delete))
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
            if (current == null) {
                Box(Modifier.fillMaxSize())
            } else {
                com.blife_os.bisto.ui.components.TagRow(
                    tags = current.tags,
                    onAdd = { tag -> viewModel.edit { it.copy(tags = com.blife_os.bisto.core.Tags.add(it.tags, tag)) } },
                    onRemove = { tag ->
                        viewModel.edit { it.copy(tags = com.blife_os.bisto.core.Tags.remove(it.tags, tag)) }
                    }
                )
                // The page scrolls under the finger, not only with the caret, so a long note is
                // never stuck below the keyboard.
                val pageBackground = com.blife_os.bisto.core.SheetTints.parseHex(look.background)
                Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(
                                pageBackground?.let { Color(it) } ?: Color.Transparent
                            )
                    ) {
                    when (defaults.separator) {
                        com.blife_os.bisto.core.PageSeparator.VERTICAL -> androidx.compose.foundation.layout.Box(
                            Modifier
                                .align(Alignment.CenterEnd)
                                .width(1.5.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outline)
                        )
                        com.blife_os.bisto.core.PageSeparator.HORIZONTAL -> androidx.compose.foundation.layout.Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .height(1.5.dp)
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.outline)
                        )
                        com.blife_os.bisto.core.PageSeparator.NONE -> Unit
                    }
                    PagePaper(
                        style = PaperStyle.fromKey(look.paper),
                        colour = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    )
                    Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    if (blocks.isNotEmpty()) {
                        com.blife_os.bisto.ui.notes.BlockPage(
                            blocks = blocks,
                            colours = colours,
                            textColor = textColor,
                            fontSp = fontSp,
                            lettering = lettering,
                            onTextChange = { id, text ->
                                val open = page ?: return@BlockPage
                                val next = blocks.joinToString("") { if (it.id == id) text else it.content }
                                history.record(body)
                                write(TextFieldValue(next, TextRange(next.length.coerceAtMost(next.length))))
                                viewModel.setBlockContent(open.id, id, text)
                            },
                            onEnterAfter = { index ->
                                page?.let { open ->
                                    viewModel.insertBlock(open.id, index + 1, "\n\n") { made -> focusBlockId = made }
                                }
                            },
                            onBackspaceInEmpty = { index ->
                                val open = page ?: return@BlockPage
                                blocks.getOrNull(index)?.let { viewModel.deleteBlock(open.id, it.id) }
                            },
                            onInsertBetween = { index ->
                                page?.let { open ->
                                    viewModel.insertBlock(open.id, index, "\n\n") { made -> focusBlockId = made }
                                }
                            },
                            focusBlockId = focusBlockId,
                            onFocusBlock = { index -> focusedBlock = index },
                            onImageResize = { index, wider ->
                                val open = pages.getOrNull(pageIndex) ?: return@BlockPage
                                val block = blocks.getOrNull(index) ?: return@BlockPage
                                val scale = com.blife_os.bisto.core.ImageSize.parse(block.data)
                                viewModel.setBlockData(
                                    open.id,
                                    block.id,
                                    com.blife_os.bisto.core.ImageSize.encode(
                                        block.data,
                                        com.blife_os.bisto.core.ImageSize.step(scale, wider)
                                    )
                                )
                            },
                            onImageMove = { index, up ->
                                val open = pages.getOrNull(pageIndex) ?: return@BlockPage
                                val to = if (up) index - 1 else index + 1
                                if (to in blocks.indices) viewModel.moveBlock(open.id, index, to)
                            },
                            onImageRemove = { index ->
                                val open = pages.getOrNull(pageIndex) ?: return@BlockPage
                                blocks.getOrNull(index)?.let { viewModel.deleteBlock(open.id, it.id) }
                            }
                        )
                    } else {
                    BasicTextField(
                        value = body,
                        onValueChange = { value ->
                            history.record(body)
                            // The formatter is only asked when it can possibly do something: a new
                            // line, or a marker typed at the start of one. Running its regular
                            // expressions on every letter is what made the field feel slow.
                            val caret = value.selection.start
                            val startedLine = value.text.length == body.text.length + 1 &&
                                caret > 0 && value.text[caret - 1] == '\n'
                            val edit = if (startedLine || looksLikeMarker(value.text, caret)) {
                                ListFormat.autoFormat(body.text, value.text, caret)
                            } else null
                            // One character just typed: an opening half closes itself, and a
                            // closing half that is already there is stepped over, not doubled.
                            val typedOne = value.text.length == body.text.length + 1 && caret > 0
                            val typed = if (typedOne) value.text[caret - 1].toString() else ""
                            val pairEdit = when {
                                edit != null || !typedOne -> null
                                com.blife_os.bisto.core.Delimiters.shouldStepOver(value.text, caret, typed) -> {
                                    val at = caret
                                    TextEdit(value.text, at, at)
                                }
                                else -> com.blife_os.bisto.core.Delimiters.autoClose(
                                    body.text,
                                    body.selection.start,
                                    typed
                                )
                            }
                            write(
                                when {
                                    edit != null -> TextFieldValue(edit.text, TextRange(edit.selectionStart))
                                    pairEdit != null -> TextFieldValue(
                                        pairEdit.text,
                                        TextRange(pairEdit.selectionStart)
                                    )
                                    else -> value
                                }
                            )
                        },
                        textStyle = TextStyle(
                            color = textColor,
                            fontFamily = lettering,
                            fontSize = fontSp.sp,
                            lineHeight = (fontSp * 1.5f).sp
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        visualTransformation = transformation,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Default
                        ),
                        modifier = Modifier.fillMaxWidth().focusRequester(editorFocus)
                    )
                    }
                    // The space under the last line is where a new block starts: tapping it puts
                    // the caret at the end of the page, on a fresh paragraph, so writing there
                    // needs no hunting for the end of the text.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clickable {
                                val text = body.text
                                val next = if (text.isEmpty() || text.endsWith("\n")) text else text + "\n"
                                write(TextFieldValue(next, TextRange(next.length)))
                                editorFocus.requestFocus()
                            }
                    )
                    }
                }
                AnimatedVisibility(visible = hasSelection) {
                    InkPaletteRow(
                        inks = palette,
                        ground = ground,
                        onPick = { ink ->
                            val edit = NoteInkMarkup.paint(
                                body.text,
                                body.selection.min,
                                body.selection.max,
                                ink
                            )
                            if (edit != null) {
                                history.record(body, force = true)
                                write(
                                    TextFieldValue(
                                        edit.text,
                                        TextRange(edit.selectionStart, edit.selectionEnd)
                                    )
                                )
                            }
                        }
                    )
                }
                com.blife_os.bisto.ui.notes.EditorToolbar(
                    canUndo = history.canUndo,
                    canRedo = history.canRedo,
                    onUndo = {
                        history.undo(body)?.let { back ->
                            write(back)
                            page?.let { open -> viewModel.rewriteBlocks(open.id, back.text) }
                            pendingCaret = back.selection.start
                        }
                    },
                    onRedo = {
                        history.redo(body)?.let { forward ->
                            write(forward)
                            page?.let { open -> viewModel.rewriteBlocks(open.id, forward.text) }
                            pendingCaret = forward.selection.start
                        }
                    },
                    onColour = { pageSettings = true },
                    onHeading = { apply(RichText.cycleHeading(body.text, body.selection.min, body.selection.max)) },
                    onBullet = {
                        apply(ListFormat.apply(body.text, body.selection.min, body.selection.max, ListStyle.DOT))
                    },
                    onNumber = {
                        apply(ListFormat.apply(body.text, body.selection.min, body.selection.max, ListStyle.NUMBER))
                    },
                    onCheck = { apply(RichText.toggleCheck(body.text, body.selection.min)) },
                    onQuote = { apply(RichText.togglePrefix(body.text, body.selection.min, body.selection.max, "> ")) },
                    onCode = { apply(wrapOrPair("`")) },
                    onHighlight = { apply(wrapOrPair("==")) },
                    onBold = { apply(wrapOrPair("**")) },
                    onItalic = { apply(wrapOrPair("*")) },
                    onStrike = { apply(wrapOrPair("~~")) },
                    onLink = { apply(RichText.insertLink(body.text, body.selection.min, body.selection.max)) },
                    onDivider = { apply(insertDivider(body)) },
                    onTable = { tableSheet = true },
                    onToggle = {
                        val caret = body.selection.min.coerceIn(0, body.text.length)
                        val block = com.blife_os.bisto.core.Toggles.blockAt(body.text, caret)
                        if (block != null) {
                            com.blife_os.bisto.core.Toggles
                                .setCollapsed(body.text, block.startLine, !block.collapsed)
                                ?.let { apply(it) }
                        } else {
                            apply(com.blife_os.bisto.core.Toggles.insert(body.text, caret, toggleTitle))
                        }
                    },
                    onBlock = {
                        apply(com.blife_os.bisto.core.Blocks.insertAt(body.text, body.selection.min))
                    },
                    onImage = { imagePicker.launch("image/*") },
                    pageLabel = com.blife_os.bisto.core.PageOrder.label(pageIndex, pages.size),
                    onPrevPage = {
                        com.blife_os.bisto.core.PageOrder.previousIndex(pageIndex)?.let { viewModel.goToPage(it) }
                    },
                    onNextPage = {
                        val next = com.blife_os.bisto.core.PageOrder.nextIndex(pages.size, pageIndex)
                        if (next != null) viewModel.goToPage(next) else {
                            viewModel.addPage(noteId)
                            lastPageCreatedAt = System.currentTimeMillis()
                        }
                    },
                    onAddPage = { viewModel.addPage(noteId) },
                    actions = bar,
                    onStyle = { styling = true }
                )
                if (overview) {
                    androidx.compose.material3.ModalBottomSheet(
                        onDismissRequest = { overview = false },
                        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ) {
                        com.blife_os.bisto.ui.notes.PageOverviewContent(
                            pages = pages,
                            currentIndex = pageIndex,
                            onOpen = { index -> viewModel.goToPage(index); overview = false },
                            onDuplicate = { index -> viewModel.duplicatePage(noteId, index) },
                            onDelete = { index -> viewModel.deletePage(noteId, index) },
                            onMove = { from, to -> viewModel.movePage(noteId, from, to) },
                            onBulk = { ids, field, value, mode ->
                                viewModel.applyBulk(noteId, ids, field, value, mode)
                            },
                            hasCustomisation = { ids, field -> viewModel.hasCustomisation(ids, field) }
                        )
                    }
                }
                if (pageSettings) {
                    androidx.compose.material3.ModalBottomSheet(
                        onDismissRequest = { pageSettings = false },
                        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ) {
                        com.blife_os.bisto.ui.notes.PageSettingsContent(
                            overrides = overrides,
                            defaults = defaults,
                            onOverride = { field, value ->
                                page?.let { viewModel.setPageOverride(noteId, it.id, field, value) }
                            },
                            onDefaults = { block -> viewModel.updatePageDefaults(block) }
                        )
                    }
                }
                if (tableSheet) {
                    androidx.compose.material3.ModalBottomSheet(
                        onDismissRequest = { tableSheet = false },
                        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ) {
                        com.blife_os.bisto.ui.notes.TableEditorContent(
                            text = body.text,
                            caret = body.selection.min,
                            onEdit = { edit, structural -> apply(edit, structural) },
                            onDismiss = { tableSheet = false }
                        )
                    }
                }
                com.blife_os.bisto.ui.notes.PageSwipeStrip(
                    pageIndex = pageIndex,
                    pageCount = pages.size,
                    vertical = defaults.nav == com.blife_os.bisto.core.PageNav.VERTICAL,
                    onPage = { index -> viewModel.goToPage(index) },
                    onOverview = { overview = true },
                    onDuplicate = { viewModel.duplicatePage(noteId, pageIndex) },
                    onDelete = { viewModel.deletePage(noteId, pageIndex) },
                    onMoveBack = { viewModel.movePage(noteId, pageIndex, pageIndex - 1) },
                    onMoveForward = { viewModel.movePage(noteId, pageIndex, pageIndex + 1) },
                    onAddPage = {
                        val now = System.currentTimeMillis()
                        val swipe = com.blife_os.bisto.core.PageOrder.swipe(
                            count = pages.size,
                            index = pageIndex,
                            forward = true,
                            now = now,
                            lastCreatedAt = lastPageCreatedAt
                        )
                        if (swipe != null && swipe.createPage) {
                            lastPageCreatedAt = now
                            viewModel.addPage(noteId)
                        }
                    }
                )
            }
        }
    }

    if (styling) {
        PageStyleDialog(
            title = stringResource(R.string.note_style_title),
            ink = inkKey,
            fontSp = fontSp,
            ground = ground,
            onInk = { key -> viewModel.edit { it.copy(ink = key) } },
            onFont = { size -> viewModel.edit { it.copy(fontSp = size) } },
            onDismiss = { styling = false },
            paper = pageStyle.paper,
            onPaper = { key -> viewModel.setPagePaper(key) },
            lettering = pageStyle.font,
            onLettering = { key -> viewModel.setPageFont(key) },
            onFollowDefault = {
                viewModel.edit { it.copy(ink = "", fontSp = 0f) }
                styling = false
            }
        )
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.common_delete)) },
            text = { Text(stringResource(R.string.notes_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    viewModel.delete(onDone = onBack)
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}


/** True when the caret's line starts with something the formatter might turn into a marker. */
private fun looksLikeMarker(text: String, caret: Int): Boolean {
    val start = text.lastIndexOf('\n', (caret - 1).coerceAtLeast(0)).let { if (it < 0 || caret == 0) 0 else it + 1 }
    val head = text.substring(start, caret.coerceAtMost(text.length)).take(4)
    return head.any { it in "#>-*\u2022\u00B0\u066D" } || head.trimEnd('.').all { it.isDigit() } && head.isNotBlank()
}
