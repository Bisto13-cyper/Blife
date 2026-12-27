package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ImageAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.core.Delimiters
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.TextEdit
import com.blife_os.bisto.data.entity.NoteBlockEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A page drawn as the blocks it is made of — the only editor surface.
 *
 * Each block has its own field and reports its real caret/selection up, so the toolbar, ink
 * palette and table sheet act on the words actually selected in the focused block. Typing
 * shortcuts (list markers, checklist continuation, paired delimiters, divider) run here, in
 * block mode, through the same pure `core/` functions the old whole-page field used.
 *
 * The blank lines that separate blocks stay in the stored content and are hidden from the
 * field, so joining the blocks back together still reproduces the page exactly. Selection
 * coordinates are in the shown text (separator excluded).
 */
@Composable
fun BlockPage(
    blocks: List<NoteBlockEntity>,
    colours: EditorColours,
    textColor: Color,
    fontSp: Float,
    lettering: FontFamily,
    onTextChange: (id: String, text: String, selection: TextRange) -> Unit,
    onSelectionChange: (id: String, selection: TextRange) -> Unit,
    onEnterAfter: (index: Int) -> Unit,
    onBackspaceInEmpty: (index: Int) -> Unit,
    onInsertBetween: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    focusBlockId: String? = null,
    focusSelection: TextRange? = null,
    onFocusBlock: (Int) -> Unit = {},
    onImageResize: (index: Int, wider: Boolean) -> Unit = { _, _ -> },
    onImageMove: (index: Int, up: Boolean) -> Unit = { _, _ -> },
    onImageRemove: (index: Int) -> Unit = {},
    onImageAlign: (index: Int, align: ImageAlign) -> Unit = { _, _ -> },
    onImageAlt: (index: Int, alt: String) -> Unit = { _, _ -> },
    onImageRelink: (index: Int) -> Unit = {},
    /** A message for the writer (attachment opened/refused), as a string resource. */
    onMessage: (Int) -> Unit = {}
) {
    val transformation = remember(colours) { RichEditorTransformation(colours) }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }

    LaunchedEffect(focusBlockId) {
        val id = focusBlockId ?: return@LaunchedEffect
        runCatching { requesters.getOrPut(id) { FocusRequester() }.requestFocus() }
    }

    // No inner scroll: the editor page scrolls as one, so scroll position is per page and
    // the finger never fights a nested same-direction scroller.
    Column(modifier = modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            key(block.id) {
                Gap(onTap = { onInsertBetween(index) })
                val firstLine = block.content.lineSequence().firstOrNull().orEmpty()
                val imageRef = if (block.kind == com.blife_os.bisto.core.BlockSplit.Kind.IMAGE.name) {
                    com.blife_os.bisto.core.ImageMarkdown.parse(firstLine)
                } else null
                val attachment = if (imageRef == null) NoteAttachments.parseLine(firstLine) else null
                if (imageRef != null) {
                    val meta = com.blife_os.bisto.core.ImageSize.parseMeta(block.data)
                    BlockImage(
                        target = imageRef.target,
                        alt = imageRef.alt,
                        scale = meta.scale,
                        align = meta.align,
                        onWider = { onImageResize(index, true) },
                        onNarrower = { onImageResize(index, false) },
                        onAlign = { onImageAlign(index, it) },
                        onAlt = { onImageAlt(index, it) },
                        onRelink = { onImageRelink(index) },
                        onUp = { onImageMove(index, true) },
                        onDown = { onImageMove(index, false) },
                        onRemove = { onImageRemove(index) }
                    )
                } else if (attachment != null) {
                    AttachmentRow(
                        label = attachment.first,
                        target = attachment.second,
                        onMessage = onMessage,
                        onUp = { onImageMove(index, true) },
                        onDown = { onImageMove(index, false) },
                        onRemove = { onImageRemove(index) }
                    )
                } else {
                    BlockField(
                        block = block,
                        transformation = transformation,
                        textColor = textColor,
                        fontSp = fontSp,
                        lettering = lettering,
                        requester = requesters.getOrPut(block.id) { FocusRequester() },
                        requestedSelection = if (block.id == focusBlockId) focusSelection else null,
                        onTextChange = { text, selection -> onTextChange(block.id, text, selection) },
                        onSelectionChange = { selection -> onSelectionChange(block.id, selection) },
                        onEnter = { onEnterAfter(index) },
                        onBackspaceInEmpty = { onBackspaceInEmpty(index) },
                        onFocused = { onFocusBlock(index) }
                    )
                }
            }
        }
        Gap(onTap = { onInsertBetween(blocks.size) })
        Spacer(Modifier.height(120.dp))
    }
}

