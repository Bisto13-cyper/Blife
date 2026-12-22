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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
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
import com.blife_os.bisto.core.ArrowShape
import com.blife_os.bisto.core.FillStyle
import com.blife_os.bisto.core.MapBlockKind
import com.blife_os.bisto.core.MapPlacement
import com.blife_os.bisto.core.MapSize
import com.blife_os.bisto.core.Medal
import com.blife_os.bisto.core.RoadmapMath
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
    val roadmap = roadmaps.firstOrNull { it.id == roadmapId }
    val blocks = remember(allBlocks, roadmapId) {
        allBlocks.filter { it.roadmapId == roadmapId }.sortedBy { it.position }
    }
    val itemsByBlock = remember(items) { items.groupBy { it.blockId } }
    val percentOf: (Long) -> Double? = { id ->
        RoadmapMath.blockPercent(itemsByBlock[id].orEmpty().map { it.done to it.weight })
    }

    var editMode by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<RoadmapBlockEntity?>(null) }
    var addingStep by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(roadmapId) { entered = true }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = roadmap?.name ?: stringResource(R.string.side_roadmap),
                subtitle = roadmap?.tag?.ifBlank { null },
                onBack = onBack,
                extraActions = {
                    // One switch between the two ways of using the map, and it says which one is on.
                    TextButton(onClick = { editMode = !editMode }) {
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
                    if (editMode) {
                        IconButton(onClick = { settingsOpen = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.roadmap_settings))
                        }
                    }
                }
            )
        },
        containerColor = Color.Transparent,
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
        BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(padding)) {
            val width = maxWidth
            val height = maxHeight
            val bigW = width * 0.5f
            val smallW = width * 0.36f
            // He asked for half the width and 40% of the screen's height, and it is adjustable
            // per block from the block editor.
            fun bigHeight(block: RoadmapBlockEntity): Dp =
                (height * (block.heightPercent.toFloat() / 100f)).coerceIn(120.dp, height * 0.7f)
            val smallH = (height * 0.24f).coerceIn(110.dp, height * 0.35f)

            // A pair of small blocks shares one row; everything else stands alone.
            val rows = remember(blocks) {
                val out = mutableListOf<List<RoadmapBlockEntity>>()
                var index = 0
                while (index < blocks.size) {
                    val current = blocks[index]
                    if (current.size == MapSize.SMALL.name && index + 1 < blocks.size &&
                        blocks[index + 1].size == MapSize.SMALL.name
                    ) {
                        out += listOf(current, blocks[index + 1])
                        index += 2
                    } else {
                        out += listOf(current)
                        index += 1
                    }
                }
                out
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 96.dp)
            ) {
                rows.forEachIndexed { rowIndex, row ->
                    if (rowIndex > 0) {
                        val previous = rows[rowIndex - 1]
                        ArrowRow(
                            from = centers(previous, width),
                            to = centers(row, width),
                            shape = ArrowShape.entries.firstOrNull { it.name == row.first().arrowShape }
                                ?: ArrowShape.STRAIGHT,
                            color = Color(row.first().colorArgb).copy(alpha = 0.75f)
                        )
                    }
                    AnimatedVisibility(
                        visible = entered,
                        enter = fadeIn(tween(260, delayMillis = rowIndex * 90)) +
                            slideInVertically(
                                animationSpec = tween(420, delayMillis = rowIndex * 90),
                                initialOffsetY = { -it / 2 }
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
                                    showItems = !editMode,
                                    width = if (row.size == 2) smallW else bigW,
                                    height = if (row.size == 2) smallH else bigHeight(block),
                                    onClick = {
                                        if (editMode) editing = block else onOpenBlock(block.id)
                                    }
                                )
                            }
                        }
                    }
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
        }
    }

    if (settingsOpen && roadmap != null) {
        RoadmapSettingsDialog(
            roadmap = roadmap,
            onDismiss = { settingsOpen = false },
            onSave = { viewModel.updateRoadmap(it); settingsOpen = false },
            onDelete = { viewModel.deleteRoadmap(roadmap); settingsOpen = false; onBack() }
        )
    }

    if (addingStep) {
        AddStepDialog(
            onDismiss = { addingStep = false },
            onPick = { kind -> viewModel.addBlock(roadmapId, kind.name); addingStep = false }
        )
    }

    if (editing != null) {
        BlockEditorDialog(
            block = editing!!,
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

/** Where each block's centre sits, so an arrow knows where to start and finish. */
private fun centers(row: List<RoadmapBlockEntity>, width: Dp): List<Float> {
    val w = width.value
    return if (row.size >= 2) {
        val placement = row.first().placement
        when (placement) {
            MapPlacement.LEFT.name -> listOf(0.18f * w, 0.54f * w)
            MapPlacement.RIGHT.name -> listOf(0.46f * w, 0.82f * w)
            else -> listOf(0.32f * w, 0.68f * w)
        }
    } else {
        listOf(
            when (row.first().placement) {
                MapPlacement.LEFT.name -> 0.25f * w
                MapPlacement.RIGHT.name -> 0.75f * w
                else -> 0.5f * w
            }
        )
    }
}

/** The arrow between two steps: one line, or two when the next step is a pair. */
@Composable
private fun ArrowRow(
    from: List<Float>,
    to: List<Float>,
    shape: ArrowShape,
    color: Color
) {
    Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
        val h = size.height
        val starts = if (from.size == 1) List(to.size) { from.first() } else from
        to.forEachIndexed { index, endX ->
            val startX = starts.getOrElse(index) { starts.last() }
            val path = Path()
            path.moveTo(startX, 0f)
            when (shape) {
                ArrowShape.STRAIGHT -> path.lineTo(endX, h - 14f)
                ArrowShape.CURVED -> path.quadraticBezierTo((startX + endX) / 2f, h / 2f, endX, h - 14f)
                ArrowShape.WINDING -> path.cubicTo(
                    startX + (endX - startX) * 0.1f - 40f, h * 0.45f,
                    endX - (endX - startX) * 0.1f + 40f, h * 0.55f,
                    endX, h - 14f
                )
                ArrowShape.ZIGZAG -> {
                    val steps = 5
                    for (step in 1..steps) {
                        val t = step.toFloat() / steps
                        val x = startX + (endX - startX) * t + if (step % 2 == 1) 18f else -18f
                        path.lineTo(x, (h - 14f) * t)
                    }
                    path.lineTo(endX, h - 14f)
                }
                ArrowShape.DASHED -> path.lineTo(endX, h - 14f)
            }
            val effect = if (shape == ArrowShape.DASHED) {
                androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            } else null
            drawPath(path, color = color, style = Stroke(width = 5f, pathEffect = effect))
            // A solid head, wide enough to read from arm's length.
            val head = Path()
            head.moveTo(endX, h)
            head.lineTo(endX - 13f, h - 18f)
            head.lineTo(endX + 13f, h - 18f)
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
    width: Dp,
    height: Dp,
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
            Text(text = "\u25C6", color = base, style = MaterialTheme.typography.titleMedium)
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
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(base.copy(alpha = if (isEnd) 0.34f else 0.20f), base.copy(alpha = 0.05f))
                )
            )
            .border(if (isEnd) 2.dp else 1.5.dp, base.copy(alpha = 0.85f), shape)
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
                items.take(5).forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (item.done) "\u2713" else "\u25CB",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.done) base else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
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
    onDismiss: () -> Unit,
    onSave: (RoadmapEntity) -> Unit,
    onDelete: () -> Unit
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
private fun BlockEditorDialog(
    block: RoadmapBlockEntity,
    onDismiss: () -> Unit,
    onSave: (RoadmapBlockEntity) -> Unit,
    onDelete: () -> Unit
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
    var confirming by remember { mutableStateOf(false) }
    val pick = rememberImagePicker { uri -> image = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.roadmap_block_edit)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MapBlockKind.entries.forEach { option ->
                        FilterChip(
                            selected = kind == option.name,
                            onClick = { kind = option.name },
                            label = { Text(kindLabel(option)) }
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MapPlacement.entries.forEach { option ->
                        FilterChip(
                            selected = placement == option.name,
                            onClick = { placement = option.name },
                            label = { Text(placementLabel(option)) }
                        )
                    }
                }
                Spacer(Modifier.size(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MapSize.entries.forEach { option ->
                        FilterChip(
                            selected = size == option.name,
                            onClick = { size = option.name },
                            label = { Text(sizeLabel(option)) }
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FillStyle.entries.forEach { option ->
                        FilterChip(
                            selected = fill == option.name,
                            onClick = { fill = option.name },
                            label = { Text(fillLabel(option)) }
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
                    ArrowShape.entries.forEach { option ->
                        FilterChip(
                            selected = arrow == option.name,
                            onClick = { arrow = option.name },
                            label = { Text(arrowLabel(option)) }
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.roadmap_medal),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Medal.entries.forEach { option ->
                        FilterChip(
                            selected = medal == option.name,
                            onClick = { medal = option.name },
                            label = { Text(medalLabel(option)) }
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
        },
        confirmButton = {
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
                        imageUri = image
                    )
                )
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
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
    MapBlockKind.CHECKPOINT -> stringResource(R.string.roadmap_kind_checkpoint)
}

/** Picking what to add: a block, a sheet, a note, a picture or a checkpoint. */
@Composable
private fun AddStepDialog(onDismiss: () -> Unit, onPick: (MapBlockKind) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.roadmap_block_add)) },
        text = {
            Column {
                MapBlockKind.entries.forEach { kind ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(kind) }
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
