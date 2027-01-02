package com.blife_os.bisto.ui.roadmap

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ArrowGeometry
import com.blife_os.bisto.core.ArrowShape
import com.blife_os.bisto.core.MapRows
import com.blife_os.bisto.core.MapSize
import com.blife_os.bisto.core.BlockOwner
import com.blife_os.bisto.core.MapStep
import com.blife_os.bisto.core.RoadmapPeople
import com.blife_os.bisto.core.FillStyle
import com.blife_os.bisto.core.MapBlockKind
import com.blife_os.bisto.core.MapPlacement
import com.blife_os.bisto.core.Medal
import com.blife_os.bisto.core.RoadmapMath
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.RoadmapBlockEntity
import com.blife_os.bisto.data.entity.RoadmapEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.rememberImagePicker
import com.blife_os.bisto.ui.components.UriImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private fun dayLabel(millis: Long?): String {
    if (millis == null || millis == 0L) return "—"
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
}

private fun medalColor(medal: Medal): Color = when (medal) {
    Medal.BRONZE -> Color(0xFFCD7F32)
    Medal.SILVER -> Color(0xFFC0C6CF)
    Medal.GOLD -> Color(0xFFE3B341)
    Medal.DIAMOND -> Color(0xFF9FE7F5)
    Medal.NONE -> Color(0xFF7AA2FF)
}

private val palette = listOf(
    0xFF7AA2FF, 0xFF57C88A, 0xFFE7B24B, 0xFFE4574F,
    0xFF9B7BE0, 0xFF3FB3A6, 0xFFCD9575, 0xFFC9D1DC
)

