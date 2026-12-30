package com.blife_os.bisto.ui.notes

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ImageAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.core.BlockTapBounds
import com.blife_os.bisto.core.CaretMapping
import com.blife_os.bisto.core.RichText
import com.blife_os.bisto.core.ToggleMarker
import com.blife_os.bisto.core.Toggles
import com.blife_os.bisto.core.WordSelection
import com.blife_os.bisto.core.BlockAlign
import com.blife_os.bisto.core.BlockAlignCodec
import com.blife_os.bisto.core.Delimiters
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.MarkdownTyping
import com.blife_os.bisto.core.TextEdit
import com.blife_os.bisto.data.entity.NoteBlockEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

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
@OptIn(ExperimentalFoundationApi::class)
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
    /** Each block's bounds in canvas-content coordinates, for tap-to-write mapping. */
    onBlockBounds: (Map<String, BlockTapBounds>) -> Unit = {},
    modifier: Modifier = Modifier,
    focusBlockId: String? = null,
    focusNonce: Int = 0,
    focusSelection: TextRange? = null,
    onFocusBlock: (Int) -> Unit = {},
    onImageResize: (index: Int, wider: Boolean) -> Unit = { _, _ -> },
    onImageMove: (index: Int, up: Boolean) -> Unit = { _, _ -> },
    onImageRemove: (index: Int) -> Unit = {},
    onImageAlign: (index: Int, align: ImageAlign) -> Unit = { _, _ -> },
    onImageAlt: (index: Int, alt: String) -> Unit = { _, _ -> },
    onImageRelink: (index: Int) -> Unit = {},
    /** The image's crop window changed (null = whole picture). */
    onImageCrop: (index: Int, crop: com.blife_os.bisto.core.CropRect?) -> Unit =
        { _, _ -> },
    /** A message for the writer (attachment opened/refused), as a string resource. */
    onMessage: (Int) -> Unit = {},
    /** A table block's layout data changed (column widths). */
    onTableDataChange: (index: Int, data: String) -> Unit = { _, _ -> },
    /**
     * A table's text and layout data changed together (add/remove
     * row/column moving merge spans): one callback, one undo step.
     */
    onTableTextAndDataChange: (index: Int, text: String, data: String) -> Unit =
        { index, text, data ->
            onTableDataChange(index, data)
            val block = blocks.getOrNull(index)
            if (block != null) onTextChange(block.id, text, TextRange.Zero)
        },
    /** A finger is on a table grid: the canvas must not turn the page under it. */
    onTableTouch: (Boolean) -> Unit = {},
    /**
     * The frozen copy of the page sliding out during a page change: drawn exactly as it was,
     * but nothing in it can be focused, selected, tapped or typed into. The ancestor canvas
     * gesture observer still sees swipes in the Initial pass, so a rapid second swipe turns
     * again instead of being eaten by the outgoing page.
     */
    readOnly: Boolean = false,
    /**
     * Mention cards under a block: resolved titles by `kind:stableId`
     * (a null value is a known-unavailable reference), and what tapping a
     * card does. Null callback = no cards (frozen page previews).
     */
    mentionLabels: Map<String, String?> = emptyMap(),
    onMentionTap: ((com.blife_os.bisto.core.EntityRef) -> Unit)? = null,
    /** Escape pressed in a block; true when the editor consumed it. */
    onEscape: () -> Boolean = { false },
    /** Tab / Shift-Tab (hardware keyboard); true when consumed (toggle indent). */
    onTabKey: (shift: Boolean) -> Boolean = { false },
    /** Line-height multiplier, resolved per page (1.5 = the historic spacing). */
    lineSpacing: Float = 1.5f,
    /** Heading-size scale, resolved per page; 1.0 is the historic size. */
    headingScale: Float = 1.0f,
    /** Alignment for blocks that never chose their own (page default, spec §2.1I). */
    defaultAlign: BlockAlign = BlockAlign.START,
    /** Contextual object editing (Phase 4): long-press + dismiss behaviour. */
    interactions: com.blife_os.bisto.core.InteractionSettings =
        com.blife_os.bisto.core.InteractionSettings(),
    /** The page is scrolling right now, for dismiss-on-scroll. */
    pageScrolling: Boolean = false,
    /** Delete a whole object block (table) at [index]; history is the caller's. */
    onObjectRemove: (index: Int) -> Unit = {},
    /**
     * Reading Mood (Phase 5): the same page, genuinely read-only, but
     * unlike the frozen [readOnly] preview the reader can scroll and
     * select text. Nothing here can modify the document: fields are
     * read-only, object long-press/menu buttons and mention cards never
     * appear, toggle chevrons and divider overlays do not respond, and
     * selection is reported only through [onReadingSelection] so the
     * editor's caret/selection state is left exactly as it was.
     */
    reading: Boolean = false,
    /** Session-only temporary highlights, drawn over the text. */
    tempHighlights: List<com.blife_os.bisto.core.TempHighlight> = emptyList(),
    /** The reader's text selection, for temporary highlighting. */
    onReadingSelection: (id: String, selection: TextRange) -> Unit =
        { _, _ -> },
    /** Session-only temporary highlights on whole table cells. */
    tempCellHighlights: List<com.blife_os.bisto.core.TempCellHighlight> =
        emptyList(),
    /**
     * The reader tapped a table cell to toggle its temporary
     * highlight. Null when highlighting is off: cells then behave as
     * plain read-only content.
     */
    onReadingCellTap: ((id: String, row: Int, column: Int) -> Unit)? = null
) {
    // Frozen preview and Reading Mood share every "cannot edit" rule;
    // they differ only in that reading still scrolls and selects.
    val effectiveReadOnly = readOnly || reading
    val transformation = remember(colours, mentionLabels, headingScale) {
        RichEditorTransformation(colours, mentionLabels, headingScale)
    }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    val bringIntoView = remember { mutableMapOf<String, BringIntoViewRequester>() }
    val boundsById = remember { mutableStateMapOf<String, BlockTapBounds>() }
    val keyboard = LocalSoftwareKeyboardController.current
    var handledFocusNonce by remember { mutableStateOf(0) }

    // Contextual object editing (Phase 4): which table/image, by stable
    // block id, shows its toolbar. Local state only: selecting never
    // rebuilds the document, and the toolbar lives inside the object's
    // own block bounds so taps on it are not "outside".
    var objectSelection by remember {
        mutableStateOf(com.blife_os.bisto.core.ObjectSelectionState())
    }
    val latestObjectSelection by rememberUpdatedState(objectSelection)
    val latestInteractions by rememberUpdatedState(interactions)

    LaunchedEffect(blocks.map { it.id }) {
        objectSelection = objectSelection.retainOnly(blocks.map { it.id }.toSet())
    }
    LaunchedEffect(pageScrolling) {
        if (pageScrolling) {
            objectSelection = objectSelection.onScroll(interactions)
        }
    }
    // Entering Reading Mood closes any contextual object toolbar, and
    // none can open while reading (long-press and menu buttons are off).
    LaunchedEffect(reading) {
        if (reading) objectSelection = objectSelection.dismiss()
    }
    // Tap-outside dismissal, observed in the Initial pass and never
    // consuming: text caret placement, cell editing, toolbar buttons
    // and scrolling all behave exactly as before; only a genuine tap
    // (short, stationary) outside the selected object's bounds clears
    // the selection, and a normal tap never selects an object.
    val tapOutside = if (effectiveReadOnly) Modifier else Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitPointerEvent(
                    androidx.compose.ui.input.pointer.PointerEventPass.Initial
                ).changes.firstOrNull { it.pressed && !it.previousPressed }
                    ?: continue
                var up: androidx.compose.ui.input.pointer.PointerInputChange? = null
                var moved = false
                while (up == null) {
                    val event = awaitPointerEvent(
                        androidx.compose.ui.input.pointer.PointerEventPass.Initial
                    )
                    val change = event.changes.firstOrNull { it.id == down.id }
                        ?: break
                    if ((change.position - down.position).getDistance() >
                        viewConfiguration.touchSlop
                    ) moved = true
                    if (!change.pressed && change.previousPressed) up = change
                }
                val tap = up ?: continue
                val quick = tap.uptimeMillis - down.uptimeMillis <
                    viewConfiguration.longPressTimeoutMillis
                if (!quick || moved) continue
                val selected = latestObjectSelection.selected ?: continue
                val bounds = boundsById[selected.blockId]
                val inside = bounds != null &&
                    tap.position.y >= bounds.top && tap.position.y < bounds.bottom
                if (!inside) {
                    objectSelection = latestObjectSelection.onTap(null)
                }
            }
        }
    }

    // Drop bounds of blocks that left the page, so tap mapping never sees stale geometry.
    LaunchedEffect(blocks.map { it.id }) {
        val live = blocks.map { it.id }.toSet()
        if (boundsById.keys.retainAll(live)) onBlockBounds(boundsById.toMap())
    }

    LaunchedEffect(focusBlockId, focusNonce) {
        // Reading never focuses a field or raises the keyboard; the
        // saved caret is restored by the editor when reading ends.
        if (effectiveReadOnly) return@LaunchedEffect
        val id = focusBlockId ?: return@LaunchedEffect
        // An explicit request (tap-to-write, Enter, insert) carries a fresh nonce; restoring
        // a page's saved caret does not, and must not pop the keyboard up uninvited.
        val explicit = focusNonce != handledFocusNonce
        if (explicit) handledFocusNonce = focusNonce
        // A just-inserted block may not be composed/attached yet when its id arrives here
        // (insertion is async through the repository). One requestFocus() that throws
        // (unattached requester) and is then forgotten was a real failure mode: retry
        // across frames until the field is attached, instead of swallowing the failure
        // once. requestFocus() returns Unit, so "focused" here means "did not throw".
        var focused = false
        for (attempt in 0 until 12) {
            focused = runCatching {
                requesters.getOrPut(id) { FocusRequester() }.requestFocus()
                true
            }.getOrDefault(false)
            if (focused) break
            withFrameNanos { }
        }
        if (explicit) {
            // requestFocus alone does not reopen a keyboard the writer dismissed while the
            // field kept focus, so an explicit tap asks for it directly. One focus owner:
            // the block field; the title field is never focused by this path.
            keyboard?.show()
            // Keep the caret clear of the bottom toolbar/keyboard: the canvas shrinks above
            // them, and the focused block scrolls into the remaining viewport.
            runCatching { bringIntoView[id]?.bringIntoView() }
        }
    }

    // No inner scroll: the editor page scrolls as one, so scroll position is per page and
    // the finger never fights a nested same-direction scroller.
    Column(
        modifier = modifier.fillMaxWidth().then(
            when {
                // Frozen slide preview: nothing in it can be touched.
                readOnly && !reading -> Modifier
                    .focusGroup()
                    .focusProperties { canFocus = false }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        }
                    }
                // Reading: pointers pass through to the page scroll and
                // to native text selection in the read-only fields.
                reading -> Modifier
                else -> tapOutside
            }
        )
    ) {
        blocks.forEachIndexed { index, block ->
            key(block.id) {
                Gap(onTap = { onInsertBetween(index) }, enabled = !effectiveReadOnly)
                val firstLine = block.content.lineSequence().firstOrNull().orEmpty()
                val imageRef = if (block.kind == com.blife_os.bisto.core.BlockSplit.Kind.IMAGE.name) {
                    com.blife_os.bisto.core.ImageMarkdown.parse(firstLine)
                } else null
                val attachment = if (imageRef == null) NoteAttachments.parseLine(firstLine) else null
                val isObject = imageRef != null || attachment != null ||
                    block.kind == com.blife_os.bisto.core.BlockSplit.Kind.TABLE.name
                val isBlank = !isObject && block.content.isBlank()
                Box(
                    Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            val top = coords.positionInParent().y
                            val bounds = BlockTapBounds(
                                top = top,
                                bottom = top + coords.size.height,
                                isBlank = isBlank,
                                isObject = isObject
                            )
                            if (boundsById[block.id] != bounds) {
                                boundsById[block.id] = bounds
                                onBlockBounds(boundsById.toMap())
                            }
                        }
                ) {
                if (imageRef != null) {
                    val meta = com.blife_os.bisto.core.ImageSize.parseMeta(block.data)
                    BlockImage(
                        target = imageRef.target,
                        alt = imageRef.alt,
                        scale = meta.scale,
                        align = meta.align,
                        crop = com.blife_os.bisto.core.ImageCrop
                            .parse(block.data),
                        onCropChange = { next -> onImageCrop(index, next) },
                        onWider = { onImageResize(index, true) },
                        onNarrower = { onImageResize(index, false) },
                        onAlign = { onImageAlign(index, it) },
                        onAlt = { onImageAlt(index, it) },
                        onRelink = { onImageRelink(index) },
                        onUp = { onImageMove(index, true) },
                        onDown = { onImageMove(index, false) },
                        onRemove = {
                            objectSelection = objectSelection.dismiss()
                            onImageRemove(index)
                        },
                        selected = !effectiveReadOnly &&
                            objectSelection.isSelected(block.id),
                        readOnly = effectiveReadOnly,
                        longPressEnabled = interactions.longPressEnabled,
                        longPressDurationMs = interactions.customLongPressMs,
                        onSelectRequest = {
                            objectSelection = objectSelection.onAccessibleSelect(
                                block.id,
                                com.blife_os.bisto.core.ObjectKind.IMAGE
                            )
                        },
                        onLongPressSelect = {
                            objectSelection = objectSelection.onLongPress(
                                block.id,
                                com.blife_os.bisto.core.ObjectKind.IMAGE,
                                latestInteractions
                            )
                        }
                    )
                } else if (block.kind == com.blife_os.bisto.core.BlockSplit.Kind.TABLE.name &&
                    com.blife_os.bisto.core.Tables.tables(
                        block.content.trimEnd('\n')
                    ).isNotEmpty()
                ) {
                    // A real grid of cells, never the pipe text it is stored as.
                    // Old/imported pipe tables land here too and render as tables
                    // with no migration and no data change until a cell is edited.
                    val separator = block.content.takeLastWhile { it == '\n' }
                    val shownTable = block.content.dropLast(separator.length)
                    TableBlock(
                        text = shownTable,
                        data = block.data,
                        textColor = textColor,
                        fontSp = fontSp,
                        lettering = lettering,
                        readOnly = effectiveReadOnly,
                        onTextChange = { next ->
                            onTextChange(block.id, next + separator, TextRange.Zero)
                        },
                        onDataChange = { next -> onTableDataChange(index, next) },
                        onTextAndDataChange = { nextText, nextData ->
                            onTableTextAndDataChange(
                                index, nextText + separator, nextData
                            )
                        },
                        longPressDurationMs = interactions.customLongPressMs,
                        readingCellHighlights =
                            com.blife_os.bisto.core.TempHighlights
                                .cellHighlightsForBlock(
                                    tempCellHighlights, block.id
                                ),
                        onReadingCellTap = if (reading &&
                            onReadingCellTap != null
                        ) {
                            { row, column ->
                                onReadingCellTap(block.id, row, column)
                            }
                        } else {
                            null
                        },
                        onFocused = { onFocusBlock(index) },
                        onTouchActive = onTableTouch,
                        selected = !effectiveReadOnly &&
                            objectSelection.isSelected(block.id),
                        longPressEnabled = interactions.longPressEnabled,
                        onSelectRequest = {
                            objectSelection = objectSelection.onAccessibleSelect(
                                block.id,
                                com.blife_os.bisto.core.ObjectKind.TABLE
                            )
                        },
                        onLongPressSelect = {
                            objectSelection = objectSelection.onLongPress(
                                block.id,
                                com.blife_os.bisto.core.ObjectKind.TABLE,
                                latestInteractions
                            )
                        },
                        onDelete = {
                            objectSelection = objectSelection.dismiss()
                            onObjectRemove(index)
                        },
                        onMoveUp = { onImageMove(index, true) },
                        onMoveDown = { onImageMove(index, false) },
                        onEditStart = {
                            objectSelection =
                                objectSelection.onTextEdit(latestInteractions)
                        }
                    )
                } else if (attachment != null) {
                    AttachmentRow(
                        label = attachment.first,
                        target = attachment.second,
                        onMessage = onMessage,
                        onUp = { onImageMove(index, true) },
                        onDown = { onImageMove(index, false) },
                        onRemove = { onImageRemove(index) },
                        readOnly = effectiveReadOnly
                    )
                } else {
                    Column(Modifier.fillMaxWidth()) {
                    BlockField(
                        block = block,
                        transformation = transformation,
                        textColor = textColor,
                        fontSp = fontSp,
                        lettering = lettering,
                        requester = requesters.getOrPut(block.id) { FocusRequester() },
                        requestedSelection = if (block.id == focusBlockId) focusSelection else null,
                        onTextChange = { text, selection ->
                            if (objectSelection.selected?.blockId != block.id) {
                                objectSelection =
                                    objectSelection.onTextEdit(latestInteractions)
                            }
                            onTextChange(block.id, text, selection)
                        },
                        onSelectionChange = { selection -> onSelectionChange(block.id, selection) },
                        onEnter = { onEnterAfter(index) },
                        onBackspaceInEmpty = { onBackspaceInEmpty(index) },
                        onFocused = { onFocusBlock(index) },
                        readOnly = effectiveReadOnly,
                        reading = reading,
                        tempHighlights = com.blife_os.bisto.core.TempHighlights
                            .forBlock(tempHighlights, block.id),
                        onReadingSelection = { selection ->
                            onReadingSelection(block.id, selection)
                        },
                        lineSpacing = lineSpacing,
                        defaultAlign = defaultAlign,
                        bringIntoView = bringIntoView.getOrPut(block.id) {
                            BringIntoViewRequester()
                        },
                        onTabKey = onTabKey,
                        onEscape = {
                            if (objectSelection.selected != null) {
                                objectSelection = objectSelection.dismiss()
                                true
                            } else {
                                onEscape()
                            }
                        }
                    )
                    // Mention cards, block-adjacent: the inline token already
                    // collapses to an @kind chip in the text (RichText); the
                    // card under the block carries the real current title and
                    // is the tap target for preview/open, so text editing and
                    // caret mapping are never disturbed by a live label.
                    val mentionTokens = if (onMentionTap != null && !effectiveReadOnly) {
                        com.blife_os.bisto.core.Mentions.findAll(block.content)
                    } else {
                        emptyList()
                    }
                    if (mentionTokens.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 2.dp, top = 2.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            mentionTokens.forEach { token ->
                                val key = token.ref.toString()
                                val label = mentionLabels[key]
                                val unavailable = key in mentionLabels && label == null
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (unavailable) {
                                                MaterialTheme.colorScheme.errorContainer
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            }
                                        )
                                        .clickable { onMentionTap?.invoke(token.ref) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "@ " + (label ?: token.ref.kind.wire),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (unavailable) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    }
                }
                }
            }
        }
        Gap(onTap = { onInsertBetween(blocks.size) }, enabled = !effectiveReadOnly)
        Spacer(Modifier.height(120.dp))
    }
}