/** The space between two blocks: tapping it puts a new block exactly there. */
@Composable
private fun Gap(onTap: () -> Unit) {
    val label = stringResource(com.blife_os.bisto.R.string.a11y_insert_block)
    Box(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .semantics { contentDescription = label }
            .clickable(onClick = onTap)
    )
}

@Composable
private fun BlockField(
    block: NoteBlockEntity,
    transformation: RichEditorTransformation,
    textColor: Color,
    fontSp: Float,
    lettering: FontFamily,
    requester: FocusRequester,
    requestedSelection: TextRange?,
    onTextChange: (String, TextRange) -> Unit,
    onSelectionChange: (TextRange) -> Unit,
    onEnter: () -> Unit,
    onBackspaceInEmpty: () -> Unit,
    onFocused: () -> Unit = {}
) {
    // The block keeps the blank lines that separate it from the next one; they are not shown,
    // but they are put back on every write, so the page's text never loses them.
    val separator = block.content.takeLastWhile { it == '\n' }
    val shown = block.content.dropLast(separator.length)

    var value by remember(block.id) {
        val start = requestedSelection?.let {
            TextRange(
                it.min.coerceIn(0, shown.length),
                it.max.coerceIn(0, shown.length)
            )
        } ?: TextRange(shown.length)
        mutableStateOf(TextFieldValue(shown, start))
    }
    var lastEmitted by remember(block.id) { mutableStateOf(shown) }

    // External change (undo, toolbar, table): take the stored text, keep the caret where it
    // was (clamped) instead of throwing it to the end. Our own typing is recognised by
    // lastEmitted and never round-trips through here.
    LaunchedEffect(shown) {
        if (shown != lastEmitted && value.text != shown) {
            val wanted = requestedSelection
            val range = if (wanted != null) {
                TextRange(wanted.min.coerceIn(0, shown.length), wanted.max.coerceIn(0, shown.length))
            } else {
                val caret = value.selection.min.coerceIn(0, shown.length)
                TextRange(caret, value.selection.max.coerceIn(caret, shown.length))
            }
            value = TextFieldValue(shown, range)
            lastEmitted = shown
        }
    }
    LaunchedEffect(requestedSelection) {
        val wanted = requestedSelection ?: return@LaunchedEffect
        val clamped = TextRange(
            wanted.min.coerceIn(0, value.text.length),
            wanted.max.coerceIn(0, value.text.length)
        )
        if (value.selection != clamped) value = value.copy(selection = clamped)
    }

    fun emit(next: TextFieldValue) {
        value = next
        lastEmitted = next.text
        onTextChange(next.text + separator, next.selection)
    }

    BasicTextField(
        value = value,
        onValueChange = { next ->
            val previous = value
            if (next.text == previous.text) {
                // Pure caret/selection movement: report it, write nothing.
                value = next
                onSelectionChange(next.selection)
                return@BasicTextField
            }
            val edit = typingEdit(previous, next)
            when {
                edit === ENTER_AFTER -> onEnter()
                edit != null -> emit(
                    TextFieldValue(
                        edit.text,
                        TextRange(
                            edit.selectionStart.coerceIn(0, edit.text.length),
                            edit.selectionEnd.coerceIn(0, edit.text.length)
                        )
                    )
                )
                else -> emit(next)
            }
        },
        textStyle = TextStyle(
            color = textColor,
            fontFamily = lettering,
            fontSize = fontSp.sp,
            lineHeight = (fontSp * 1.5f).sp
        ),
        cursorBrush = SolidColor(textColor),
        visualTransformation = transformation,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Default
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .focusRequester(requester)
            .onFocusChanged { state ->
                if (state.isFocused) {
                    onFocused()
                    onSelectionChange(value.selection)
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    event.key == Key.Backspace && value.text.isEmpty() -> {
                        onBackspaceInEmpty()
                        true
                    }
                    else -> false
                }
            }
    )
}

