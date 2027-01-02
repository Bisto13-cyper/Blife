package com.blife_os.bisto.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.PetChoice
import com.blife_os.bisto.core.engines.main.HouseCell
import com.blife_os.bisto.core.engines.main.HouseCells
import com.blife_os.bisto.core.engines.main.MainGroup
import com.blife_os.bisto.core.engines.main.MainLayout
import com.blife_os.bisto.core.engines.main.MainPlacement
import com.blife_os.bisto.core.engines.main.MainReturnState
import com.blife_os.bisto.core.engines.main.MainSettings
import com.blife_os.bisto.core.engines.main.MainShape
import com.blife_os.bisto.core.engines.main.SlotKind
import com.blife_os.bisto.core.engines.room.RoomZone

/**
 * The House (round 3): one dwelling drawn as a cutaway, holding a
 * single list of places the user names, renames, reorders, adds and
 * deletes. It replaces the Room as a product surface — the same
 * placements, groups and dragged positions render inside the first
 * dwelling, so nothing on an old Room page is lost.
 *
 * The drawing is Compose: a Canvas for the shell and the place boxes,
 * plain composables for the names, so a place stays tappable and
 * readable at any width. No image assets are involved.
 */
internal data class HousePlace(
    /** Stable key: placement id, or "group:<id>" for an orphan group. */
    val key: String,
    val placement: MainPlacement?,
    val group: MainGroup?,
    /** Index into the dwelling's cells; -1 = below the fold. */
    val cell: Int,
    val name: String,
    /** How many things are inside this place. */
    val items: Int
)

/** The places of a page, in page order, with their cell or -1. */
internal fun housePlaces(
    layout: MainLayout,
    shape: MainShape,
    counts: Map<String, Int>
): List<HousePlace> {
    val cells = HouseCells.capacity(shape.id)
    val referenced = layout.placements
        .filter { it.kind == SlotKind.GROUP }
        .mapNotNull { it.config["groupId"] ?: it.groupId }
        .toSet()
    val out = mutableListOf<HousePlace>()
    layout.topLevel().forEach { p ->
        val items = when {
            p.kind == SlotKind.SECTION -> counts[p.sectionId] ?: 0
            p.kind == SlotKind.GROUP -> p.config["groupId"]?.let { layout.inGroup(it).size } ?: 0
            p.kind == SlotKind.EMPTY -> 0
            else -> 1
        }
        out += HousePlace(
            key = p.id,
            placement = p,
            group = null,
            cell = if (out.size < cells) out.size else -1,
            name = placeName(p),
            items = items
        )
    }
    layout.sortedGroups().filter { it.id !in referenced }.forEach { g ->
        out += HousePlace(
            key = "group:${g.id}",
            placement = null,
            group = g,
            cell = if (out.size < cells) out.size else -1,
            name = g.name.ifBlank { placeName(null, g) },
            items = layout.inGroup(g.id).size
        )
    }
    return out
}

/**
 * A place's name: what the user called it, else the group's name,
 * else the section's id read as words. The house is a list of named
 * places, so an unnamed one still reads as something.
 */
internal fun placeName(p: MainPlacement?, group: MainGroup? = null): String {
    p?.titleOverride?.takeIf { it.isNotBlank() }?.let { return it }
    group?.name?.takeIf { it.isNotBlank() }?.let { return it }
    if (p == null) return ""
    p.config["groupId"]?.let { return it }
    return when {
        p.sectionId.isNotBlank() -> words(p.sectionId)
        p.itemKind.isNotBlank() -> words(p.itemKind)
        else -> words(p.kind.name)
    }
}

private fun words(raw: String): String =
    raw.replace('_', ' ').replace('-', ' ').trim()
        .split(' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { w ->
            w.replaceFirstChar { c -> c.uppercase() }
        }

/**
 * The house itself. Same call shape as the Room view it replaces so
 * Main keeps one renderer per mode: tap a place to open what is in
 * it, long-press for its tools, search highlights the place it finds.
 */
