package com.blife_os.bisto.ui.ideas

import androidx.compose.animation.AnimatedVisibility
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
import com.blife_os.bisto.ui.notes.InkVisualTransformation

/**
 * An idea is written on the same page a note is: full screen, it scrolls under the finger, the
 * numbers and the bullets take care of themselves, and words can be coloured. The only difference
 * is where it is filed.
 */
@Composable
fun IdeaEditorScreen(
    ideaId: Long,
    onBack: () -> Unit,
    viewModel: IdeasTabViewModel = viewModel()
) {
    val idea by viewModel.editing.collectAsStateWithLifecycle()
    val pageStyle by viewModel.pageStyle.collectAsStateWithLifecycle()
    val bar by viewModel.bar.collectAsStateWithLifecycle()
    var body by remember { mutableStateOf(TextFieldValue("")) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var styling by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    val history = rememberTextHistory()
    val scroll = rememberScrollState()
    val ground = MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL
    val current = idea

    LaunchedEffect(ideaId) { viewModel.load(ideaId) }
    LaunchedEffect(current?.id) {
        val opened = current ?: return@LaunchedEffect
        if (loaded) return@LaunchedEffect
        body = TextFieldValue(opened.notes, TextRange(opened.notes.length))
        history.start(opened.notes)
        loaded = true
    }

    // Writing is local state. The row is written once, half a second after the last keystroke,
    // instead of on every letter: that is what made typing feel heavy.
    LaunchedEffect(body.text, loaded) {
        val opened = current ?: return@LaunchedEffect
        if (!loaded) return@LaunchedEffect
        kotlinx.coroutines.delay(500)
        if (body.text != opened.notes) viewModel.edit { it.copy(notes = body.text) }
    }

    val inkKey = current?.ink?.takeIf { it.isNotEmpty() } ?: pageStyle.ink
    val textColor = Color(TextInk.fromKey(inkKey).resolve(ground))
    val fontSp = current?.fontSp?.takeIf { it > 0f } ?: pageStyle.fontSp
    val lettering = when (pageStyle.font) {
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
    fun apply(edit: TextEdit) {
        history.record(body, force = true)
        write(TextFieldValue(edit.text, TextRange(edit.selectionStart, edit.selectionEnd)))
    }

    fun insertDivider(value: TextFieldValue): TextEdit {
        val at = value.selection.min.coerceIn(0, value.text.length)
        val block = "\n" + "\u2500".repeat(26) + "\n"
        val next = value.text.substring(0, at) + block + value.text.substring(at)
        val caret = at + block.length
        return TextEdit(next, caret, caret)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            NoteTopBar(
                title = current?.title.orEmpty(),
                placeholder = stringResource(R.string.ideas_untitled),
                onTitleChange = { text -> viewModel.edit { it.copy(title = text) } },
                onBack = onBack
            ) {
                TextButton(onClick = { styling = true }) {
                    Text("Aa", style = MaterialTheme.typography.titleMedium)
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
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    PagePaper(
                        style = PaperStyle.fromKey(pageStyle.paper),
                        colour = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    )
                    Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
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
                            write(
                                if (edit != null) TextFieldValue(edit.text, TextRange(edit.selectionStart))
                                else value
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
                        modifier = Modifier.fillMaxWidth()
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
                    onUndo = { history.undo(body)?.let { back -> write(back) } },
                    onRedo = { history.redo(body)?.let { forward -> write(forward) } },
                    onColour = { styling = true },
                    onHeading = { apply(RichText.cycleHeading(body.text, body.selection.min, body.selection.max)) },
                    onBullet = {
                        apply(ListFormat.apply(body.text, body.selection.min, body.selection.max, ListStyle.DOT))
                    },
                    onNumber = {
                        apply(ListFormat.apply(body.text, body.selection.min, body.selection.max, ListStyle.NUMBER))
                    },
                    onCheck = { apply(RichText.toggleCheck(body.text, body.selection.min)) },
                    onQuote = { apply(RichText.togglePrefix(body.text, body.selection.min, body.selection.max, "> ")) },
                    onCode = {
                        RichText.wrapSelection(body.text, body.selection.min, body.selection.max, "`")?.let { apply(it) }
                    },
                    onHighlight = {
                        RichText.wrapSelection(body.text, body.selection.min, body.selection.max, "==")?.let { apply(it) }
                    },
                    onBold = {
                        RichText.wrapSelection(body.text, body.selection.min, body.selection.max, "**")?.let { apply(it) }
                    },
                    onItalic = {
                        RichText.wrapSelection(body.text, body.selection.min, body.selection.max, "*")?.let { apply(it) }
                    },
                    onLink = { apply(RichText.insertLink(body.text, body.selection.min, body.selection.max)) },
                    onDivider = { apply(insertDivider(body)) },
                    onTable = { apply(RichText.insertTable(body.text, body.selection.min)) },
                    pageLabel = "${com.blife_os.bisto.core.NotePages.pageAt(body.text, body.selection.min)} / ${com.blife_os.bisto.core.NotePages.count(body.text)}",
                    onPrevPage = {
                        val at = com.blife_os.bisto.core.NotePages.jump(body.text, body.selection.min, forward = false)
                        body = TextFieldValue(body.text, TextRange(at))
                    },
                    onNextPage = {
                        val at = com.blife_os.bisto.core.NotePages.jump(body.text, body.selection.min, forward = true)
                        body = TextFieldValue(body.text, TextRange(at))
                    },
                    onAddPage = { apply(com.blife_os.bisto.core.NotePages.addPage(body.text, body.selection.min)) },
                    actions = bar,
                    onStyle = { styling = true }
                )
                com.blife_os.bisto.ui.notes.PageSwipeStrip(
                    pageIndex = com.blife_os.bisto.core.NotePages.pageAt(body.text, body.selection.min) - 1,
                    pageCount = com.blife_os.bisto.core.NotePages.count(body.text),
                    onPage = { index ->
                        body = TextFieldValue(
                            body.text,
                            TextRange(com.blife_os.bisto.core.NotePages.startOf(body.text, index))
                        )
                    },
                    onAddPage = { apply(com.blife_os.bisto.core.NotePages.addPage(body.text, body.selection.min)) }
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
            text = { Text(stringResource(R.string.ideas_delete_body)) },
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