private val ENTER_AFTER = TextEdit("", -1, -1)

/**
 * What one keystroke should become in a block, or null for "exactly as typed".
 * [ENTER_AFTER] means Enter at the end of a plain block: start the next block.
 */
private fun typingEdit(previous: TextFieldValue, next: TextFieldValue): TextEdit? {
    val caret = next.selection.start
    val hadSelection = previous.selection.min != previous.selection.max

    // Typing an opening pair character over a selection wraps the words: word + " -> "word".
    if (hadSelection && next.text.length == previous.text.length - (previous.selection.max - previous.selection.min) + 1) {
        val typedAt = previous.selection.min
        val typed = next.text.getOrNull(typedAt)?.toString()
        if (typed != null) {
            Delimiters.wrapSelectionWithTyped(
                previous.text, previous.selection.min, previous.selection.max, typed
            )?.let { return it }
        }
    }

    // Backspace inside an empty pair removes both halves, not just the one the keyboard took.
    if (next.text.length == previous.text.length - 1 && !hadSelection) {
        Delimiters.deletePair(previous.text, previous.selection.start)?.let { return it }
    }

    // List/checklist shortcuts and continuation, divider drawing.
    val startedLine = next.text.length == previous.text.length + 1 &&
        caret > 0 && next.text[caret - 1] == '\n'
    if (startedLine || looksLikeMarker(next.text, caret)) {
        ListFormat.autoFormat(previous.text, next.text, caret)?.let { return it }
    }

    // Enter at the very end of a block starts the next block — unless a list continuation
    // above already claimed it.
    if (startedLine && caret == next.text.length && previous.selection.min == previous.text.length) {
        return ENTER_AFTER
    }

    // One character typed: an opening half closes itself; a closing half steps over.
    val typedOne = next.text.length == previous.text.length + 1 && caret > 0 && !hadSelection
    if (typedOne) {
        val typed = next.text[caret - 1].toString()
        if (Delimiters.shouldStepOver(next.text, caret, typed)) {
            // Remove the duplicate the keyboard just inserted; caret moves past the closer.
            val deduped = next.text.removeRange(caret - 1, caret)
            return TextEdit(deduped, caret, caret)
        }
        Delimiters.autoClose(previous.text, previous.selection.start, typed)?.let { return it }
    }
    return null
}

/** True when the caret's line starts with something the formatter might turn into a marker. */
private fun looksLikeMarker(text: String, caret: Int): Boolean {
    val at = caret.coerceIn(0, text.length)
    val start = text.lastIndexOf('\n', (at - 1).coerceAtLeast(0)).let { if (it < 0 || at == 0) 0 else it + 1 }
    val head = text.substring(start, at).take(8)
    return head.any { it in "#>-*•°٭" } || (head.isNotBlank() && head.trimEnd('.', ' ').all { it.isDigit() })
}

/**
 * A picture on the page, decoded sampled to display width and cached, sitting at the size and
 * alignment its block data says. If the file is gone the page shows a placeholder with its
 * description and a way to choose the picture again — a missing image is visible and fixable,
 * never a blank space or a crash.
 */