/**
 * The space between two blocks. Pointer taps here are handled by the canvas gesture observer
 * (tap-to-write mapping), so this is deliberately not clickable — a clickable gap would insert
 * a second block for the same tap. The accessibility action remains for TalkBack users.
 */
@Composable
private fun Gap(onTap: () -> Unit, enabled: Boolean = true) {
    val label = stringResource(com.blife_os.bisto.R.string.a11y_insert_block)
    Box(
        Modifier
            .fillMaxWidth()
            .height(20.dp)
            .then(
                if (enabled) {
                    Modifier.semantics {
                        contentDescription = label
                        onClick(label) { onTap(); true }
                    }
                } else {
                    Modifier
                }
            )
    )
}

@OptIn(ExperimentalFoundationApi::class)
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
    onFocused: () -> Unit = {},
    bringIntoView: BringIntoViewRequester? = null,
    onEscape: () -> Boolean = { false },
    onTabKey: (shift: Boolean) -> Boolean = { false },
    readOnly: Boolean = false,
    /** Reading Mood: selection is the reader's, reported separately. */
    reading: Boolean = false,
    /** This block's session-only temporary highlights. */
    tempHighlights: List<com.blife_os.bisto.core.TempHighlight> = emptyList(),
    onReadingSelection: (TextRange) -> Unit = {},
    /** Line-height multiplier, resolved per page (1.5 = the historic spacing). */
    lineSpacing: Float = 1.5f,
    /** Heading-size scale, resolved per page; 1.0 is the historic size. */
    headingScale: Float = 1.0f,
    /** Alignment for blocks that never chose their own (page default, spec §2.1I). */
    defaultAlign: BlockAlign = BlockAlign.START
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
    // Recent texts this field itself emitted. A lagging save echo can deliver an older
    // one after newer typing; recognising it as our own echo (instead of an external
    // change) stops the text and caret jumping backwards mid-word. An undo/toolbar
    // change back to an old text carries a requested selection, so it still applies.
    val emittedHistory = remember(block.id) { mutableListOf(shown) }

    // External change (undo, toolbar, table): take the stored text and map the selection
    // through the change, so an edit above the caret shifts it with its words and an
    // edit below leaves it alone. Clamping the numeric offset (the old behaviour) moved
    // the caret onto different words whenever text changed above it.
    LaunchedEffect(shown) {
        val ownEcho = requestedSelection == null && (shown == lastEmitted ||
            shown in emittedHistory ||
            (value.text.startsWith(shown) && value.text.trimEnd('\n') == shown))
        if (!ownEcho && value.text != shown) {
            val wanted = requestedSelection
            val range = if (wanted != null) {
                TextRange(wanted.min.coerceIn(0, shown.length), wanted.max.coerceIn(0, shown.length))
            } else {
                val (from, to) = CaretMapping.mapSelection(
                    value.text, shown, value.selection.min, value.selection.max
                )
                TextRange(from, to)
            }
            value = TextFieldValue(shown, range)
            lastEmitted = shown
            emittedHistory += shown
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
        emittedHistory += next.text
        if (emittedHistory.size > 24) emittedHistory.removeAt(0)
        onTextChange(next.text + separator, next.selection)
    }

    // Toggle markers in this block. The marker glyph in the text is transparent; a real
    // 40dp button with a drawn, rotating chevron is laid over it below, so tapping the
    // marker itself expands/collapses without moving the caret or stealing focus.
    val renderedObjects = remember(value.text) {
        if (value.text.contains(Toggles.MARKER) || value.text.contains('─') ||
            value.text.contains("---")
        ) {
            RichText.render(value.text)
        } else {
            null
        }
    }
    val toggleMarkers = renderedObjects?.toggleMarkers ?: emptyList()
    // Divider lines in this block, each one object: RichText collapses the stored
    // row to a single placeholder and a continuous rule is drawn over its line
    // below, in a multi-line block exactly as in a divider block of its own.
    val dividerLines = renderedObjects?.dividers ?: emptyList()
    var textLayout by remember(block.id) { mutableStateOf<TextLayoutResult?>(null) }
    val latestMarkers by rememberUpdatedState(toggleMarkers)

    fun flipToggle(marker: ToggleMarker) {
        val edit = Toggles.setCollapsed(value.text, marker.startLine, !marker.collapsed)
            ?: return
        val selection = value.selection
        // Collapsing over the caret would leave it typing into a hidden body: park it at
        // the end of the title instead. Everywhere else the selection stays exactly put.
        val rescued = if (!marker.collapsed) {
            val toggle = Toggles.blocks(value.text)
                .firstOrNull { it.startLine == marker.startLine }
            val caretLine = Toggles.lineOfOffset(value.text, selection.min)
            if (toggle != null && caretLine in (toggle.startLine + 1)..toggle.endLine) {
                val header = Toggles.headerAt(value.text.split("\n")[toggle.startLine])
                val at = Toggles.offsetOfLineStart(edit.text, toggle.startLine) +
                    (header?.titleStart ?: 0) + (header?.title?.length ?: 0)
                TextRange(at.coerceIn(0, edit.text.length))
            } else {
                null
            }
        } else {
            null
        }
        // A header written without its +/- gains one character; keep the selection on the
        // same words when that happens.
        val delta = edit.text.length - value.text.length
        val shift = if (delta != 0 &&
            selection.min > Toggles.offsetOfLineStart(value.text, marker.startLine)
        ) {
            delta
        } else {
            0
        }
        emit(
            TextFieldValue(
                edit.text,
                rescued ?: TextRange(
                    (selection.min + shift).coerceIn(0, edit.text.length),
                    (selection.max + shift).coerceIn(0, edit.text.length)
                )
            )
        )
    }

    val layoutHolder = remember(block.id) { arrayOfNulls<TextLayoutResult>(1) }
    val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)
    // Double-tap word selection, observed in the Initial pass and never consuming:
    // single tap still places the caret natively, long-press still starts native
    // selection, and the canvas swipe observer still sees every event. On the second
    // quick tap the word under the finger is selected (smart ranges for links and
    // numbers via WordSelection), mapped through the visual transformation.
    val doubleTap = if (readOnly) Modifier else Modifier.pointerInput(block.id) {
        var lastUpTime = 0L
        var lastUpX = 0f
        var lastUpY = 0f
        awaitPointerEventScope {
            while (true) {
                val down = awaitPointerEvent(
                    androidx.compose.ui.input.pointer.PointerEventPass.Initial
                ).changes.firstOrNull { it.pressed && !it.previousPressed } ?: continue
                var up: androidx.compose.ui.input.pointer.PointerInputChange? = null
                var moved = false
                while (up == null) {
                    val event = awaitPointerEvent(
                        androidx.compose.ui.input.pointer.PointerEventPass.Initial
                    )
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() >
                        viewConfiguration.touchSlop
                    ) moved = true
                    if (!change.pressed && change.previousPressed) up = change
                }
                val tap = up ?: continue
                val quick = tap.uptimeMillis - down.uptimeMillis <
                    viewConfiguration.longPressTimeoutMillis
                if (!quick || moved) {
                    lastUpTime = 0L
                    continue
                }
                val isDouble = lastUpTime != 0L &&
                    tap.uptimeMillis - lastUpTime <= viewConfiguration.doubleTapTimeoutMillis &&
                    kotlin.math.hypot(tap.position.x - lastUpX, tap.position.y - lastUpY) <=
                    viewConfiguration.touchSlop * 2
                if (isDouble) {
                    lastUpTime = 0L
                    val layout = layoutHolder[0]
                    // Two quick taps on a toggle marker are expand-then-collapse, never a
                    // word selection under the chevron.
                    val onMarker = layout != null && latestMarkers.any { marker ->
                        marker.visibleOffset < layout.layoutInput.text.length &&
                            layout.getBoundingBox(marker.visibleOffset)
                                .inflate(20.dp.toPx())
                                .contains(tap.position)
                    }
                    if (layout != null && !onMarker) {
                        val visibleOffset = layout.getOffsetForPosition(tap.position)
                        val rendered = RichText.render(value.text)
                        val original = rendered.visibleToOrig[
                            visibleOffset.coerceIn(0, rendered.visibleToOrig.size - 1)
                        ]
                        // A divider is one object: double-tapping its rule selects
                        // the whole stored line, ready to copy, move or delete as one.
                        val divider = rendered.dividers.firstOrNull {
                            original in it.origStart..it.origEnd
                        }
                        if (divider != null) {
                            val selection = TextRange(divider.origStart, divider.origEnd)
                            value = value.copy(selection = selection)
                            latestOnSelectionChange(selection)
                        } else WordSelection.rangeAt(value.text, original)?.let { range ->
                            val selection = TextRange(range.first, range.last + 1)
                            value = value.copy(selection = selection)
                            latestOnSelectionChange(selection)
                        }
                    }
                } else {
                    lastUpTime = tap.uptimeMillis
                    lastUpX = tap.position.x
                    lastUpY = tap.position.y
                }
            }
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .then(
                // A toggle block grows/shrinks smoothly as it expands and collapses, so
                // the blocks below glide instead of jumping. Other blocks never animate.
                if (toggleMarkers.isNotEmpty()) {
                    Modifier.animateContentSize(tween(durationMillis = 200))
                } else {
                    Modifier
                }
            )
    ) {
    BasicTextField(
        value = value,
        readOnly = readOnly,
        maxLines = Int.MAX_VALUE,
        onTextLayout = { result ->
            layoutHolder[0] = result
            val previous = textLayout
            if (previous == null || previous.layoutInput.text != result.layoutInput.text ||
                previous.size != result.size
            ) {
                textLayout = result
            }
        },
        onValueChange = { next ->
            val previous = value
            if (reading) {
                // Read-only field: the text cannot change, and the
                // reader's selection must never reach the editor's
                // caret state, undo history or autosave. It is reported
                // only as a reading selection (temporary highlighting).
                if (next.text == previous.text) {
                    value = next
                    onReadingSelection(next.selection)
                }
                return@BasicTextField
            }
            if (next.text == previous.text) {
                // Pure caret/selection movement: report it, write nothing.
                value = next
                onSelectionChange(next.selection)
                return@BasicTextField
            }
            val edit = typingEdit(previous, next, block.kind)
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
            lineHeight = (fontSp * lineSpacing).sp,
            // Per-block alignment from the block's data; START follows the writing
            // direction, so an Arabic paragraph aligns right without being told to.
            textAlign = when (BlockAlignCodec.parseOrNull(block.data) ?: defaultAlign) {
                BlockAlign.START -> androidx.compose.ui.text.style.TextAlign.Start
                BlockAlign.CENTER -> androidx.compose.ui.text.style.TextAlign.Center
                BlockAlign.END -> androidx.compose.ui.text.style.TextAlign.End
                BlockAlign.JUSTIFY -> androidx.compose.ui.text.style.TextAlign.Justify
            }
        ),
        // No blinking caret while reading: selection handles are the
        // only marks, and they belong to the reader, not the editor.
        cursorBrush = SolidColor(
            if (reading) Color.Transparent else textColor
        ),
        visualTransformation = remember(transformation, tempHighlights) {
            if (tempHighlights.isEmpty()) {
                transformation
            } else {
                TempHighlightTransformation(transformation, tempHighlights)
            }
        },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Default
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            // The same 2dp start padding as every sibling block, toggle or not: a
            // toggle header's chevron starts where a sibling line's text starts, its
            // body one level deeper (drawn indent in RichText), a nested header where
            // its parent's body text starts. The 40dp marker target overlays the
            // chevron from there; it must not shift the whole block right.
            .padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
            .then(doubleTap)
            .then(
                if (bringIntoView != null) Modifier.bringIntoViewRequester(bringIntoView)
                else Modifier
            )
            .focusRequester(requester)
            .onFocusChanged { state ->
                if (state.isFocused) {
                    if (reading) {
                        onReadingSelection(value.selection)
                    } else {
                        onFocused()
                        onSelectionChange(value.selection)
                    }
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    event.key == Key.Escape -> onEscape()
                    event.key == Key.Tab && !reading -> onTabKey(event.isShiftPressed)
                    event.key == Key.Backspace && value.text.isEmpty() -> {
                        onBackspaceInEmpty()
                        true
                    }
                    else -> false
                }
            }
    )
        // One continuous rule over each divider line, wherever it sits in the block:
        // the stored row collapsed to a single placeholder in the text, so the rule
        // is drawn here at that line's real laid-out height and can never wrap. It
        // thickens and takes the accent colour while the caret/selection is on the
        // divider, so the object reads as selected.
        val layout = textLayout
        if (layout != null && dividerLines.isNotEmpty()) {
            val density = LocalDensity.current
            val originY = with(density) { 4.dp.toPx() }
            val dividerKeyboard = LocalSoftwareKeyboardController.current
            dividerLines.forEach { divider ->
                if (divider.visibleOffset < layout.layoutInput.text.length) {
                    val line = layout.getLineForOffset(divider.visibleOffset)
                    val lineTop = originY + layout.getLineTop(line)
                    val lineBottom = originY + layout.getLineBottom(line)
                    val centerY = (lineTop + lineBottom) / 2f
                    // While reading the rule is content only: the
                    // reader's selection never dresses it as a selected
                    // object.
                    val active = !reading &&
                        value.selection.min <= divider.origEnd &&
                        value.selection.max >= divider.origStart
                    val wholeSelected = !reading &&
                        com.blife_os.bisto.core.DividerObject.isWholeSelected(
                            value.text,
                            value.selection.min,
                            value.selection.max
                        ) && value.selection.min == divider.origStart
                    key(divider.startLine) {
                        HorizontalDivider(
                            modifier = Modifier
                                .offset { IntOffset(0, centerY.roundToInt()) }
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            thickness = when {
                                wholeSelected -> 3.dp
                                active -> 2.dp
                                else -> 1.dp
                            },
                            color = if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                textColor.copy(alpha = 0.45f)
                            }
                        )
                        // The divider is one object: tapping its rule
                        // selects the whole stored line (never a caret
                        // inside it), tapping elsewhere moves the caret
                        // and clears that selection natively, and
                        // Delete/Backspace then remove it whole through
                        // the ordinary typing path. The overlay is the
                        // TalkBack target too, with a delete action.
                        val dividerLabel = stringResource(
                            if (wholeSelected) {
                                R.string.object_divider_selected
                            } else {
                                R.string.object_divider
                            }
                        )
                        val selectLabel =
                            stringResource(R.string.object_divider_select)
                        val deleteLabel =
                            stringResource(R.string.object_divider_delete)
                        val highlight = MaterialTheme.colorScheme.primary
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(0, lineTop.roundToInt()) }
                                .fillMaxWidth()
                                .height(
                                    with(density) {
                                        (lineBottom - lineTop).toDp()
                                    }
                                )
                                .then(
                                    if (wholeSelected) {
                                        Modifier.background(
                                            highlight.copy(alpha = 0.16f)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .then(
                                    if (readOnly) Modifier else Modifier.semantics {
                                    contentDescription = dividerLabel
                                    onClick(selectLabel) {
                                        val selection = TextRange(
                                            divider.origStart,
                                            divider.origEnd
                                        )
                                        value = value.copy(
                                            selection = selection
                                        )
                                        onSelectionChange(selection)
                                        runCatching { requester.requestFocus() }
                                        true
                                    }
                                    customActions = listOf(
                                        CustomAccessibilityAction(deleteLabel) {
                                            val edit = com.blife_os.bisto.core
                                                .DividerObject.deleteAt(
                                                    value.text,
                                                    divider.origStart
                                                )
                                            if (edit != null) {
                                                emit(
                                                    TextFieldValue(
                                                        edit.text,
                                                        TextRange(
                                                            edit.selectionStart
                                                        )
                                                    )
                                                )
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                    )
                                    }
                                )
                                .clickable(
                                    interactionSource = remember {
                                        MutableInteractionSource()
                                    },
                                    indication = null,
                                    enabled = !readOnly
                                ) {
                                    val selection = TextRange(
                                        divider.origStart,
                                        divider.origEnd
                                    )
                                    value = value.copy(selection = selection)
                                    onSelectionChange(selection)
                                    runCatching { requester.requestFocus() }
                                    dividerKeyboard?.show()
                                }
                        )
                    }
                }
            }
        }
        // The tappable chevrons, centred on each marker glyph's real laid-out position.
        // The field's content origin inside this box is the same 2dp start padding
        // every sibling block has (on the right in RTL, where the layout's own
        // coordinates already run from the left) plus the 4dp vertical padding.
        if (layout != null && toggleMarkers.isNotEmpty()) {
            val density = LocalDensity.current
            val buttonPx = with(density) { 40.dp.toPx() }
            val originX = with(density) { 2.dp.toPx() }
            val originY = with(density) { 4.dp.toPx() }
            val totalWidthPx = layout.size.width + with(density) { 4.dp.toPx() }
            toggleMarkers.forEach { marker ->
                if (marker.visibleOffset < layout.layoutInput.text.length) {
                    val glyph = layout.getBoundingBox(marker.visibleOffset)
                    val centerX = originX + glyph.center.x
                    val centerY = originY + glyph.center.y
                    val left = (centerX - buttonPx / 2).coerceIn(
                        0f,
                        (totalWidthPx - buttonPx).coerceAtLeast(0f)
                    )
                    val top = (centerY - buttonPx / 2).coerceAtLeast(0f)
                    key(marker.startLine) {
                        ToggleMarkerButton(
                            marker = marker,
                            leftPx = left.roundToInt(),
                            topPx = top.roundToInt(),
                            chevronDxPx = (centerX - (left + buttonPx / 2)).roundToInt(),
                            chevronDyPx = (centerY - (top + buttonPx / 2)).roundToInt(),
                            textColor = textColor,
                            readOnly = readOnly,
                            onClick = { flipToggle(marker) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * One toggle's marker: a comfortable 40dp round target with a chevron drawn a little
 * larger than the body text. The chevron points toward the writing direction when
 * collapsed and rotates down when expanded, so the state reads at a glance. It never
 * takes focus, so tapping it cannot dismiss the keyboard or move the caret.
 */
@Composable
private fun ToggleMarkerButton(
    marker: ToggleMarker,
    leftPx: Int,
    topPx: Int,
    chevronDxPx: Int,
    chevronDyPx: Int,
    textColor: Color,
    readOnly: Boolean,
    onClick: () -> Unit
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val rotation by animateFloatAsState(
        targetValue = when {
            !marker.collapsed -> 90f
            rtl -> 180f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 200),
        label = "toggleChevron"
    )
    val label = stringResource(R.string.a11y_editor_toggle) +
        if (marker.title.isNotBlank()) ", " + marker.title else ""
    val actionLabel = stringResource(
        if (marker.collapsed) R.string.crash_show else R.string.vault_hide
    )
    Box(
        modifier = Modifier
            .offset { IntOffset(leftPx, topPx) }
            .size(40.dp)
            .clip(CircleShape)
            .focusProperties { canFocus = false }
            .semantics { contentDescription = label }
            .clickable(
                enabled = !readOnly,
                onClickLabel = actionLabel,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .offset { IntOffset(chevronDxPx, chevronDyPx) }
                .size(20.dp)
                .graphicsLayer { rotationZ = rotation }
        ) {
            val path = Path().apply {
                moveTo(size.width * 0.38f, size.height * 0.22f)
                lineTo(size.width * 0.64f, size.height * 0.50f)
                lineTo(size.width * 0.38f, size.height * 0.78f)
            }
            drawPath(
                path = path,
                color = textColor,
                style = Stroke(
                    width = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

private val ENTER_AFTER = TextEdit("", -1, -1)

/**
 * What one keystroke should become in a block, or null for "exactly as typed".
 * [ENTER_AFTER] means Enter at the end of a plain block: start the next block.
 */
private fun typingEdit(
    previous: TextFieldValue,
    next: TextFieldValue,
    blockKind: String = ""
): TextEdit? {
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

    // Deleting part of a mention token deletes the mention whole, never
    // leaving half a token behind as litter in the text.
    if (next.text.length < previous.text.length) {
        com.blife_os.bisto.core.Mentions.deletionEdit(previous.text, next.text)
            ?.let { return it }
    }

    // Backspace inside an empty pair removes both halves, not just the one the keyboard took.
    if (next.text.length == previous.text.length - 1 && !hadSelection) {
        Delimiters.deletePair(previous.text, previous.selection.start)?.let { return it }
    }

    // Markdown by typing: # ## ### - * • ° 1. - [ ] > --- convert as they are typed,
    // Enter continues lists/checklists/quotes, Backspace at the visible start reverts.
    val startedLine = next.text.length == previous.text.length + 1 &&
        caret > 0 && next.text[caret - 1] == '\n'
    val kind = runCatching {
        com.blife_os.bisto.core.BlockSplit.Kind.valueOf(blockKind)
    }.getOrNull()
    MarkdownTyping.onTextChanged(previous.text, next.text, caret, kind)?.let { return it.edit }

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
    /** The crop window from block data, or null for the whole picture. */
    crop: com.blife_os.bisto.core.CropRect? = null,
    onCropChange: (com.blife_os.bisto.core.CropRect?) -> Unit = {},
    onWider: () -> Unit,
    onNarrower: () -> Unit,
    onAlign: (ImageAlign) -> Unit,
    onAlt: (String) -> Unit,
    onRelink: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRemove: () -> Unit,
    /** Contextual editing (Phase 4): this image is the selected object. */
    selected: Boolean = false,
    readOnly: Boolean = false,
    longPressEnabled: Boolean = true,
    longPressDurationMs: Long? = null,
    onSelectRequest: () -> Unit = {},
    onLongPressSelect: () -> Unit = onSelectRequest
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
    var cropping by remember { mutableStateOf(false) }
    val shown = picture
    // No persistent toolbar: a normal tap on the image does nothing,
    // long-press (or the TalkBack action / menu button when long-press
    // is off) selects it and only then do its controls appear below.
    Box(Modifier.fillMaxWidth()) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (selected) {
                    Modifier
                        .border(
                            2.dp, objectSelectionColor(),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(2.dp)
                } else {
                    Modifier
                }
            )
            .objectLongPress(
                enabled = longPressEnabled && !readOnly,
                durationMs = longPressDurationMs
            ) {
                onLongPressSelect()
            }
            .then(
                if (readOnly) {
                    Modifier
                } else {
                    Modifier.objectEditAction(
                        label = objectEditLabel(isTable = false),
                        selectedLabel = if (selected) {
                            stringResource(R.string.object_image_selected)
                        } else {
                            null
                        },
                        onSelect = onSelectRequest
                    )
                }
            )
    ) {
        if (shown != null) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = when (align) {
                    ImageAlign.START -> androidx.compose.ui.Alignment.CenterStart
                    ImageAlign.CENTER -> androidx.compose.ui.Alignment.Center
                    ImageAlign.END -> androidx.compose.ui.Alignment.CenterEnd
                }
            ) {
                // The crop window is drawn, never applied to the file:
                // the canvas copies exactly that rectangle of the
                // bitmap into a box of the window's displayed shape.
                val imageAspect = shown.width.toFloat() /
                    shown.height.toFloat().coerceAtLeast(1f)
                val window = com.blife_os.bisto.core.ImageCrop.pixelRect(
                    crop, shown.width, shown.height
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(scale)
                        .padding(vertical = 4.dp)
                        .aspectRatio(
                            com.blife_os.bisto.core.ImageCrop
                                .displayAspect(crop, imageAspect)
                        )
                        .semantics {
                            contentDescription = alt
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawImage(
                            image = shown,
                            srcOffset = IntOffset(window.left, window.top),
                            srcSize = IntSize(window.width, window.height),
                            dstSize = IntSize(
                                size.width.toInt().coerceAtLeast(1),
                                size.height.toInt().coerceAtLeast(1)
                            )
                        )
                    }
                }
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
                // Read-only (frozen preview or Reading Mood): the
                // placeholder is content; relink/delete never appear.
                if (!readOnly) Row {
                    TextButton(onClick = onRelink) {
                        Text(stringResource(R.string.image_relink))
                    }
                    TextButton(onClick = onRemove) {
                        Text(stringResource(R.string.common_delete))
                    }
                }
            }
        }
        if (selected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TextButton(onClick = onRelink) {
                    Text(stringResource(R.string.image_replace))
                }
                TextButton(onClick = onNarrower) {
                    Text(stringResource(R.string.image_narrower))
                }
                TextButton(onClick = onWider) {
                    Text(stringResource(R.string.image_wider))
                }
                TextButton(onClick = { onAlign(ImageAlign.START) }) {
                    Text(stringResource(R.string.image_align_start))
                }
                TextButton(onClick = { onAlign(ImageAlign.CENTER) }) {
                    Text(stringResource(R.string.image_align_center))
                }
                TextButton(onClick = { onAlign(ImageAlign.END) }) {
                    Text(stringResource(R.string.image_align_end))
                }
                TextButton(onClick = { editingAlt = true }) {
                    Text(stringResource(R.string.image_alt_edit))
                }
                TextButton(onClick = { cropping = true }) {
                    Text(stringResource(R.string.image_crop))
                }
                TextButton(onClick = onUp) {
                    Text(stringResource(R.string.a11y_move_up))
                }
                TextButton(onClick = onDown) {
                    Text(stringResource(R.string.a11y_move_down))
                }
                TextButton(onClick = onRemove) {
                    Text(
                        stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
    if (!readOnly && !longPressEnabled && !selected) {
        ObjectMenuButton(
            label = objectEditLabel(isTable = false),
            onClick = onSelectRequest,
            modifier = Modifier.align(androidx.compose.ui.Alignment.TopEnd)
        )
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
    if (cropping && shown != null) {
        ImageCropDialog(
            bitmap = shown,
            initial = crop,
            onDismiss = { cropping = false },
            onDone = { next ->
                cropping = false
                onCropChange(next)
            }
        )
    }
}

/**
 * The crop editor: the whole picture with a draggable window over it.
 * Edge handles move one edge, dragging inside the window moves the
 * window, and the preset chips (Full / Square / ratios) are the
 * non-drag alternative. Nothing is written until Done; Cancel and
 * dismiss leave the stored crop exactly as it was, and Clear crop
 * removes it. The picture file itself is never modified.
 */
@Composable
private fun ImageCropDialog(
    bitmap: androidx.compose.ui.graphics.ImageBitmap,
    initial: com.blife_os.bisto.core.CropRect?,
    onDismiss: () -> Unit,
    onDone: (com.blife_os.bisto.core.CropRect?) -> Unit
) {
    var draft by remember(initial) {
        mutableStateOf(
            initial?.let { com.blife_os.bisto.core.ImageCrop.sanitise(it) }
                ?: com.blife_os.bisto.core.ImageCrop.FULL
        )
    }
    val imageAspect = bitmap.width.toFloat() /
        bitmap.height.toFloat().coerceAtLeast(1f)
    val frameColor = MaterialTheme.colorScheme.primary
    val handleLabel = stringResource(R.string.image_crop_handle)
    // Gesture detectors below are keyed by edge/size, so they outlive
    // the draft they were composed with: read it through
    // rememberUpdatedState or every drag after the first would start
    // from the opening crop (the column-resize bug class).
    val latestDraft by rememberUpdatedState(draft)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.image_crop_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.image_crop_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(10.dp))
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(imageAspect)
                ) {
                    val boxWidth = maxWidth
                    val boxHeight = maxHeight
                    var boxPx by remember { mutableStateOf(IntSize.Zero) }
                    androidx.compose.foundation.Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { boxPx = it }
                    )
                    // Dim everything outside the window; stroke the frame.
                    Canvas(Modifier.fillMaxSize()) {
                        val left = draft.left * size.width
                        val top = draft.top * size.height
                        val right = draft.right * size.width
                        val bottom = draft.bottom * size.height
                        val dim = Color.Black.copy(alpha = 0.45f)
                        drawRect(dim, Offset(0f, 0f), Size(size.width, top))
                        drawRect(
                            dim, Offset(0f, bottom),
                            Size(size.width, size.height - bottom)
                        )
                        drawRect(dim, Offset(0f, top), Size(left, bottom - top))
                        drawRect(
                            dim, Offset(right, top),
                            Size(size.width - right, bottom - top)
                        )
                        drawRect(
                            frameColor, Offset(left, top),
                            Size(right - left, bottom - top),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                    // Drag inside the window to move it.
                    Box(
                        modifier = Modifier
                            .offset(
                                x = boxWidth * draft.left,
                                y = boxHeight * draft.top
                            )
                            .width(boxWidth * draft.width)
                            .height(boxHeight * draft.height)
                            .pointerInput(boxPx) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    if (boxPx.width > 0 && boxPx.height > 0) {
                                        draft = com.blife_os.bisto.core
                                            .ImageCrop.move(
                                                latestDraft,
                                                drag.x / boxPx.width,
                                                drag.y / boxPx.height
                                            )
                                    }
                                }
                            }
                    )
                    // One handle per edge, centred on the edge.
                    val handleDp = 32.dp
                    @Composable
                    fun EdgeHandle(
                        edge: com.blife_os.bisto.core.ImageCrop.Edge,
                        centreX: Float,
                        centreY: Float
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(
                                    x = boxWidth * centreX - handleDp / 2,
                                    y = boxHeight * centreY - handleDp / 2
                                )
                                .size(handleDp)
                                .semantics {
                                    contentDescription = handleLabel
                                }
                                .pointerInput(edge, boxPx) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        if (boxPx.width > 0 &&
                                            boxPx.height > 0
                                        ) {
                                            val delta = when (edge) {
                                                com.blife_os.bisto.core
                                                    .ImageCrop.Edge.LEFT,
                                                com.blife_os.bisto.core
                                                    .ImageCrop.Edge.RIGHT ->
                                                    drag.x / boxPx.width
                                                com.blife_os.bisto.core
                                                    .ImageCrop.Edge.TOP,
                                                com.blife_os.bisto.core
                                                    .ImageCrop.Edge.BOTTOM ->
                                                    drag.y / boxPx.height
                                            }
                                            draft = com.blife_os.bisto.core
                                                .ImageCrop.moveEdge(
                                                    latestDraft, edge, delta
                                                )
                                        }
                                    }
                                },
                            contentAlignment =
                                androidx.compose.ui.Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(frameColor)
                                    .border(
                                        2.dp,
                                        MaterialTheme.colorScheme.surface,
                                        CircleShape
                                    )
                            )
                        }
                    }
                    val midX = (draft.left + draft.right) / 2f
                    val midY = (draft.top + draft.bottom) / 2f
                    EdgeHandle(
                        com.blife_os.bisto.core.ImageCrop.Edge.LEFT,
                        draft.left, midY
                    )
                    EdgeHandle(
                        com.blife_os.bisto.core.ImageCrop.Edge.RIGHT,
                        draft.right, midY
                    )
                    EdgeHandle(
                        com.blife_os.bisto.core.ImageCrop.Edge.TOP,
                        midX, draft.top
                    )
                    EdgeHandle(
                        com.blife_os.bisto.core.ImageCrop.Edge.BOTTOM,
                        midX, draft.bottom
                    )
                }
                Spacer(Modifier.size(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val presets: List<Pair<String, Float?>> = listOf(
                        stringResource(R.string.image_crop_full) to null,
                        stringResource(R.string.image_crop_square) to 1f,
                        "4:3" to 4f / 3f,
                        "16:9" to 16f / 9f,
                        "3:4" to 3f / 4f,
                        "9:16" to 9f / 16f
                    )
                    presets.forEach { (label, ratio) ->
                        androidx.compose.material3.FilterChip(
                            selected = ratio == null && draft.isFull,
                            onClick = {
                                draft = com.blife_os.bisto.core.ImageCrop
                                    .preset(draft, ratio, imageAspect)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDone(if (draft.isFull) null else draft)
            }) { Text(stringResource(R.string.table_done)) }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    TextButton(onClick = { onDone(null) }) {
                        Text(stringResource(R.string.image_crop_clear))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        }
    )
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
    onRemove: () -> Unit,
    /** Reading/frozen: the label is content, its controls never show. */
    readOnly: Boolean = false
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
        if (!readOnly) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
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