/**
 * The map: a stack of steps, each one big or a pair of small ones, placed left, centre or right,
 * joined by an arrow, with a box that fills up as the work inside it gets done, and a full-width
 * finish line in the metal the user picked.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoadmapMapScreen(
    roadmapId: Long,
    onBack: () -> Unit,
    onOpenBlock: (Long) -> Unit,
    viewModel: RoadmapViewModel = viewModel()
) {
    val roadmaps by viewModel.roadmaps.collectAsStateWithLifecycle()
    val allBlocks by viewModel.blocks.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val everyone by viewModel.people.collectAsStateWithLifecycle()
    val allEdges by viewModel.edges.collectAsStateWithLifecycle()
    val allLinks by viewModel.links.collectAsStateWithLifecycle()
    val roadmap = roadmaps.firstOrNull { it.id == roadmapId }
    val blocks = remember(allBlocks, roadmapId) {
        allBlocks.filter { it.roadmapId == roadmapId }.sortedBy { it.position }
    }
    val itemsByBlock = remember(items) { items.groupBy { it.blockId } }
    val percentOf: (Long) -> Double? = { id ->
        RoadmapMath.blockPercent(itemsByBlock[id].orEmpty().map { it.done to it.weight })
    }
    val roadmapEdges = remember(allEdges, roadmapId) { allEdges.filter { it.roadmapId == roadmapId } }
    val linked = remember(allLinks, everyone, roadmapId) {
        allLinks.filter { it.roadmapId == roadmapId }
            .mapNotNull { link -> everyone.firstOrNull { it.id == link.personId } }
    }
    // Who did what: the roadmap's own percentage ignores it, this is the second reading.
    val shares = remember(blocks, itemsByBlock) {
        RoadmapPeople.shares(
            blocks.map { block ->
                BlockOwner(
                    id = block.id,
                    personId = block.byPersonId,
                    done = (percentOf(block.id) ?: 0.0) >= 99.5
                )
            }
        )
    }

    // Work mode is a property of the roadmap itself: it survives leaving the map, and nothing can
    // be added, renamed, moved or deleted while it is on. Only the interactive lines still answer.
    val workMode = roadmap?.workMode == true
    // A roadmap imported as Restricted can be worked but not redesigned: its levels, their places
    // and sizes, its arrows and its conditions stay as they came. Editing is off for it, always.
    val restricted = roadmap?.restricted == true
    val editMode = !workMode && !restricted
    var settingsOpen by remember { mutableStateOf(false) }
    var statsOpen by remember { mutableStateOf(false) }
    var appearanceOpen by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    // The arrow between two steps, while he is choosing its shape.
    var arrowEditing by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var editing by remember { mutableStateOf<RoadmapBlockEntity?>(null) }
    var addingStep by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(roadmapId) { entered = true }

    if (appearanceOpen && roadmap != null) {
        RoadmapAppearanceScreen(
            roadmap = roadmap!!,
            onSave = { viewModel.updateRoadmap(it) },
            onBack = { appearanceOpen = false }
        )
        return
    }

    if (statsOpen) {
        val stats = remember(items, blocks) {
            com.blife_os.bisto.core.RoadmapStatsMath.compute(
                blocks = blocks.map { block ->
                    Triple(
                        block.id,
                        block.title,
                        itemsByBlock[block.id].orEmpty().map { line ->
                            Triple(
                                com.blife_os.bisto.core.ItemKind.entries
                                    .firstOrNull { it.name == line.kind } ?: com.blife_os.bisto.core.ItemKind.TODO,
                                line.done,
                                line.numberValue
                            )
                        }
                    )
                },
                items = items.map { line ->
                    com.blife_os.bisto.core.ItemSnapshot(
                        title = line.title,
                        levelTitle = blocks.firstOrNull { it.id == line.blockId }?.title.orEmpty(),
                        kind = com.blife_os.bisto.core.ItemKind.entries
                            .firstOrNull { it.name == line.kind } ?: com.blife_os.bisto.core.ItemKind.TODO,
                        done = line.done,
                        weight = line.weight,
                        target = line.target,
                        current = line.current,
                        resultValue = line.resultValue,
                        doneAt = line.doneAt
                    )
                }
            )
        }
        RoadmapStatsScreen(stats = stats, onBack = { statsOpen = false })
        return
    }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = roadmap?.name ?: stringResource(R.string.side_roadmap),
                subtitle = roadmap?.tag?.ifBlank { null },
                onBack = onBack,
                extraActions = {
                    // One switch between the two ways of using the map, and it says which one is on.
                    TextButton(onClick = { roadmap?.let { viewModel.setWorkMode(it, !it.workMode) } }) {
                        Icon(
                            if (editMode) Icons.Filled.Check else Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (editMode) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(
                                if (editMode) R.string.roadmap_mode_edit else R.string.roadmap_mode_work
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (editMode) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { statsOpen = true }) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = stringResource(R.string.roadmap_stats),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (editMode) {
                        IconButton(onClick = { settingsOpen = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.roadmap_settings))
                        }
                    }
                }
            )
        },
        containerColor = roadmap?.outerColor?.let { Color(it) } ?: Color.Transparent,
        floatingActionButton = {
            if (editMode) {
                ExtendedFloatingActionButton(
                    onClick = { addingStep = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = {
                        Text(
                            text = stringResource(R.string.roadmap_block_add),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
        }
    ) { padding ->
        if (roadmap == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        val context = androidx.compose.ui.platform.LocalContext.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(roadmap?.innerColor?.let { Color(it) } ?: Color.Transparent)
        ) {
            // The picture is the inner area's alone: the colour outside it never changes with it.
            roadmap?.innerImage?.takeIf { it.isNotBlank() }?.let { stored ->
                com.blife_os.bisto.ui.notes.NoteImages.resolve(context, stored)?.let { file ->
                    com.blife_os.bisto.ui.components.UriImage(
                        uri = android.net.Uri.fromFile(file).toString(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                }
            }
            val width = maxWidth
            val height = maxHeight
            val bigW = width * 0.5f
            val smallW = width * 0.36f
            // He asked for half the width and 40% of the screen's height, and it is adjustable
            // per block from the block editor.
            fun bigHeight(block: RoadmapBlockEntity): Dp =
                (height * (block.heightPercent.toFloat() / 100f)).coerceIn(120.dp, height * 0.7f)
            val smallH = (height * 0.24f).coerceIn(110.dp, height * 0.35f)

            // A pair of small blocks shares one row; everything else stands alone; a pinned note
            // or picture floats and takes no row at all.
            val isPinned: (RoadmapBlockEntity) -> Boolean = { it.xPercent >= 0.0 && it.yPercent >= 0.0 }
            val pinned = remember(blocks) { blocks.filter(isPinned) }
            // Only the lines of this roadmap, and only the kinds that can be hung.
            val pinnedItems = remember(items, blocks) {
                val blockIds = blocks.map { it.id }.toSet()
                items.filter {
                    it.blockId in blockIds && it.xPercent >= 0.0 && it.yPercent >= 0.0 &&
                        (it.kind == "SHEET" || it.kind == "NOTE")
                }
            }
            val rows = remember(blocks) {
                val steps = blocks.map { block ->
                    MapStep(
                        id = block.id,
                        size = MapSize.entries.firstOrNull { it.name == block.size } ?: MapSize.BIG,
                        pinned = isPinned(block)
                    )
                }
                MapRows.rows(steps).map { row ->
                    row.mapNotNull { id -> blocks.firstOrNull { it.id == id } }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = com.blife_os.bisto.ui.shell.ShellMetrics.FabClearance)
            ) {
                rows.forEachIndexed { rowIndex, row ->
                    if (rowIndex > 0) {
                        val previous = rows[rowIndex - 1]
                        // The shape belongs to the arrow that leaves the block ABOVE, not to the
                        // block below it, and a real edge wins over the block's own default.
                        val above = previous.first()
                        val below = row.first()
                        val edge = roadmapEdges.firstOrNull { it.fromId == above.id && it.toId == below.id }
                        val aboveHeight = if (previous.size == 2) smallH else bigHeight(above)
                        val belowHeight = if (row.size == 2) smallH else bigHeight(below)
                        // The line runs from the middle of the card above to the middle of the card
                        // below, so it starts and ends inside them instead of touching their edges.
                        val reach = minOf(aboveHeight, belowHeight) / 2
                        ArrowRow(
                            from = centers(previous),
                            to = centers(row),
                            shape = ArrowShape.entries.firstOrNull { it.name == (edge?.shape ?: above.arrowShape) }
                                ?: ArrowShape.STRAIGHT,
                            color = Color(above.colorArgb).copy(alpha = 0.75f),
                            overlap = reach,
                            onTap = if (editMode) ({
                                // Changing the arrow writes to the edge that owns it, making that
                                // edge real when the two blocks did not have one yet.
                                arrowEditing = above.id to below.id
                            }) else null
                        )
                    }
                    AnimatedVisibility(
                        visible = entered,
                        enter = fadeIn(tween(420, delayMillis = rowIndex * 160)) +
                            slideInVertically(
                                animationSpec = tween(720, delayMillis = rowIndex * 160),
                                initialOffsetY = { -it }
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = arrangementFor(row.first().placement),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { block ->
                                val percent = percentOf(block.id)
                                MapBlock(
                                    block = block,
                                    percent = percent,
                                    items = itemsByBlock[block.id].orEmpty(),
                                    showItems = true,
                                    workMode = workMode,
                                    width = if (row.size == 2) smallW else bigW,
                                    height = if (row.size == 2) smallH else bigHeight(block),
                                    onToggle = { item -> viewModel.toggleItem(item) },
                                    onBump = { item, by -> viewModel.bumpCounter(item, by) },
                                    onPercent = { item, value -> viewModel.setPercent(item, value) },
                                    // Tapping a step opens what is inside it, in both modes. Its
                                    // own settings live behind the small pencil on the card.
                                    onClick = { onOpenBlock(block.id) },
                                    onEdit = if (editMode) ({ editing = block }) else null
                                )
                            }
                        }
                    }
                }
                if (pinned.isNotEmpty()) {
                    // The floating ones take no room in the path; they are drawn over it below.
                    Spacer(Modifier.size(1.dp))
                }
                if (blocks.isEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                        Text(
                            text = stringResource(R.string.roadmap_map_empty),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.roadmap_map_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            // A sheet or a note line hung on the map, dragged by the same pin as a pinned note.
            pinnedItems.forEach { line ->
                PinnedLineCard(
                    item = line,
                    startX = line.xPercent.toFloat().coerceIn(0f, 1f) * width.value,
                    startY = line.yPercent.toFloat().coerceIn(0f, 1f) * height.value,
                    widthDp = (width.value * 0.42f).coerceIn(140f, 240f),
                    canvasWidth = width.value,
                    canvasHeight = height.value,
                    onClick = { onOpenBlock(line.blockId) },
                    onMoved = { xPercent, yPercent -> viewModel.pinItem(line, xPercent, yPercent) }
                )
            }
            // Pinned notes and pictures float over the map, hung on the screen by their pin.
            pinned.forEach { note ->
                PinnedNote(
                    block = note,
                    startX = note.xPercent.toFloat().coerceIn(0f, 1f) * width.value,
                    startY = note.yPercent.toFloat().coerceIn(0f, 1f) * height.value,
                    widthDp = (width.value * 0.36f).coerceIn(120f, 220f),
                    canvasWidth = width.value,
                    canvasHeight = height.value,
                    onClick = { if (editMode) editing = note else onOpenBlock(note.id) },
                    onMoved = { xPercent, yPercent -> viewModel.pinBlock(note, xPercent, yPercent) }
                )
            }
        }
    }

    if (settingsOpen && roadmap != null) {
        RoadmapSettingsDialog(
            roadmap = roadmap,
            linked = linked,
            candidates = everyone.filter { person -> linked.none { it.id == person.id } },
            shares = shares,
            onLink = { personId -> viewModel.linkPerson(roadmapId, personId) },
            onUnlink = { personId -> viewModel.unlinkPerson(roadmapId, personId) },
            onDismiss = { settingsOpen = false },
            onSave = { viewModel.updateRoadmap(it); settingsOpen = false },
            onAppearance = { settingsOpen = false; appearanceOpen = true },
            onExport = { settingsOpen = false; exporting = true },
            onDelete = { viewModel.deleteRoadmap(roadmap); settingsOpen = false; onBack() }
        )
    }

    arrowEditing?.let { (fromId, toId) ->
        val currentShape = roadmapEdges.firstOrNull { it.fromId == fromId && it.toId == toId }?.shape
            ?: blocks.firstOrNull { it.id == fromId }?.arrowShape
            ?: "STRAIGHT"
        AlertDialog(
            onDismissRequest = { arrowEditing = null },
            title = { Text(stringResource(R.string.roadmap_arrow_shape)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.roadmap_arrow_shape_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(8.dp))
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                    ) {
                        ArrowShape.entries.forEach { option ->
                            androidx.compose.material3.FilterChip(
                                selected = currentShape == option.name,
                                onClick = {
                                    viewModel.setArrowShape(roadmapId, fromId, toId, option.name)
                                    arrowEditing = null
                                },
                                label = { Text(arrowLabel(option), maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { arrowEditing = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (exporting && roadmap != null) {
        RoadmapExportDialog(roadmap = roadmap!!, viewModel = viewModel, onDismiss = { exporting = false })
    }

    if (addingStep) {
        AddStepDialog(
            onDismiss = { addingStep = false },
            onPick = { kind, small -> viewModel.addBlock(roadmapId, kind.name, small); addingStep = false }
        )
    }

    if (editing != null) {
        BlockEditorDialog(
            block = editing!!,
            onOpenContents = {
                val id = editing!!.id
                editing = null
                onOpenBlock(id)
            },
            linkedPeople = linked,
            onDismiss = { editing = null },
            onSave = { viewModel.updateBlock(it); editing = null },
            onDelete = { viewModel.deleteBlock(editing!!); editing = null }
        )
    }
}

private fun arrangementFor(placement: String) = when (placement) {
    MapPlacement.LEFT.name -> Arrangement.Start
    MapPlacement.RIGHT.name -> Arrangement.End
    else -> Arrangement.Center
}

/**
 * Where each block's centre sits, as a share of the map's width (0..1), so an arrow knows where to
 * start and finish. A share, not a dp value: the canvas that draws the arrow works in pixels, and
 * mixing the two is what put the whole arrow column to the left of the cards.
 */
