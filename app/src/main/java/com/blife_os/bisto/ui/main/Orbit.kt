package com.blife_os.bisto.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.main.BadgeRule
import com.blife_os.bisto.core.engines.main.BadgeState
import com.blife_os.bisto.core.engines.main.MainGroup
import com.blife_os.bisto.core.engines.main.MainLayout
import com.blife_os.bisto.core.engines.main.MainPlacement
import com.blife_os.bisto.core.engines.main.MainReturnState
import com.blife_os.bisto.core.engines.main.MainSettings
import com.blife_os.bisto.core.engines.main.SlotKind
import com.blife_os.bisto.core.engines.main.SlotSize
import com.blife_os.bisto.core.engines.orbit.OrbitConfig
import com.blife_os.bisto.core.engines.orbit.OrbitEngine
import com.blife_os.bisto.core.engines.orbit.OrbitItem
import kotlin.math.atan2
import kotlin.math.roundToInt

/** Title for a slot in spatial renderers (Orbit/Room share this). */
@Composable
internal fun rememberSlotTitle(
    placement: MainPlacement,
    layout: MainLayout
): String {
    val context = LocalContext.current
    val repo = (context.applicationContext as BlifeApplication).mainRepository
    val sectionDef = com.blife_os.bisto.ui.shell.BlifeSectionRegistry
        .byId(placement.sectionId)
    // remember + LaunchedEffect, not produceState: the compose
    // ProduceStateDoesNotAssignValue lint check (error severity)
    // does not trace the `value =` assignment in this form and
    // failed the 0.69.3 lint job. Semantics are the same: reset
    // to null when the placement changes, then load the title.
    var itemTitle by remember(placement.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(placement.id) {
        itemTitle = if (placement.kind == SlotKind.ITEM) {
            repo.itemTitle(placement.itemKind, placement.itemId)
        } else null
    }
    val group = layout.groups.firstOrNull {
        it.id == (placement.config["groupId"] ?: placement.groupId)
    }
    return when {
        placement.titleOverride.isNotBlank() -> placement.titleOverride
        placement.kind == SlotKind.SECTION || placement.kind == SlotKind.SAVED_VIEW ->
            sectionDef?.let {
                stringResource(com.blife_os.bisto.ui.shell.sectionLabelRes(it))
            } ?: placement.sectionId
        placement.kind == SlotKind.ITEM -> itemTitle ?: placement.itemKind
        placement.kind == SlotKind.GROUP ->
            group?.name ?: stringResource(R.string.main_group)
        placement.kind == SlotKind.CLOCK -> stringResource(R.string.main_clock)
        placement.kind == SlotKind.ACTION ->
            if (placement.config["actionId"] == "quick_actions") {
                stringResource(R.string.main_quick_actions)
            } else stringResource(R.string.main_action)
        else -> stringResource(R.string.main_empty)
    }
}

internal fun slotIcon(placement: MainPlacement): ImageVector {
    val sectionDef = com.blife_os.bisto.ui.shell.BlifeSectionRegistry
        .byId(placement.sectionId)
    return when (placement.kind) {
        SlotKind.CLOCK -> Icons.Filled.DateRange
        SlotKind.EMPTY -> Icons.Filled.Add
        SlotKind.GROUP -> Icons.Filled.List
        SlotKind.ACTION -> Icons.Filled.Star
        else -> sectionDef?.let {
            com.blife_os.bisto.ui.shell.sectionIcon(it)
        } ?: Icons.Filled.Edit
    }
}

/**
 * Orbit mode (G8): clusters with moons, calm motion, MT38 slow
 * auto-rotate (off by default, pauses on touch), MT39 manual
 * rotate with momentum returning to the saved order, center
 * choice, zoom levels + reset, live timeline ring, and a fallback
 * list so nothing is ever lost off-screen. Settings resolve
 * type/page/slot like every Main type; the list twin stays.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OrbitView(
    layout: MainLayout,
    counts: Map<String, Int>,
    mainState: MainReturnState,
    editing: Boolean,
    onTap: (MainPlacement) -> Unit,
    onLongPress: (MainPlacement) -> Unit,
    onToggleGroup: (MainGroup) -> Unit,
    onPageConfig: (String, String) -> Unit
) {
    val pageSettings = resolvedSettings(mainState, layout, null)
    val zoom = OrbitEngine.clampZoom(
        pageSettings[MainSettings.ORBIT_ZOOM]?.toDoubleOrNull() ?: 1.0
    )
    val timeline = pageSettings[MainSettings.ORBIT_TIMELINE] == "1"
    val autoRotate = pageSettings[MainSettings.ORBIT_AUTO_ROTATE] == "1"
    val calm = pageSettings[MainSettings.ORBIT_CALM] != "0"
    val speed = pageSettings[MainSettings.ORBIT_SPEED]?.toDoubleOrNull() ?: 4.0
    val showMoons = pageSettings[MainSettings.ORBIT_MOONS] != "0"
    val centerId = pageSettings[MainSettings.ORBIT_CENTER]
        ?.takeIf { it.isNotBlank() }

    var rotation by remember(layout.workspace.id) { mutableStateOf(0.0) }
    var velocity by remember(layout.workspace.id) { mutableStateOf(0.0) }
    var touching by remember { mutableStateOf(false) }
    var showList by remember(layout.workspace.id) { mutableStateOf(false) }
    var forceOrbit by remember(layout.workspace.id) { mutableStateOf(false) }
    var centerPicker by remember { mutableStateOf(false) }

    // Calm motion loop: only runs while something actually moves.
    LaunchedEffect(autoRotate, touching, velocity != 0.0, editing) {
        if (editing) return@LaunchedEffect
        var last = -1L
        while (true) {
            withFrameMillis { frame ->
                if (last >= 0) {
                    val dt = (frame - last).coerceIn(0, 64)
                    if (velocity != 0.0 ||
                        OrbitEngine.momentumSettled(
                            OrbitEngine.Momentum(rotation, velocity)
                        ).not()
                    ) {
                        val next = OrbitEngine.momentumStep(
                            OrbitEngine.Momentum(rotation, velocity), dt
                        )
                        rotation = next.rotationDeg
                        velocity = next.velocityDegPerSec
                    } else {
                        rotation = OrbitEngine.autoRotateStep(
                            rotation, dt, speed, autoRotate, touching, calm
                        )
                    }
                }
                last = frame
            }
            if (!autoRotate && velocity == 0.0 &&
                OrbitEngine.momentumSettled(OrbitEngine.Momentum(rotation, 0.0))
            ) break
        }
    }

    // Build engine items: top-level slots, group members as moons.
    val referencedGroups = layout.placements
        .filter { it.kind == SlotKind.GROUP }
        .mapNotNull { it.config["groupId"] ?: it.groupId }.toSet()
    val items = remember(layout, counts, timeline) {
        val list = mutableListOf<OrbitItem>()
        layout.topLevel().forEach { p ->
            val radius = when (p.size) {
                SlotSize.S -> 28.0; SlotSize.M -> 34.0; SlotSize.L -> 42.0
            }
            val today = (counts[p.sectionId] ?: 0) > 0 &&
                (p.kind == SlotKind.SECTION || p.kind == SlotKind.SAVED_VIEW)
            list += OrbitItem(p.id, radius, today = today)
            if (p.kind == SlotKind.GROUP) {
                val gid = p.config["groupId"] ?: p.groupId
                val group = layout.groups.firstOrNull { it.id == gid }
                if (group != null && !group.collapsed) {
                    layout.inGroup(group.id).forEach { member ->
                        list += OrbitItem(member.id, 20.0, moonOf = p.id)
                    }
                }
            }
        }
        // Orphan groups (no container slot) still appear as clusters.
        layout.sortedGroups().filter { it.id !in referencedGroups }
            .forEach { group ->
                list += OrbitItem("group:${group.id}", 38.0)
                if (!group.collapsed) {
                    layout.inGroup(group.id).forEach { member ->
                        list += OrbitItem(
                            member.id, 20.0, moonOf = "group:${group.id}"
                        )
                    }
                }
            }
        list
    }
    val byId = layout.placements.associateBy { it.id }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(onClick = {
                onPageConfig(
                    MainSettings.ORBIT_ZOOM,
                    OrbitEngine.stepZoom(zoom, -1).toString()
                )
            }) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.main_orbit_zoom_out)
                )
            }
            Text(
                "${(zoom * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium
            )
            IconButton(onClick = {
                onPageConfig(
                    MainSettings.ORBIT_ZOOM,
                    OrbitEngine.stepZoom(zoom, 1).toString()
                )
            }) {
                Icon(
                    Icons.Filled.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.main_orbit_zoom_in)
                )
            }
            IconButton(onClick = {
                onPageConfig(MainSettings.ORBIT_ZOOM, "1")
                rotation = 0.0; velocity = 0.0
            }) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.main_orbit_reset)
                )
            }
            FilterChip(
                selected = timeline,
                onClick = {
                    onPageConfig(
                        MainSettings.ORBIT_TIMELINE, if (timeline) "0" else "1"
                    )
                },
                label = { Text(stringResource(R.string.main_orbit_timeline)) }
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { centerPicker = true }) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = stringResource(R.string.main_orbit_center)
                )
            }
            IconButton(onClick = { showList = !showList; forceOrbit = !showList }) {
                Icon(
                    Icons.Filled.List,
                    contentDescription = stringResource(R.string.main_orbit_fallback)
                )
            }
        }
        // Next Alarm Everywhere (G11): orbit clock planet's alarm,
        // said in the header where it is always readable.
        Row(Modifier.padding(horizontal = 16.dp)) {
            com.blife_os.bisto.ui.clock.NextAlarmLine()
        }
        if (timeline) {
            Text(
                stringResource(R.string.main_orbit_timeline_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val widthDp = maxWidth.value.toDouble()
            val heightDp = maxHeight.value.toDouble()
            val fallback = showList ||
                (!forceOrbit && OrbitEngine.fallbackNeeded(items, widthDp, heightDp))
            if (fallback) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        stringResource(R.string.main_orbit_fallback_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    layout.placements
                        .sortedWith(compareBy({ it.position }, { it.id }))
                        .forEach { placement ->
                            SlotCard(
                                placement = placement, layout = layout,
                                counts = counts,
                                settings = resolvedSettings(
                                    mainState, layout, placement
                                ),
                                editing = editing, wide = true,
                                onTap = { onTap(placement) },
                                onLongPress = { onLongPress(placement) },
                                onToggleGroup = onToggleGroup,
                                onQuickAction = {}
                            )
                        }
                    Spacer(Modifier.size(16.dp))
                }
            } else {
                val nodes = OrbitEngine.layout(
                    items, widthDp, heightDp,
                    OrbitConfig(
                        centerId = centerId
                            ?: layout.topLevel()
                                .firstOrNull { it.kind == SlotKind.CLOCK }?.id,
                        zoom = zoom, rotationDeg = rotation,
                        timeline = timeline, showMoons = showMoons
                    )
                )
                val density = LocalDensity.current
                val ringColor = MaterialTheme.colorScheme.outlineVariant
                Box(
                    Modifier.fillMaxSize().pointerInput(layout.workspace.id) {
                        var lastAngle = 0.0
                        var lastTime = 0L
                        detectDragGestures(
                            onDragStart = { offset ->
                                touching = true
                                velocity = 0.0
                                lastAngle = Math.toDegrees(
                                    atan2(
                                        (offset.y - size.height / 2).toDouble(),
                                        (offset.x - size.width / 2).toDouble()
                                    )
                                )
                                lastTime = System.currentTimeMillis()
                            },
                            onDragEnd = { touching = false },
                            onDragCancel = { touching = false }
                        ) { change, _ ->
                            val angle = Math.toDegrees(
                                atan2(
                                    (change.position.y - size.height / 2).toDouble(),
                                    (change.position.x - size.width / 2).toDouble()
                                )
                            )
                            var delta = angle - lastAngle
                            if (delta > 180) delta -= 360
                            if (delta < -180) delta += 360
                            rotation += delta
                            val nowMs = System.currentTimeMillis()
                            val dt = (nowMs - lastTime).coerceAtLeast(1)
                            velocity = (delta * 1000.0 / dt)
                                .coerceIn(-360.0, 360.0)
                            lastAngle = angle
                            lastTime = nowMs
                            change.consume()
                        }
                    }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2, size.height / 2)
                        nodes.filter { it.ring >= 0 && !it.overflow }
                            .map { it.ring }.distinct().forEach { ring ->
                                val node = nodes.first { it.ring == ring }
                                val dx = with(density) { (node.x - widthDp / 2).dp.toPx() }
                                val dy = with(density) { (node.y - heightDp / 2).dp.toPx() }
                                val r = kotlin.math.hypot(dx, dy)
                                if (r > 0) {
                                    drawCircle(
                                        color = ringColor, radius = r,
                                        center = center, style = Stroke(width = 1.5f)
                                    )
                                }
                            }
                    }
                    // Moons first, then ring nodes, center on top.
                    nodes.sortedBy { if (it.isCenter) 2 else if (it.isMoon) 0 else 1 }
                        .forEach { node ->
                            if (node.overflow) return@forEach
                            val placement = byId[node.id]
                            val orphanGroup = if (placement == null) {
                                layout.groups.firstOrNull {
                                    "group:${it.id}" == node.id
                                }
                            } else null
                            if (placement == null && orphanGroup == null) {
                                return@forEach
                            }
                            val settings = placement?.let {
                                resolvedSettings(mainState, layout, it)
                            } ?: pageSettings
                            val shapeOnly =
                                settings[MainSettings.SHAPE_ONLY] == "1"
                            val showLabel = OrbitEngine.labelVisible(
                                node.radius, zoom,
                                settings[MainSettings.SHOW_LABELS] != "0" &&
                                    !shapeOnly
                            ) || node.isCenter
                            val title = placement?.let {
                                rememberSlotTitle(it, layout)
                            } ?: orphanGroup!!.name
                            val count = when {
                                placement?.kind == SlotKind.SECTION ||
                                    placement?.kind == SlotKind.SAVED_VIEW ->
                                    counts[placement.sectionId]
                                placement?.kind == SlotKind.GROUP ->
                                    layout.groups.firstOrNull {
                                        it.id == (placement.config["groupId"]
                                            ?: placement.groupId)
                                    }?.let { layout.inGroup(it.id).size }
                                orphanGroup != null ->
                                    layout.inGroup(orphanGroup.id).size
                                else -> null
                            }
                            val badge = count?.let {
                                BadgeRule.fromSettings(settings)
                                    .resolve(it, shapeOnly = shapeOnly)
                            } ?: BadgeState.None
                            val diameter = (node.radius * 2).dp
                            val labelAbove = node.y + node.radius + 24 > heightDp
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            with(density) {
                                                (node.x - 48).dp.roundToPx()
                                            },
                                            with(density) {
                                                (node.y - node.radius -
                                                    if (labelAbove) 22.0 else 0.0)
                                                    .dp.roundToPx()
                                            }
                                        )
                                    }
                                    .width(96.dp)
                                    .semantics { contentDescription = title }
                                    .combinedClickable(
                                        onClick = {
                                            when {
                                                placement != null -> onTap(placement)
                                                orphanGroup != null ->
                                                    onToggleGroup(orphanGroup)
                                            }
                                        },
                                        onLongClick = {
                                            placement?.let(onLongPress)
                                        }
                                    )
                            ) {
                                if (labelAbove && showLabel) {
                                    OrbitLabel(title)
                                }
                                Box(
                                    Modifier.size(diameter).clip(CircleShape)
                                        .background(
                                            if (node.isCenter) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else if (node.isMoon) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        placement?.let { slotIcon(it) }
                                            ?: Icons.Filled.List,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(
                                            (node.radius * 0.9).dp
                                        )
                                    )
                                    when (badge) {
                                        BadgeState.None -> Unit
                                        BadgeState.Dot -> Box(
                                            Modifier.align(Alignment.TopEnd)
                                                .padding(4.dp).size(10.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    MaterialTheme.colorScheme.primary
                                                )
                                        )
                                        is BadgeState.Count -> Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                        ) {
                                            Text(
                                                badge.text,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(
                                                    horizontal = 6.dp, vertical = 1.dp
                                                )
                                            )
                                        }
                                    }
                                }
                                if (!labelAbove && showLabel) {
                                    OrbitLabel(title)
                                }
                            }
                        }
                }
                val overflow = nodes.filter { it.overflow }
                if (overflow.isNotEmpty()) {
                    Column(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            stringResource(R.string.main_orbit_overflow),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        overflow.forEach { node ->
                            byId[node.id]?.let { placement ->
                                SlotCard(
                                    placement = placement, layout = layout,
                                    counts = counts,
                                    settings = resolvedSettings(
                                        mainState, layout, placement
                                    ),
                                    editing = editing, wide = true,
                                    onTap = { onTap(placement) },
                                    onLongPress = { onLongPress(placement) },
                                    onToggleGroup = onToggleGroup,
                                    onQuickAction = {}
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (centerPicker) {
        AlertDialog(
            onDismissRequest = { centerPicker = false },
            title = { Text(stringResource(R.string.main_orbit_center)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    layout.topLevel().forEach { placement ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    onPageConfig(
                                        MainSettings.ORBIT_CENTER, placement.id
                                    )
                                    centerPicker = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(slotIcon(placement), contentDescription = null)
                            Spacer(Modifier.size(10.dp))
                            Text(
                                rememberSlotTitle(placement, layout),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            if (placement.id == centerId) {
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Filled.Star, contentDescription = null)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { centerPicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun OrbitLabel(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.background.copy(alpha = 0.75f),
                CircleShape
            )
            .padding(horizontal = 6.dp, vertical = 1.dp)
    )
}