@Composable
private fun BlockImage(
    target: String,
    alt: String,
    scale: Float,
    align: ImageAlign,
    onWider: () -> Unit,
    onNarrower: () -> Unit,
    onAlign: (ImageAlign) -> Unit,
    onAlt: (String) -> Unit,
    onRelink: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val file = remember(target) { NoteImages.resolve(context, target) }
    var picture by remember(target) {
        mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    }
    var checked by remember(target) { mutableStateOf(false) }
    LaunchedEffect(file?.absolutePath) {
        val found = file
        picture = if (found == null) null else withContext(Dispatchers.IO) {
            NoteImages.decodeSampled(found)?.asImageBitmap()
        }
        checked = true
    }
    var editingAlt by remember { mutableStateOf(false) }
    val shown = picture
    Column(Modifier.fillMaxWidth()) {
        if (shown != null) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = when (align) {
                    ImageAlign.START -> androidx.compose.ui.Alignment.CenterStart
                    ImageAlign.CENTER -> androidx.compose.ui.Alignment.Center
                    ImageAlign.END -> androidx.compose.ui.Alignment.CenterEnd
                }
            ) {
                androidx.compose.foundation.Image(
                    bitmap = shown,
                    contentDescription = alt.ifBlank { null },
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth(scale)
                        .padding(vertical = 4.dp)
                )
            }
            if (alt.isNotBlank()) {
                Text(
                    text = alt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        } else if (checked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "🖼  " + stringResource(R.string.image_missing),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = alt.ifBlank { target },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    TextButton(onClick = onRelink) {
                        Text(stringResource(R.string.image_relink))
                    }
                    TextButton(onClick = onRemove) {
                        Text(stringResource(R.string.common_delete))
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ImageButton("−", onNarrower)
            ImageButton("+", onWider)
            ImageButton("⇤", { onAlign(ImageAlign.START) })
            ImageButton("⇔", { onAlign(ImageAlign.CENTER) })
            ImageButton("⇥", { onAlign(ImageAlign.END) })
            ImageButton("✎", { editingAlt = true })
            ImageButton("↑", onUp)
            ImageButton("↓", onDown)
            ImageButton("✕", onRemove)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(
                    when (align) {
                        ImageAlign.START -> R.string.image_align_start
                        ImageAlign.CENTER -> R.string.image_align_center
                        ImageAlign.END -> R.string.image_align_end
                    }
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { editingAlt = true }) {
                Text(
                    text = stringResource(R.string.image_alt_edit),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
    if (editingAlt) {
        var draft by remember(alt) { mutableStateOf(alt) }
        AlertDialog(
            onDismissRequest = { editingAlt = false },
            title = { Text(stringResource(R.string.image_alt)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text(stringResource(R.string.image_alt)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onAlt(draft.trim())
                    editingAlt = false
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingAlt = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

/**
 * A file attached to the page: its name, whether it is still there, and open/remove/move.
 * Opening goes through Downloads on Android 10+ (no FileProvider in the app); when that is
 * not possible the writer is told plainly instead of the tap doing nothing.
 */
@Composable
private fun AttachmentRow(
    label: String,
    target: String,
    onMessage: (Int) -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val present = remember(target) { NoteAttachments.resolve(context, target) != null }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(text = "📎", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                if (!present) {
                    Text(
                        text = stringResource(R.string.attach_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(
                onClick = {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            NoteAttachments.open(context, target, label)
                        }
                        when (result) {
                            NoteAttachments.OpenResult.OPENED -> Unit
                            NoteAttachments.OpenResult.MISSING ->
                                onMessage(R.string.attach_missing)
                            NoteAttachments.OpenResult.UNSUPPORTED ->
                                onMessage(R.string.attach_open_unsupported)
                            NoteAttachments.OpenResult.FAILED ->
                                onMessage(R.string.attach_open_failed)
                        }
                    }
                },
                enabled = present
            ) { Text(stringResource(R.string.attach_open)) }
            ImageButton("↑", onUp)
            ImageButton("↓", onDown)
            TextButton(onClick = onRemove) {
                Text(stringResource(R.string.attach_remove))
            }
        }
    }
}

/** One control under a picture: small, but never a hairline target. */
@Composable
private fun ImageButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(text = label, style = MaterialTheme.typography.titleSmall)
    }
}