private fun centers(row: List<RoadmapBlockEntity>): List<Float> {
    return if (row.size >= 2) {
        val placement = row.first().placement
        when (placement) {
            MapPlacement.LEFT.name -> listOf(0.18f, 0.54f)
            MapPlacement.RIGHT.name -> listOf(0.46f, 0.82f)
            else -> listOf(0.32f, 0.68f)
        }
    } else {
        listOf(
            when (row.first().placement) {
                MapPlacement.LEFT.name -> 0.25f
                MapPlacement.RIGHT.name -> 0.75f
                else -> 0.5f
            }
        )
    }
}

/**
 * The arrow between two steps: it leaves the bottom edge of one block and lands on the top edge of
 * the next, drawn point by point along the shape `ArrowGeometry` returns. That is why straight,
 * curved and very curved are three different lines and not three names for the same one.
 */
@Composable
private fun ArrowRow(
    from: List<Float>,
    to: List<Float>,
    shape: ArrowShape,
    color: Color,
    overlap: Dp = 34.dp,
    onTap: (() -> Unit)? = null
) {
    val points = remember(shape) { ArrowGeometry.points(shape) }
    // The strip reaches into both cards by half of the shorter one, so the line begins and ends at
    // their middles. That is what "middle to middle" means on a phone screen.
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .offset(y = -overlap)
            .height(84.dp + overlap * 2)
            .then(if (onTap != null) Modifier.clickable { onTap() } else Modifier)
    ) {
        val h = size.height
        val starts = if (from.size == 1) List(to.size) { from.first() } else from
        to.forEachIndexed { index, endShare ->
            val startShare = starts.getOrElse(index) { starts.last() }
            // A share of the canvas, turned into pixels here and nowhere else.
            val startX = startShare * size.width
            val endX = endShare * size.width
            val path = Path()
            points.forEachIndexed { pointIndex, point ->
                val x = startX + (endX - startX) * point.x
                // The last few pixels are left for the head, so the line never pokes through it.
                val y = point.y * (h - 16f)
                if (pointIndex == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val effect = if (shape == ArrowShape.DASHED) {
                androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            } else null
            drawPath(path, color = color, style = Stroke(width = 6f, pathEffect = effect))
            // A solid head, wide enough to read from arm's length, pointing into the next block.
            val head = Path()
            head.moveTo(endX, h)
            head.lineTo(endX - 15f, h - 20f)
            head.lineTo(endX + 15f, h - 20f)
            head.close()
            drawPath(head, color = color)
        }
    }
}

@Composable
private fun MapBlock(
    block: RoadmapBlockEntity,
    percent: Double?,
    items: List<com.blife_os.bisto.data.entity.RoadmapItemEntity>,
    showItems: Boolean,
    workMode: Boolean,
    width: Dp,
    height: Dp,
    onToggle: (com.blife_os.bisto.data.entity.RoadmapItemEntity) -> Unit = {},
    onBump: (com.blife_os.bisto.data.entity.RoadmapItemEntity, Double) -> Unit = { _, _ -> },
    onPercent: (com.blife_os.bisto.data.entity.RoadmapItemEntity, Double) -> Unit = { _, _ -> },
    onEdit: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val base = Color(block.colorArgb)
    val kind = MapBlockKind.entries.firstOrNull { it.name == block.kind } ?: MapBlockKind.BLOCK
    val medal = Medal.entries.firstOrNull { it.name == block.medal } ?: Medal.NONE
    val isEnd = medal != Medal.NONE
    val fill = animateFloatAsState(
        targetValue = RoadmapMath.fillFraction(percent),
        animationSpec = tween(700),
        label = "fill"
    )
    val style = FillStyle.entries.firstOrNull { it.name == block.fillStyle } ?: FillStyle.PLAIN
    val wave = rememberInfiniteTransition(label = "wave")
    val phase by wave.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    // A checkpoint is a marker, not a box: it sits on the path and says where you are.
    if (kind == MapBlockKind.CHECKPOINT) {
        Row(
            modifier = Modifier
                .width(width * 1.2f)
                .height(54.dp)
                .clip(RoundedCornerShape(27.dp))
                .background(base.copy(alpha = 0.18f))
                .border(1.5.dp, base, RoundedCornerShape(27.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // A station on the path: a star that lights, and grows into place, when it is reached.
            val reached = (percent ?: 0.0) >= 99.5
            val starScale by animateFloatAsState(
                targetValue = if (reached) 1.25f else 1f,
                animationSpec = tween(600),
                label = "star"
            )
            Text(
                text = if (reached) "\u2605" else "\u2606",
                color = if (reached) base else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.scale(starScale)
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = block.title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }

    val shape = RoundedCornerShape(if (isEnd) 22.dp else 18.dp)
    Box(
        modifier = Modifier
            .width(if (isEnd) width * 2f else width)
            .height(height)
            .clip(shape)
            // A container is an open box you stuff things into, not a card: no filled ground and
            // no heavy frame, just a dashed hairline. That is what makes it read as a different
            // thing from a sheet, which is ruled and filled.
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    if (kind == MapBlockKind.CONTAINER) {
                        listOf(Color.Transparent, Color.Transparent)
                    } else {
                        listOf(base.copy(alpha = if (isEnd) 0.34f else 0.20f), base.copy(alpha = 0.05f))
                    }
                )
            )
            .drawBehind {
                if (kind == MapBlockKind.CONTAINER) {
                    drawRoundRect(
                        color = base.copy(alpha = 0.75f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 2.5f,
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                floatArrayOf(14f, 10f)
                            )
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f)
                    )
                }
            }
            .border(
                if (kind == MapBlockKind.CONTAINER) 0.dp else if (isEnd) 2.dp else 1.5.dp,
                if (kind == MapBlockKind.CONTAINER) Color.Transparent else base.copy(alpha = 0.85f),
                shape
            )
            .clickable(onClick = onClick)
    ) {
        if (kind == MapBlockKind.PHOTO && block.imageUri != null) {
            UriImage(
                uri = block.imageUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
            Box(Modifier.fillMaxSize().background(Color(0x66000000)))
        }

        // The box fills from the bottom as the work inside it is done.
        if (kind == MapBlockKind.BLOCK || kind == MapBlockKind.SHEET || isEnd) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(fill.value)
                    .align(Alignment.BottomCenter)
            ) {
                when (style) {
                    FillStyle.PLAIN -> Box(Modifier.fillMaxSize().background(base.copy(alpha = 0.32f)))
                    FillStyle.WATER -> Canvas(Modifier.fillMaxSize()) {
                        val amplitude = size.height.coerceAtMost(26f) * 0.35f
                        val path = Path()
                        path.moveTo(0f, amplitude)
                        var x = 0f
                        while (x <= size.width) {
                            path.lineTo(x, amplitude + amplitude * sin(x / 26f + phase))
                            x += 4f
                        }
                        path.lineTo(size.width, size.height)
                        path.lineTo(0f, size.height)
                        path.close()
                        drawPath(path, base.copy(alpha = 0.38f))
                    }
                    FillStyle.GAS -> Canvas(Modifier.fillMaxSize()) {
                        // Many small bubbles, so the level is readable while it climbs.
                        val bubbles = 26
                        for (index in 0 until bubbles) {
                            val seed = index * 0.61f
                            val x = ((seed * 1.7f) % 1f) * size.width
                            val rise = ((seed * 2.3f + phase / (2f * PI.toFloat())) % 1f)
                            val y = size.height * (1f - rise)
                            val radius = 2.5f + (index % 4) * 1.6f
                            drawCircle(base.copy(alpha = 0.34f), radius, Offset(x, y))
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // The step's name is the biggest thing on the box, and it sits in the middle of it.
            Text(
                text = block.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = if (kind == MapBlockKind.PHOTO) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (block.description.isNotBlank()) {
                Spacer(Modifier.size(6.dp))
                Text(
                    text = block.description,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = if (kind == MapBlockKind.PHOTO) Color.White.copy(alpha = 0.92f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (kind == MapBlockKind.NOTE) 8 else 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // In work mode every step shows its tasks as written lines, so the day can be worked
            // through from the map without opening anything.
            if (showItems && items.isNotEmpty()) {
                Spacer(Modifier.size(6.dp))
                BlockLines(
                    items = items,
                    accent = base,
                    workMode = workMode,
                    onToggle = onToggle,
                    onBump = onBump,
                    onPercent = onPercent
                )
            }
            Spacer(Modifier.weight(1f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    text = stringResource(R.string.roadmap_last_done, dayLabel(block.lastDoneAt)) + " · " +
                        stringResource(R.string.roadmap_last_edit, dayLabel(block.updatedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (kind == MapBlockKind.PHOTO) Color.White.copy(alpha = 0.8f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        // The step's own settings, only while editing: a small pencil, so tapping the card opens
        // what is inside it instead of a dialog.
        if (onEdit != null) {
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(28.dp)
                    .clickable { onEdit() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.roadmap_block_edit),
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (kind != MapBlockKind.NOTE) {
            Text(
                text = RoadmapMath.format(percent),
                style = MaterialTheme.typography.labelMedium,
                color = base,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
            )
        }

        if (isEnd) {
            Text(
                text = "\uD83C\uDF89",
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).scale(1.2f),
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
}

@Composable
private fun RoadmapSettingsDialog(
    roadmap: RoadmapEntity,
    linked: List<PersonEntity> = emptyList(),
    candidates: List<PersonEntity> = emptyList(),
    shares: List<com.blife_os.bisto.core.PersonShare> = emptyList(),
    onLink: (Long) -> Unit = {},
    onUnlink: (Long) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (RoadmapEntity) -> Unit,
    onDelete: () -> Unit,
    onAppearance: () -> Unit = {},
    onExport: () -> Unit = {}
) {
    var name by remember { mutableStateOf(roadmap.name) }
    var tag by remember { mutableStateOf(roadmap.tag) }
    var cover by remember { mutableStateOf(roadmap.coverUri) }
    var confirming by remember { mutableStateOf(false) }
    val pick = rememberImagePicker { uri -> cover = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.roadmap_settings)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // The roadmap's own appearance lives on its own screen, not in this dialog.
                androidx.compose.material3.OutlinedButton(
                    onClick = onAppearance,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.roadmap_appearance)) }
                Spacer(Modifier.size(6.dp))
                androidx.compose.material3.OutlinedButton(
                    onClick = onExport,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.roadmap_blr_export)) }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.roadmap_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text(stringResource(R.string.roadmap_tag)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (cover != null) {
                        UriImage(
                            uri = cover,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                    TextButton(onClick = pick) { Text(stringResource(R.string.roadmap_cover)) }
                    if (cover != null) {
                        TextButton(onClick = { cover = null }) { Text(stringResource(R.string.sheet_cover_remove)) }
                    }
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.roadmap_people_title).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (linked.isEmpty()) {
                    Text(
                        text = stringResource(R.string.roadmap_people_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                linked.forEach { person ->
                    val share = shares.firstOrNull { it.personId == person.id }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(text = person.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            text = "${Math.round(share?.percent ?: 0.0)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(onClick = { onUnlink(person.id) }) { Text("\u00D7") }
                    }
                }
                if (candidates.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.roadmap_people_add),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    candidates.take(6).forEach { person ->
                        TextButton(onClick = { onLink(person.id) }) { Text("+ " + person.name) }
                    }
                }
                Spacer(Modifier.size(10.dp))
                if (confirming) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.roadmap_delete), color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    TextButton(onClick = { confirming = true }) {
                        Text(stringResource(R.string.roadmap_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(roadmap.copy(name = name.trim(), tag = tag.trim(), coverUri = cover)) }) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun BlockEditorDialog(
    block: RoadmapBlockEntity,
    linkedPeople: List<PersonEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (RoadmapBlockEntity) -> Unit,
    onDelete: () -> Unit,
    onOpenContents: () -> Unit = {}
) {
    var title by remember { mutableStateOf(block.title) }
    var description by remember { mutableStateOf(block.description) }
    var placement by remember { mutableStateOf(block.placement) }
    var size by remember { mutableStateOf(block.size) }
    var color by remember { mutableStateOf(block.colorArgb) }
    var fill by remember { mutableStateOf(block.fillStyle) }
    var arrow by remember { mutableStateOf(block.arrowShape) }
    var medal by remember { mutableStateOf(block.medal) }
    var kind by remember { mutableStateOf(block.kind) }
    var heightPercent by remember { mutableStateOf(block.heightPercent) }
    var image by remember { mutableStateOf(block.imageUri) }
    var owner by remember { mutableStateOf(block.byPersonId) }
    var pickingOwner by remember { mutableStateOf(false) }
    // A block that has a place on the map is hung there; this is what hangs it and takes it down.
    var pinned by remember { mutableStateOf(block.xPercent >= 0.0 && block.yPercent >= 0.0) }
    var confirming by remember { mutableStateOf(false) }
    val pick = rememberImagePicker { uri -> image = uri }

    // A full screen, not a floating panel: a short panel inside a dialog is what left the voids
    // and drew the first row under the rounded corner.
    androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            BlifeTopBar(
                title = stringResource(R.string.roadmap_block_edit),
                onBack = onDismiss,
                extraActions = {
                    // What is inside the step, one tap from its own settings.
                    TextButton(onClick = onOpenContents) {
                        Text(stringResource(R.string.roadmap_open_contents))
                    }
                    TextButton(onClick = {
                onSave(
                    block.copy(
                        title = title,
                        description = description,
                        placement = placement,
                        size = size,
                        colorArgb = color,
                        fillStyle = fill,
                        arrowShape = arrow,
                        medal = medal,
                        kind = kind,
                        heightPercent = heightPercent,
                        imageUri = image,
                        byPersonId = owner,
                        // A new pin lands near the top-left of the map, clear of the path.
                        xPercent = if (pinned) (if (block.xPercent >= 0.0) block.xPercent else 0.12) else -1.0,
                        yPercent = if (pinned) (if (block.yPercent >= 0.0) block.yPercent else 0.12) else -1.0
                    )
                )
                    }) { Text(stringResource(R.string.common_save)) }
                }
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.memory_card_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.roadmap_block_description)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.roadmap_kind),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MapBlockKind.entries.forEach { option ->
                        FilterChip(
                            selected = kind == option.name,
                            onClick = { kind = option.name },
                            label = { Text(kindLabel(option), maxLines = 1, softWrap = false) }
                        )
                    }
                }
                if (kind == MapBlockKind.PHOTO.name) {
                    Spacer(Modifier.size(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (image != null) {
                            UriImage(
                                uri = image,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.size(8.dp))
                        }
                        TextButton(onClick = pick) { Text(stringResource(R.string.roadmap_photo)) }
                        if (image != null) {
                            TextButton(onClick = { image = null }) { Text(stringResource(R.string.sheet_cover_remove)) }
                        }
                    }
                }
                if (kind == MapBlockKind.BLOCK.name || kind == MapBlockKind.SHEET.name) {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.roadmap_height, heightPercent.toInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    androidx.compose.material3.Slider(
                        value = heightPercent.toFloat().coerceIn(20f, 60f),
                        onValueChange = { heightPercent = it.toDouble() },
                        valueRange = 20f..60f
                    )
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.roadmap_placement),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MapPlacement.entries.forEach { option ->
                        FilterChip(
                            selected = placement == option.name,
                            onClick = { placement = option.name },
                            label = { Text(placementLabel(option), maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Spacer(Modifier.size(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MapSize.entries.forEach { option ->
                        FilterChip(
                            selected = size == option.name,
                            onClick = { size = option.name },
                            label = { Text(sizeLabel(option), maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.roadmap_color),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    palette.forEach { value ->
                        Box(
                            modifier = Modifier
                                .size(if (color == value) 30.dp else 24.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(value))
                                .border(
                                    if (color == value) 2.dp else 0.dp,
                                    MaterialTheme.colorScheme.onBackground,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { color = value }
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.roadmap_fill),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FillStyle.entries.forEach { option ->
                        FilterChip(
                            selected = fill == option.name,
                            onClick = { fill = option.name },
                            label = { Text(fillLabel(option), maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.roadmap_arrow),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Its own row: hanging the block on the map is not part of choosing an arrow.
                    Row(modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { pinned = !pinned }) {
                            Text(stringResource(if (pinned) R.string.roadmap_unpin else R.string.roadmap_pin))
                        }
                    }
                    if (linkedPeople.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.roadmap_who_did_it).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = owner == null,
                                onClick = { owner = null },
                                label = { Text(stringResource(R.string.roadmap_who_me)) }
                            )
                            // Anyone linked to the roadmap, however many there are: the picker
                            // lists them all, so a long list can never hide somebody.
                            val chosen = linkedPeople.firstOrNull { it.id == owner }
                            TextButton(onClick = { pickingOwner = true }) {
                                Text(
                                    text = chosen?.name ?: stringResource(R.string.roadmap_who_pick),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                        if (pickingOwner) {
                            com.blife_os.bisto.ui.components.PersonPickerDialog(
                                people = linkedPeople,
                                allowNobody = false,
                                title = stringResource(R.string.roadmap_who_did_it),
                                onPick = { person ->
                                    owner = person?.id
                                    pickingOwner = false
                                },
                                onDismiss = { pickingOwner = false }
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ArrowShape.entries.forEach { option ->
                            FilterChip(
                                selected = arrow == option.name,
                                onClick = { arrow = option.name },
                                label = { Text(arrowLabel(option), maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.roadmap_medal),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Medal.entries.forEach { option ->
                        FilterChip(
                            selected = medal == option.name,
                            onClick = { medal = option.name },
                            label = { Text(medalLabel(option), maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                if (confirming) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    TextButton(onClick = { confirming = true }) {
                        Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}


@Composable
private fun placementLabel(placement: MapPlacement): String = when (placement) {
    MapPlacement.LEFT -> stringResource(R.string.roadmap_left)
    MapPlacement.CENTER -> stringResource(R.string.roadmap_center)
    MapPlacement.RIGHT -> stringResource(R.string.roadmap_right)
}

@Composable
private fun sizeLabel(size: MapSize): String = when (size) {
    MapSize.BIG -> stringResource(R.string.roadmap_big)
    MapSize.SMALL -> stringResource(R.string.roadmap_small)
}

@Composable
private fun fillLabel(fill: FillStyle): String = when (fill) {
    FillStyle.PLAIN -> stringResource(R.string.roadmap_fill_plain)
    FillStyle.WATER -> stringResource(R.string.roadmap_fill_water)
    FillStyle.GAS -> stringResource(R.string.roadmap_fill_gas)
}

@Composable
private fun arrowLabel(arrow: ArrowShape): String = when (arrow) {
    ArrowShape.STRAIGHT -> stringResource(R.string.roadmap_arrow_straight)
    ArrowShape.CURVED -> stringResource(R.string.roadmap_arrow_curved)
    ArrowShape.WINDING -> stringResource(R.string.roadmap_arrow_winding)
    ArrowShape.DASHED -> stringResource(R.string.roadmap_arrow_dashed)
    ArrowShape.ZIGZAG -> stringResource(R.string.roadmap_arrow_zigzag)
}

@Composable
private fun medalLabel(medal: Medal): String = when (medal) {
    Medal.NONE -> stringResource(R.string.roadmap_medal_none)
    Medal.BRONZE -> stringResource(R.string.roadmap_medal_bronze)
    Medal.SILVER -> stringResource(R.string.roadmap_medal_silver)
    Medal.GOLD -> stringResource(R.string.roadmap_medal_gold)
    Medal.DIAMOND -> stringResource(R.string.roadmap_medal_diamond)
}

@Composable
private fun kindLabel(kind: MapBlockKind): String = when (kind) {
    MapBlockKind.BLOCK -> stringResource(R.string.roadmap_kind_block)
    MapBlockKind.SHEET -> stringResource(R.string.roadmap_kind_sheet)
    MapBlockKind.NOTE -> stringResource(R.string.roadmap_kind_note)
    MapBlockKind.PHOTO -> stringResource(R.string.roadmap_kind_photo)
    MapBlockKind.CONTAINER -> stringResource(R.string.roadmap_kind_container)
    MapBlockKind.CHECKPOINT -> stringResource(R.string.roadmap_kind_checkpoint)
}

/** Picking what to add: a block, a sheet, a note, a picture or a checkpoint. */
@Composable
private fun AddStepDialog(onDismiss: () -> Unit, onPick: (MapBlockKind, Boolean) -> Unit) {
    var small by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.roadmap_block_add)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.roadmap_block_size).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.FilterChip(
                        selected = !small,
                        onClick = { small = false },
                        label = { Text(stringResource(R.string.roadmap_block_big), maxLines = 1, softWrap = false) }
                    )
                    androidx.compose.material3.FilterChip(
                        selected = small,
                        onClick = { small = true },
                        label = { Text(stringResource(R.string.roadmap_block_small), maxLines = 1, softWrap = false) }
                    )
                }
                Text(
                    text = if (small) stringResource(R.string.roadmap_block_small_hint)
                    else stringResource(R.string.roadmap_block_big_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                MapBlockKind.entries.forEach { kind ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(kind, small) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = kindLabel(kind), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/**
 * A note or a picture hung on the map: a page-shaped square with a pin at its head. The pin is the
 * only thing that drags it, which is what makes it feel hung on the screen rather than lying on it.
 * It never leaves the canvas, and it opens from the pin too, in work mode as well.
 */
@Composable
private fun PinnedNote(
    block: RoadmapBlockEntity,
    startX: Float,
    startY: Float,
    widthDp: Float,
    canvasWidth: Float,
    canvasHeight: Float,
    onClick: () -> Unit,
    onMoved: (Double, Double) -> Unit
) {
    var position by remember(block.id, block.xPercent, block.yPercent) {
        mutableStateOf(Offset(startX, startY))
    }
    val base = Color(block.colorArgb)
    Box(
        modifier = Modifier
            .offset(x = position.x.dp, y = position.y.dp)
            .width(widthDp.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(base)
                    .pointerInput(block.id, canvasWidth, canvasHeight) {
                        detectDragGestures(
                            onDrag = { change, delta ->
                                change.consume()
                                position = Offset(
                                    (position.x + delta.x).coerceIn(0f, (canvasWidth - widthDp).coerceAtLeast(0f)),
                                    (position.y + delta.y).coerceIn(0f, (canvasHeight - 120f).coerceAtLeast(0f))
                                )
                            },
                            onDragEnd = {
                                onMoved(
                                    (position.x / canvasWidth.coerceAtLeast(1f)).toDouble(),
                                    (position.y / canvasHeight.coerceAtLeast(1f)).toDouble()
                                )
                            }
                        )
                    }
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "\uD83D\uDCCC", style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.size(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(base.copy(alpha = 0.18f))
                    .border(1.5.dp, base.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                    .clickable(onClick = onClick)
                    .padding(8.dp)
            ) {
                Column {
                    if (block.imageUri != null) {
                        UriImage(
                            uri = block.imageUri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth().height(90.dp)
                        )
                    }
                    Text(
                        text = block.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (block.description.isNotBlank()) {
                        Text(
                            text = block.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * A sheet or a note hung on the map: the same pin as a pinned note, with the content drawn as what
 * it is - a small table, or a page - so it is recognisable at a glance and drags by its handle.
 */
@Composable
private fun PinnedLineCard(
    item: com.blife_os.bisto.data.entity.RoadmapItemEntity,
    startX: Float,
    startY: Float,
    widthDp: Float,
    canvasWidth: Float,
    canvasHeight: Float,
    onClick: () -> Unit,
    onMoved: (Double, Double) -> Unit
) {
    var position by remember(item.id, item.xPercent, item.yPercent) {
        mutableStateOf(Offset(startX, startY))
    }
    val isSheet = item.kind == "SHEET"
    Box(
        modifier = Modifier
            .offset(x = position.x.dp, y = position.y.dp)
            .width(widthDp.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(MaterialTheme.colorScheme.primary)
                    .pointerInput(item.id, canvasWidth, canvasHeight) {
                        detectDragGestures(
                            onDrag = { change, delta ->
                                change.consume()
                                position = Offset(
                                    (position.x + delta.x).coerceIn(0f, (canvasWidth - widthDp).coerceAtLeast(0f)),
                                    (position.y + delta.y).coerceIn(0f, (canvasHeight - 120f).coerceAtLeast(0f))
                                )
                            },
                            onDragEnd = {
                                onMoved(
                                    (position.x / canvasWidth.coerceAtLeast(1f)).toDouble(),
                                    (position.y / canvasHeight.coerceAtLeast(1f)).toDouble()
                                )
                            }
                        )
                    }
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "\uD83D\uDCCC", style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.size(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (isSheet) 8.dp else 4.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(if (isSheet) 8.dp else 4.dp)
                    )
                    .clickable(onClick = onClick)
                    .padding(10.dp)
            ) {
                Text(
                    text = item.title.ifBlank {
                        stringResource(if (isSheet) R.string.roadmap_line_sheet else R.string.roadmap_line_note)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.size(4.dp))
                if (isSheet) {
                    // Three ruled lines, which is what a table looks like from a distance.
                    repeat(3) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 3.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                } else {
                    Text(
                        text = item.body.ifBlank { stringResource(R.string.roadmap_note_empty_page) },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
