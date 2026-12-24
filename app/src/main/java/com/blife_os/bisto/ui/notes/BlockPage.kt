package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.data.entity.NoteBlockEntity

/**
 * A page drawn as the blocks it is made of.
 *
 * Each block has its own field, so a block is a thing the finger can point at rather than a stretch
 * of one long string: the gap between two blocks is a real tap target that puts a new block there,
 * in flow order, with an identity of its own.
 *
 * The blank lines that separate blocks stay in the stored text and are hidden from the field, so
 * joining the blocks back together still reproduces the page exactly.
 *
 * Enter at the end of a block starts the next one and moves the caret into it; Backspace in an
 * empty block removes it and goes back to the block above. That is what makes a page of blocks feel
 * like one page to write on.
 */
@Composable
fun BlockPage(
    blocks: List<NoteBlockEntity>,
    colours: EditorColours,
    textColor: Color,
    fontSp: Float,
    lettering: FontFamily,
    onTextChange: (id: String, text: String) -> Unit,
    onEnterAfter: (index: Int) -> Unit,
    onBackspaceInEmpty: (index: Int) -> Unit,
    onInsertBetween: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    focusBlockId: String? = null,
    onFocusBlock: (Int) -> Unit = {},
    onImageResize: (index: Int, wider: Boolean) -> Unit = { _, _ -> },
    onImageMove: (index: Int, up: Boolean) -> Unit = { _, _ -> },
    onImageRemove: (index: Int) -> Unit = {}
) {
    val transformation = remember(colours) { RichEditorTransformation(colours) }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    val scroll = rememberScrollState()

    LaunchedEffect(focusBlockId) {
        val id = focusBlockId ?: return@LaunchedEffect
        requesters.getOrPut(id) { FocusRequester() }.requestFocus()
    }

    Column(modifier = modifier.fillMaxWidth().verticalScroll(scroll)) {
        blocks.forEachIndexed { index, block ->
            Gap(onTap = { onInsertBetween(index) })
            if (block.kind == com.blife_os.bisto.core.BlockSplit.Kind.IMAGE.name) {
                // A picture is drawn, not edited: it is one line of text underneath, and the line
                // stays there so the image survives a save, an export and a reload.
                val ref = com.blife_os.bisto.core.Images.parse(block.content.lineSequence().firstOrNull().orEmpty())
                if (ref != null) {
                    BlockImage(
                        target = ref.target,
                        alt = ref.alt,
                        scale = com.blife_os.bisto.core.ImageSize.parse(block.data),
                        onWider = { onImageResize(index, true) },
                        onNarrower = { onImageResize(index, false) },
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
                        onTextChange = { text -> onTextChange(block.id, text) },
                        onEnter = { onEnterAfter(index) },
                        onBackspaceInEmpty = { onBackspaceInEmpty(index) },
                        onFocused = { onFocusBlock(index) }
                    )
                }
            } else {
                BlockField(
                    block = block,
                    transformation = transformation,
                    textColor = textColor,
                    fontSp = fontSp,
                    lettering = lettering,
                    requester = requesters.getOrPut(block.id) { FocusRequester() },
                    onTextChange = { text -> onTextChange(block.id, text) },
                    onEnter = { onEnterAfter(index) },
                    onBackspaceInEmpty = { onBackspaceInEmpty(index) },
                    onFocused = { onFocusBlock(index) }
                )
            }
        }
        Gap(onTap = { onInsertBetween(blocks.size) })
        // Room under the last block, so the page can always be written on further down.
        Box(Modifier.fillMaxWidth().height(120.dp))
    }
}

/** The space between two blocks: tapping it puts a new block exactly there. */
@Composable
private fun Gap(onTap: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(22.dp)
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
    onTextChange: (String) -> Unit,
    onEnter: () -> Unit,
    onBackspaceInEmpty: () -> Unit,
    onFocused: () -> Unit = {}
) {
    // The block keeps the blank lines that separate it from the next one; they are not shown, but
    // they are put back on every write, so the page's text never loses them.
    val separator = block.content.takeLastWhile { it == '\n' }
    val shown = block.content.dropLast(separator.length)

    var value by remember(block.id) { mutableStateOf(TextFieldValue(shown, TextRange(shown.length))) }
    // The stored text can change under the field (an undo, a table edit, a toggle). When it does,
    // and it is not what this field is already showing, take the stored version.
    LaunchedEffect(shown) {
        if (value.text != shown) value = TextFieldValue(shown, TextRange(shown.length.coerceAtMost(shown.length)))
    }

    BasicTextField(
        value = value,
        onValueChange = { next ->
            val typedNewline = next.text.length == value.text.length + 1 &&
                next.text.endsWith("\n") &&
                next.selection.start == next.text.length
            if (typedNewline) {
                // Enter at the end of a block starts the block after it.
                onEnter()
                return@BasicTextField
            }
            value = next
            onTextChange(next.text + separator)
        },
        textStyle = TextStyle(
            color = textColor,
            fontFamily = lettering,
            fontSize = fontSp.sp,
            lineHeight = (fontSp * 1.5f).sp
        ),
        cursorBrush = SolidColor(textColor),
        visualTransformation = transformation,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .focusRequester(requester)
            .onFocusChanged { state -> if (state.isFocused) onFocused() }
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

/**
 * A picture on the page. If the file it points at is gone, what it was called is shown instead, so
 * a missing image is visible rather than silently a blank space.
 */
@Composable
private fun BlockImage(
    target: String,
    alt: String,
    scale: Float,
    onWider: () -> Unit,
    onNarrower: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRemove: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val file = remember(target) { NoteImages.resolve(context, target) }
    // The picture starts absent and is decoded off the main thread once the file is known. Until
    // it arrives the block shows its description, so a slow decode is never a blank space.
    var picture by remember(target) {
        mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    }
    LaunchedEffect(file?.absolutePath) {
        val found = file ?: return@LaunchedEffect
        picture = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                android.graphics.BitmapFactory.decodeFile(found.absolutePath)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val shown = picture
    Column(Modifier.fillMaxWidth()) {
    if (shown != null) {
        androidx.compose.foundation.Image(
            bitmap = shown,
            contentDescription = alt.ifBlank { null },
            contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth(scale)
                .padding(vertical = 4.dp)
        )
    } else {
        androidx.compose.material3.Text(
            text = alt.ifBlank { target },
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 6.dp)
        )
    }
    // The picture's own controls: how wide it is, where it sits among the blocks, and taking it out.
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)
    ) {
        ImageButton("\u2212", onNarrower)
        ImageButton("+", onWider)
        ImageButton("\u2191", onUp)
        ImageButton("\u2193", onDown)
        ImageButton("\u2715", onRemove)
    }
    }
}

/** One control under a picture: small, but never a hairline target. */
@Composable
private fun ImageButton(label: String, onClick: () -> Unit) {
    androidx.compose.material3.TextButton(onClick = onClick) {
        androidx.compose.material3.Text(
            text = label,
            style = androidx.compose.material3.MaterialTheme.typography.titleSmall
        )
    }
}