@Composable
internal fun HouseView(
    layout: MainLayout,
    counts: Map<String, Int>,
    mainState: MainReturnState,
    editing: Boolean,
    shape: MainShape,
    /** Bumped from Main settings: open house search. */
    searchRequest: Int = 0,
    focusRequest: Int = 0,
    topDownRequest: Int = 0,
    onTap: (MainPlacement) -> Unit,
    onLongPress: (MainPlacement) -> Unit,
    onToggleGroup: (MainGroup) -> Unit,
    onPageConfig: (String, String) -> Unit,
    onMovePlacement: (String, Double, Double, RoomZone?) -> Unit,
    /** Display-state save (open/pinned): persists, no history. */
    onPlacementConfig: (MainPlacement) -> Unit = {},
    /** Layout change with snapshot first (tidy/grouping, undo). */
    onLayoutPersist: ((MainLayout) -> MainLayout, String) -> Unit = { _, _ -> },
    petChoice: PetChoice = PetChoice.NONE
) {
    val pageSettings = resolvedSettings(mainState, layout, null)
    val shellOn = pageSettings[MainSettings.HOUSE_SHELL] != "0"
    val light = (pageSettings[MainSettings.ROOM_LIGHT_ROOM]?.toFloatOrNull() ?: 0.5f)
        .coerceIn(0f, 1f)

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    LaunchedEffect(searchRequest) {
        if (searchRequest > 0) searchOpen = true
    }

    val places = remember(layout, shape.id, counts) {
        housePlaces(layout, shape, counts)
    }
    val query = searchQuery.trim()
    val matched = remember(places, query) {
        if (query.isBlank()) emptyList()
        else places.filter { it.name.contains(query, ignoreCase = true) }
    }
    val kind = HouseCells.kindOf(shape.id)
    val cells = HouseCells.forShape(shape.id)

    val scheme = MaterialTheme.colorScheme
    val ground = scheme.background
    val wall = scheme.surface
    val ink = scheme.onSurface
    val muted = scheme.onSurfaceVariant
    val accent = scheme.primary

    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .aspectRatio(HouseCells.W / HouseCells.H)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            val ux = maxWidth / HouseCells.W
            val uh = maxHeight / HouseCells.H
            Canvas(Modifier.fillMaxSize()) {
                val sx = size.width / HouseCells.W
                val sy = size.height / HouseCells.H
                fun px(u: Float) = u * sx
                fun py(u: Float) = u * sy
                // sky
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(wall.copy(alpha = 0.55f), ground)
                    ),
                    size = size
                )
                // ground line and the plot
                drawRect(
                    color = ground,
                    topLeft = Offset(0f, py(168f)),
                    size = Size(size.width, size.height - py(168f))
                )
                drawLine(
                    color = ink.copy(alpha = 0.18f),
                    start = Offset(0f, py(168f)),
                    end = Offset(size.width, py(168f)),
                    strokeWidth = 1f
                )
                // the dwelling body
                val stroke = if (shellOn) ink.copy(alpha = 0.30f) else Color.Transparent
                val body = wall.copy(alpha = 0.92f)
                when (kind) {
                    "building" -> drawRect(body, Offset(px(40f), py(40f)), Size(px(152f), py(128f)))
                    "court" -> drawRect(body, Offset(px(40f), py(40f)), Size(px(166f), py(128f)))
                    "tower" -> drawRect(body, Offset(px(76f), py(34f)), Size(px(98f), py(134f)))
                    "villa" -> {
                        drawRect(body, Offset(px(40f), py(84f)), Size(px(152f), py(84f)))
                        drawRect(body, Offset(px(190f), py(92f)), Size(px(52f), py(76f)))
                    }
                    else -> drawRect(body, Offset(px(40f), py(84f)), Size(px(152f), py(84f)))
                }
                if (shellOn) {
                    when (kind) {
                        "building" -> {
                            drawRect(
                                color = ink.copy(alpha = 0.10f),
                                topLeft = Offset(px(34f), py(32f)),
                                size = Size(px(164f), py(8f))
                            )
                            listOf(76f, 112f).forEach { y ->
                                drawLine(
                                    color = ink.copy(alpha = 0.14f),
                                    start = Offset(px(40f), py(y)),
                                    end = Offset(px(192f), py(y)),
                                    strokeWidth = 1f
                                )
                            }
                            drawRect(
                                color = accent.copy(alpha = 0.10f),
                                topLeft = Offset(px(196f), py(44f)),
                                size = Size(px(10f), py(104f))
                            )
                        }
                        "court" -> {
                            drawRect(
                                color = accent.copy(alpha = 0.06f),
                                topLeft = Offset(px(86f), py(82f)),
                                size = Size(px(60f), py(50f))
                            )
                            drawCircle(
                                color = accent.copy(alpha = 0.22f),
                                radius = px(7f),
                                center = Offset(px(116f), py(104f))
                            )
                        }
                        "villa" -> {
                            val roof = Path().apply {
                                moveTo(px(34f), py(84f))
                                lineTo(px(117f), py(40f))
                                lineTo(px(200f), py(84f))
                                close()
                            }
                            drawPath(roof, wall.copy(alpha = 0.98f))
                            drawPath(roof, ink.copy(alpha = 0.28f), style = Stroke(width = 1.2f))
                        }
                        "tower" -> {
                            drawRect(
                                color = ink.copy(alpha = 0.08f),
                                topLeft = Offset(px(70f), py(26f)),
                                size = Size(px(110f), py(8f))
                            )
                            listOf(64f, 98f, 132f).forEach { y ->
                                drawLine(
                                    color = ink.copy(alpha = 0.14f),
                                    start = Offset(px(76f), py(y)),
                                    end = Offset(px(174f), py(y)),
                                    strokeWidth = 1f
                                )
                            }
                        }
                        else -> {
                            val roof = Path().apply {
                                moveTo(px(34f), py(84f))
                                lineTo(px(117f), py(26f))
                                lineTo(px(200f), py(84f))
                                close()
                            }
                            drawPath(roof, wall.copy(alpha = 0.98f))
                            drawPath(roof, ink.copy(alpha = 0.28f), style = Stroke(width = 1.2f))
                            drawLine(
                                color = ink.copy(alpha = 0.14f),
                                start = Offset(px(117f), py(26f)),
                                end = Offset(px(117f), py(84f)),
                                strokeWidth = 1f
                            )
                        }
                    }
                }
                // the warm pool of light on the plot
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.10f + 0.20f * light),
                            Color.Transparent
                        ),
                        center = Offset(px(130f), py(156f)),
                        radius = px(70f)
                    ),
                    topLeft = Offset(px(64f), py(138f)),
                    size = Size(px(132f), py(36f))
                )
                // lamp
                drawLine(
                    color = ink.copy(alpha = 0.24f),
                    start = Offset(px(18f), py(168f)),
                    end = Offset(px(18f), py(150f)),
                    strokeWidth = 1.4f
                )
                drawCircle(
                    color = accent.copy(alpha = 0.30f),
                    radius = px(6f),
                    center = Offset(px(18f), py(144f))
                )
                // a path out of the door
                drawLine(
                    color = ink.copy(alpha = 0.10f),
                    start = Offset(px(117f), py(168f)),
                    end = Offset(px(110f), py(190f)),
                    strokeWidth = px(6f)
                )
                // the place boxes
                cells.forEachIndexed { index, cell ->
                    val place = places.getOrNull(index) ?: return@forEachIndexed
                    val hi = matched.any { it.key == place.key }
                    drawRect(
                        color = if (hi) accent.copy(alpha = 0.22f)
                        else ink.copy(alpha = 0.05f),
                        topLeft = Offset(px(cell.x), py(cell.y)),
                        size = Size(px(cell.w), py(cell.h))
                    )
                    drawRect(
                        color = if (hi) accent.copy(alpha = 0.65f)
                        else ink.copy(alpha = 0.20f),
                        topLeft = Offset(px(cell.x), py(cell.y)),
                        size = Size(px(cell.w), py(cell.h)),
                        style = Stroke(width = 1f)
                    )
                    // a small piece of furniture in every place, drawn
                    // from the same accent so no place claims a type it
                    // does not have
                    drawRoundRect(
                        color = accent.copy(alpha = 0.35f),
                        topLeft = Offset(px(cell.x + 8f), py(cell.y + cell.h - 14f)),
                        size = Size(px(cell.w * 0.55f), py(5f)),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(px(2f), py(2f))
                    )
                }
            }
            // names and tap targets, as real composables so they stay
            // readable and tappable at any width
            cells.forEachIndexed { index, cell ->
                val place = places.getOrNull(index) ?: return@forEachIndexed
                HouseCellTarget(
                    cell = cell,
                    ux = ux,
                    uh = uh,
                    place = place,
                    highlighted = matched.any { it.key == place.key },
                    onTap = {
                        if (place.placement != null) onTap(place.placement)
                        else place.group?.let { onToggleGroup(it) }
                    },
                    onLongPress = { place.placement?.let(onLongPress) }
                )
            }
        }

        Text(
            text = stringResource(
                R.string.main_house_caption,
                if (java.util.Locale.getDefault().language == "ar") shape.nameAr
                else shape.nameEn,
                places.size
            ),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            color = muted,
            modifier = Modifier.padding(start = 16.dp, top = 2.dp, bottom = 6.dp)
        )

        if (searchOpen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.main_house_search_hint)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
            if (query.isNotBlank()) {
                Text(
                    text = if (matched.isEmpty()) {
                        stringResource(R.string.main_house_search_none, query)
                    } else {
                        stringResource(
                            R.string.main_house_search_found,
                            matched.joinToString(", ") { it.name }
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (places.isEmpty()) {
                Text(
                    stringResource(R.string.main_house_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                    modifier = Modifier.padding(8.dp)
                )
            }
            places.forEach { place ->
                HousePlaceRow(
                    place = place,
                    highlighted = matched.any { it.key == place.key },
                    onTap = {
                        if (place.placement != null) onTap(place.placement)
                        else place.group?.let { onToggleGroup(it) }
                    },
                    onLongPress = { place.placement?.let(onLongPress) }
                )
            }
            Spacer(Modifier.height(96.dp))
        }
    }
}


// ---- place management (layout edits; the caller snapshots first) ----

/** Rename one place. A group keeps its name, a placement keeps a title. */
internal fun renamePlace(layout: MainLayout, key: String, name: String): MainLayout {
    val clean = name.trim()
    if (clean.isEmpty()) return layout
    return if (key.startsWith(GROUP_PREFIX)) {
        val id = key.removePrefix(GROUP_PREFIX)
        layout.copy(
            groups = layout.groups.map {
                if (it.id == id) it.copy(name = clean) else it
            }
        )
    } else {
        layout.copy(
            placements = layout.placements.map {
                if (it.id == key) it.copy(titleOverride = clean) else it
            }
        )
    }
}

/** Move a place one step up (-1) or down (+1) in the list. */
internal fun movePlace(layout: MainLayout, key: String, delta: Int): MainLayout {
    if (key.startsWith(GROUP_PREFIX)) {
        val groups = layout.sortedGroups().toMutableList()
        val index = groups.indexOfFirst { GROUP_PREFIX + it.id == key }
        val target = index + delta
        if (index < 0 || target !in groups.indices) return layout
        groups.add(target, groups.removeAt(index))
        return layout.copy(
            groups = groups.mapIndexed { i, g -> g.copy(position = i) }
        )
    }
    val top = layout.topLevel().toMutableList()
    val index = top.indexOfFirst { it.id == key }
    val target = index + delta
    if (index < 0 || target !in top.indices) return layout
    top.add(target, top.removeAt(index))
    val positions = top.mapIndexed { i, p -> p.id to i }.toMap()
    return layout.copy(
        placements = layout.placements.map { p ->
            positions[p.id]?.let { p.copy(position = it) } ?: p
        }
    )
}

/**
 * Remove one place from the house. The things inside it are never
 * deleted: a placement is a reference to a section, and a group's
 * members go back to being loose slots on the page. The last place
 * stays — a house needs at least one.
 */
internal fun deletePlace(layout: MainLayout, key: String): MainLayout {
    val referenced = layout.placements
        .filter { it.kind == SlotKind.GROUP }
        .mapNotNull { it.config["groupId"] ?: it.groupId }
        .toSet()
    val places = layout.topLevel().size +
        layout.sortedGroups().count { it.id !in referenced }
    if (places <= 1) return layout
    return if (key.startsWith(GROUP_PREFIX)) {
        val id = key.removePrefix(GROUP_PREFIX)
        layout.copy(
            groups = layout.groups.filter { it.id != id },
            placements = layout.placements.filter {
                it.groupId != id && it.config["groupId"] != id
            }
        )
    } else {
        layout.copy(placements = layout.placements.filter { it.id != key })
    }
}

/** Add an empty place at the end; the user names it next. */
internal fun addPlace(layout: MainLayout, id: String, name: String): MainLayout {
    val next = (layout.placements.maxOfOrNull { it.position } ?: -1) + 1
    return layout.copy(
        placements = layout.placements + MainPlacement(
            id = id,
            workspaceId = layout.workspace.id,
            kind = SlotKind.EMPTY,
            position = next,
            titleOverride = name
        )
    )
}

internal const val GROUP_PREFIX = "group:"

/** One place's box in the drawing: its name and its tap area. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HouseCellTarget(
    cell: HouseCell,
    ux: androidx.compose.ui.unit.Dp,
    uh: androidx.compose.ui.unit.Dp,
    place: HousePlace,
    highlighted: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .offset(x = ux * cell.x, y = uh * cell.y)
            .size(width = ux * cell.w, height = uh * cell.h)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
    ) {
        Text(
            text = place.name.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            letterSpacing = 0.6.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = if (highlighted) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 4.dp, top = 3.dp, end = 2.dp)
        )
        if (place.items > 0) {
            Text(
                text = place.items.toString(),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                color = scheme.primary.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 5.dp, bottom = 3.dp)
            )
        }
    }
}

/** One place as a row under the drawing, overflow included. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HousePlaceRow(
    place: HousePlace,
    highlighted: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (highlighted) scheme.primary.copy(alpha = 0.14f)
                else scheme.surface.copy(alpha = 0.7f)
            )
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                place.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (place.items > 0) {
                    stringResource(R.string.main_house_place_items, place.items)
                } else {
                    stringResource(R.string.main_house_place_empty)
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (place.cell < 0) {
            Text(
                stringResource(R.string.main_house_below_fold),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
        }
    }
}
