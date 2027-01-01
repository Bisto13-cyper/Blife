package com.blife_os.bisto.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.PetChoice
import com.blife_os.bisto.core.StableIds
import com.blife_os.bisto.core.engines.main.BadgeRule
import com.blife_os.bisto.core.engines.main.BadgeState
import com.blife_os.bisto.core.engines.main.MainGroup
import com.blife_os.bisto.core.engines.main.MainLayout
import com.blife_os.bisto.core.engines.main.MainPlacement
import com.blife_os.bisto.core.engines.main.MainReturnState
import com.blife_os.bisto.core.engines.main.MainSettings
import com.blife_os.bisto.core.engines.main.SlotKind
import com.blife_os.bisto.core.engines.main.SlotSize
import com.blife_os.bisto.core.engines.room.CameraPreset
import com.blife_os.bisto.core.engines.room.FurnitureCatalog
import com.blife_os.bisto.core.engines.room.FurnitureKind
import com.blife_os.bisto.core.engines.room.RoomArranging
import com.blife_os.bisto.core.engines.room.RoomContainers
import com.blife_os.bisto.core.engines.room.ProjectedBox
import com.blife_os.bisto.core.engines.room.RoomCamera
import com.blife_os.bisto.core.engines.room.RoomEngine
import com.blife_os.bisto.core.engines.room.RoomMaterial
import com.blife_os.bisto.core.engines.room.RoomPoint
import com.blife_os.bisto.core.engines.room.RoomShell
import com.blife_os.bisto.core.engines.room.RoomZone
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** One thing standing/hanging in the room (placement or orphan group). */
internal data class RoomObjectUi(
    val key: String,
    val placement: MainPlacement?,
    val group: MainGroup?,
    val x: Double,
    val z: Double,
    val zone: RoomZone,
    val pinned: Boolean = false
)

internal fun roomObjects(layout: MainLayout, shell: RoomShell): List<RoomObjectUi> {
    val top = layout.topLevel()
    val referenced = layout.placements
        .filter { it.kind == SlotKind.GROUP }
        .mapNotNull { it.config["groupId"] ?: it.groupId }.toSet()
    val orphans = layout.sortedGroups().filter { it.id !in referenced }
    val total = top.size + orphans.size
    val out = mutableListOf<RoomObjectUi>()
    top.forEachIndexed { index, p ->
        val (dx, dz) = RoomEngine.defaultPosition(index, total)
        val x = p.config["roomX"]?.toDoubleOrNull() ?: dx
        val z = p.config["roomZ"]?.toDoubleOrNull() ?: dz
        val (cx, cz) = RoomEngine.clampToShell(shell, x, z)
        val zone = RoomZone.values().firstOrNull {
            it.name == p.config["roomZone"]
        } ?: RoomEngine.snapZone(cx, cz)
        out += RoomObjectUi(
            p.id, p, null, cx, cz, zone,
            pinned = p.config["roomPinned"] == "1"
        )
    }
    orphans.forEachIndexed { i, group ->
        val (dx, dz) = RoomEngine.defaultPosition(top.size + i, total)
        val (cx, cz) = RoomEngine.clampToShell(shell, dx, dz)
        out += RoomObjectUi(
            "group:${group.id}", null, group, cx, cz,
            RoomEngine.snapZone(cx, cz)
        )
    }
    return out
}

internal fun materialColor(material: RoomMaterial, dark: Boolean): Color =
    when (material) {
        RoomMaterial.WOOD -> if (dark) Color(0xFF6D4C41) else Color(0xFFBCAAA4)
        RoomMaterial.STONE -> if (dark) Color(0xFF546E7A) else Color(0xFFB0BEC5)
        RoomMaterial.FABRIC -> if (dark) Color(0xFF5E548E) else Color(0xFFC5CAE9)
        RoomMaterial.METAL -> if (dark) Color(0xFF455A64) else Color(0xFFCFD8DC)
        RoomMaterial.GLASS -> if (dark) Color(0xFF2E5E6E) else Color(0xFFB2EBF2)
        RoomMaterial.PLANT -> if (dark) Color(0xFF33691E) else Color(0xFFA5D6A7)
        RoomMaterial.PAPER -> if (dark) Color(0xFF4E463F) else Color(0xFFF5EFE6)
    }

private fun DrawScope.drawPoly(points: List<RoomPoint>, color: Color) {
    if (points.size < 3) return
    val path = Path().apply {
        moveTo(points[0].x.toFloat(), points[0].y.toFloat())
        points.drop(1).forEach { lineTo(it.x.toFloat(), it.y.toFloat()) }
        close()
    }
    drawPath(path, color)
}

private fun shade(color: Color, factor: Float): Color = Color(
    red = (color.red * factor).coerceIn(0f, 1f),
    green = (color.green * factor).coerceIn(0f, 1f),
    blue = (color.blue * factor).coerceIn(0f, 1f),
    alpha = color.alpha
)

/**
 * Room mode scene (G9): Compose Canvas with real depth —
 * perspective floor/walls, occlusion by depth, contact shadows,
 * camera presets + MT9 range/off/reset, shells with relative
 * placement, surface/material rules + L11 follow-app-look,
 * wall/floor zones with MT33 snap + double-tap override, MT7
 * free/grid, MT20 scale, day/night light with MT10 phone time and
 * a manual lamp, MT27 light-room fallback. Furniture detail is
 * G10 on top of this scene; the list twin always remains.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RoomView(
    layout: MainLayout,
    counts: Map<String, Int>,
    mainState: MainReturnState,
    editing: Boolean,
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
    val shell = RoomShell.fromName(pageSettings[MainSettings.ROOM_SHELL])
    var camera by remember(layout.workspace.id, pageSettings[MainSettings.ROOM_CAMERA]) {
        mutableStateOf(RoomCamera.decode(pageSettings[MainSettings.ROOM_CAMERA]))
    }
    val grid = pageSettings[MainSettings.ROOM_GRID] == "1"
    val roomScale = RoomEngine.scaleFactor(pageSettings[MainSettings.ROOM_SCALE])
    val followLook = pageSettings[MainSettings.ROOM_FOLLOW_LOOK] == "1"
    val surfaces = RoomEngine.resolveSurfaces(
        shell = shell,
        followAppLook = followLook,
        appLookMaterial = RoomMaterial.FABRIC,
        manualFloor = RoomMaterial.values()
            .firstOrNull { it.name == pageSettings[MainSettings.ROOM_FLOOR_MAT] },
        manualWall = RoomMaterial.values()
            .firstOrNull { it.name == pageSettings[MainSettings.ROOM_WALL_MAT] }
    )
    val lampSetting = pageSettings[MainSettings.ROOM_LAMP]
    val light = remember(lampSetting, pageSettings[MainSettings.ROOM_LIGHT_TIME]) {
        val now = LocalTime.now()
        RoomEngine.lightFor(
            now.hour, now.minute,
            followPhoneTime = pageSettings[MainSettings.ROOM_LIGHT_TIME] != "0",
            manualLamp = when (lampSetting) {
                "on" -> true; "off" -> false; else -> null
            }
        )
    }

    // MT27: sample real frame times once; auto light-room if slow.
    var avgFrameMs by remember(layout.workspace.id) { mutableStateOf(8.0) }
    LaunchedEffect(layout.workspace.id) {
        var last = -1L
        var total = 0.0
        var frames = 0
        while (frames < 30) {
            withFrameMillis { frame ->
                if (last >= 0) {
                    total += (frame - last).coerceIn(0, 200)
                    frames++
                }
                last = frame
            }
        }
        if (frames > 0) avgFrameMs = total / frames
    }
    val objects = remember(layout, shell) { roomObjects(layout, shell) }
    val lightRoom = RoomEngine.lightRoomActive(
        pageSettings[MainSettings.ROOM_LIGHT_ROOM], avgFrameMs, objects.size
    )

    var shellPicker by remember { mutableStateOf(false) }
    val dark = MaterialTheme.colorScheme.background.luminanceIsDark()

    // ---- G10 state -------------------------------------------------
    val living = pageSettings[MainSettings.ROOM_LIVING] != "0" && !lightRoom
    val season = RoomArranging.resolveSeason(
        pageSettings[MainSettings.ROOM_SEASON], LocalDate.now().monthValue
    )
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var focusMode by remember { mutableStateOf(false) }
    var focusId by remember(layout.workspace.id) { mutableStateOf<String?>(null) }
    var topDown by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(living) {
        while (living) {
            delay(1000)
            tick++
        }
    }
    // MT17: auto-open on entering the room, once, off by default.
    var autoOpened by remember(layout.workspace.id) { mutableStateOf(false) }
    LaunchedEffect(layout.workspace.id, editing) {
        if (!editing && !autoOpened) {
            autoOpened = true
            RoomContainers.autoOpen(layout)?.let { onTap(it) }
        }
    }
    val titles = objects.mapNotNull { obj ->
        obj.placement?.let { it.id to rememberSlotTitle(it, layout) }
    }.toMap()
    val searchMatches = if (searchOpen) {
        RoomArranging.search(searchQuery, titles).toSet()
    } else emptySet()
    val grouping = remember(layout) { RoomArranging.groupingSuggestion(layout) }

    fun objectTap(obj: RoomObjectUi) {
        val placement = obj.placement
        when {
            placement == null -> obj.group?.let(onToggleGroup)
            editing -> onTap(placement)
            focusMode -> focusId = placement.id
            else -> {
                val def = FurnitureCatalog.resolve(placement)
                val inner = RoomContainers.innerItems(layout, placement)
                if ((def.openable || def.container) &&
                    FurnitureCatalog.contentVisible(placement) &&
                    (inner.isNotEmpty() || def.openable)
                ) {
                    // MT2/MT23: tap (or its glow) opens/closes and
                    // stays that way; inner things appear to tap.
                    onPlacementConfig(
                        placement.copy(
                            config = placement.config + (
                                "roomOpen" to
                                    if (RoomContainers.isOpen(placement)) "0"
                                    else "1"
                                )
                        )
                    )
                } else {
                    onTap(placement)
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = false,
                onClick = { shellPicker = true },
                label = { Text(stringResource(shellLabelRes(shell))) }
            )
            CameraPreset.values().forEach { preset ->
                FilterChip(
                    selected = camera.preset == preset,
                    onClick = {
                        camera = camera.withPreset(preset)
                        onPageConfig(MainSettings.ROOM_CAMERA, camera.encode())
                    },
                    label = { Text(stringResource(cameraLabelRes(preset))) }
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = camera.locked,
                onClick = {
                    camera = camera.copy(locked = !camera.locked)
                    onPageConfig(MainSettings.ROOM_CAMERA, camera.encode())
                },
                label = { Text(stringResource(R.string.main_room_camera_lock)) }
            )
            IconButton(onClick = {
                camera = camera.reset()
                onPageConfig(MainSettings.ROOM_CAMERA, camera.encode())
            }) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.main_room_camera_reset)
                )
            }
            FilterChip(
                selected = light.lampOn,
                onClick = {
                    onPageConfig(
                        MainSettings.ROOM_LAMP, if (light.lampOn) "off" else "on"
                    )
                },
                label = { Text(stringResource(R.string.main_room_lamp)) }
            )
            if (lightRoom) {
                Text(
                    stringResource(R.string.main_room_light_room),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(
                    if (light.isNight) R.string.main_room_night
                    else R.string.main_room_day
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Next Alarm Everywhere (G11): wall clock's next alarm,
        // said under the room toolbar where it stays readable.
        Row(Modifier.padding(horizontal = 16.dp)) {
            com.blife_os.bisto.ui.clock.NextAlarmLine()
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = { searchOpen = !searchOpen }) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = stringResource(R.string.main_room_search)
                )
            }
            if (searchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = {
                        Text(stringResource(R.string.main_room_search_hint))
                    },
                    modifier = Modifier.weight(1f)
                )
                if (searchMatches.isNotEmpty()) {
                    Text(
                        stringResource(
                            R.string.main_room_search_found, searchMatches.size
                        ),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            FilterChip(
                selected = false,
                onClick = {
                    // MT16 tidy, snapshot first (undo restores).
                    val tidy = RoomArranging.tidy(layout)
                    onLayoutPersist({ current ->
                        current.copy(
                            placements = current.placements.map { p ->
                                tidy[p.id]?.let { (x, z) ->
                                    p.copy(
                                        config = p.config +
                                            ("roomX" to x.toString()) +
                                            ("roomZ" to z.toString()) +
                                            ("roomZone" to
                                                RoomEngine.snapZone(x, z).name)
                                    )
                                } ?: p
                            }
                        )
                    }, "tidy")
                },
                label = { Text(stringResource(R.string.main_room_tidy)) }
            )
            FilterChip(
                selected = focusMode,
                onClick = {
                    focusMode = !focusMode
                    if (!focusMode) focusId = null
                },
                label = { Text(stringResource(R.string.main_room_focus)) }
            )
            if (editing) {
                FilterChip(
                    selected = false,
                    onClick = { topDown = true },
                    label = { Text(stringResource(R.string.main_room_topdown)) }
                )
            }
        }
        if (grouping != null && !editing) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(
                        R.string.main_room_grouping_hint,
                        RoomArranging.GROUPING_LIMIT
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    // MT29: one tap groups the suggested slots.
                    val groupId = StableIds.newId()
                    val groupName = "Group"
                    onLayoutPersist({ current ->
                        val pos = (current.placements
                            .maxOfOrNull { it.position } ?: -1) + 1
                        current.copy(
                            groups = current.groups + MainGroup(
                                id = groupId,
                                workspaceId = current.workspace.id,
                                name = groupName,
                                position = current.groups.size
                            ),
                            placements = current.placements.map { p ->
                                if (p.id in grouping.candidateIds) {
                                    p.copy(groupId = groupId)
                                } else p
                            } + MainPlacement(
                                id = StableIds.newId(),
                                workspaceId = current.workspace.id,
                                kind = SlotKind.GROUP,
                                position = pos,
                                config = mapOf("groupId" to groupId)
                            )
                        )
                    }, "grouping")
                }) {
                    Text(stringResource(R.string.main_room_grouping_do))
                }
            }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val widthDp = maxWidth.value.toDouble()
            val heightDp = maxHeight.value.toDouble()
            val density = LocalDensity.current
            val floorColor = if (surfaces.fromAppLook) {
                MaterialTheme.colorScheme.surfaceVariant
            } else materialColor(surfaces.floor, dark)
            val wallColor = if (surfaces.fromAppLook) {
                MaterialTheme.colorScheme.surface
            } else materialColor(surfaces.wall, dark)
            val windowColor = when {
                light.isNight -> Color(0xFF1A237E)
                light.warmth > 0.4 -> Color(0xFFFFCC80)
                else -> Color(0xFFBBDEFB)
            }

            // Project every object once; painter order = occlusion.
            val projected = objects.map { obj ->
                obj to furnitureBox(obj, roomScale, widthDp, heightDp, camera)
            }
            val order = RoomEngine.drawOrder(
                projected.map { Triple(it.first.key, it.second.depth, it.first.pinned) }
            )
            val byKey = projected.associateBy { it.first.key }

            Box(
                Modifier.fillMaxSize().pointerInput(camera.locked, editing) {
                    if (editing || camera.locked) return@pointerInput
                    detectDragGestures(
                        onDragEnd = {
                            onPageConfig(MainSettings.ROOM_CAMERA, camera.encode())
                        }
                    ) { change, drag ->
                        camera = camera.copy(
                            panX = camera.panX + drag.x / size.width * 0.6,
                            tilt = camera.tilt - drag.y / size.height * 0.3
                        ).clamped()
                        change.consume()
                    }
                }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = size.width.toDouble()
                    val h = size.height.toDouble()
                    // Re-project in px for crisp polygons.
                    drawPoly(
                        RoomEngine.backWallQuad(shell, w, h, camera),
                        shade(wallColor, 0.96f)
                    )
                    if (shell.hasLeftWall) {
                        drawPoly(
                            RoomEngine.leftWallQuad(shell, w, h, camera),
                            shade(wallColor, 0.82f)
                        )
                    }
                    drawPoly(
                        RoomEngine.floorQuad(w, h, camera), floorColor
                    )
                    // Floor boards converging to the horizon.
                    if (!lightRoom) {
                        for (i in 1..5) {
                            val fx = i / 6.0
                            val a = RoomEngine.project(fx, 0.0, 0.0, w, h, camera)
                            val b = RoomEngine.project(fx, 1.0, 0.0, w, h, camera)
                            drawLine(
                                shade(floorColor, 0.85f),
                                Offset(a.x.toFloat(), a.y.toFloat()),
                                Offset(b.x.toFloat(), b.y.toFloat()),
                                strokeWidth = 1.5f
                            )
                        }
                    }
                    RoomEngine.windowQuads(shell, w, h, camera).forEach { quad ->
                        drawPoly(quad, windowColor)
                    }
                    // Objects back-to-front: nearer occludes farther.
                    // Seasonal decor garland on the back wall.
                    if (season != null && !lightRoom) {
                        val garland = seasonColor(season)
                        for (i in 0..12) {
                            val gx = 0.08 + i * 0.07
                            val sag = kotlin.math.sin(i / 12.0 * Math.PI) * 0.05
                            val gp = RoomEngine.project(
                                gx, 0.0, 1.02 - sag, w, h, camera
                            )
                            drawCircle(
                                garland, radius = 5f,
                                center = Offset(gp.x.toFloat(), gp.y.toFloat())
                            )
                        }
                    }
                    order.forEach { key ->
                        val (obj, _) = byKey.getValue(key)
                        val wall = obj.zone != RoomZone.FLOOR
                        val box = furnitureBox(obj, roomScale, w, h, camera)
                        if (!lightRoom && !wall) {
                            drawOval(
                                color = Color.Black.copy(alpha = 0.22f),
                                topLeft = Offset(
                                    (box.shadowCx - box.shadowRx).toFloat(),
                                    (box.shadowCy - box.shadowRy).toFloat()
                                ),
                                size = Size(
                                    (box.shadowRx * 2).toFloat(),
                                    (box.shadowRy * 2).toFloat()
                                )
                            )
                        }
                        val dimmed = focusMode && focusId != null &&
                            obj.placement?.id != focusId
                        val alpha = if (dimmed) 0.35f else 1f
                        val base = furnitureColor(obj, dark).copy(alpha = alpha)
                        // MT23 glow / MT15 search highlight ring.
                        val glows = obj.placement?.let {
                            RoomContainers.glows(layout, it, counts)
                        } == true
                        val highlighted = obj.placement?.id in searchMatches
                        if ((glows || highlighted) && !lightRoom) {
                            val pulse = if (living) {
                                0.75f + 0.25f *
                                    kotlin.math.sin(tick * 2.0).toFloat()
                            } else 0.9f
                            drawCircle(
                                color = Color(0xFFFFD54F)
                                    .copy(alpha = 0.35f * pulse),
                                radius = (box.shadowRx * 0.9).toFloat()
                                    .coerceAtLeast(26f),
                                center = Offset(
                                    box.anchor.x.toFloat(),
                                    box.anchor.y.toFloat()
                                )
                            )
                        }
                        drawPoly(box.side, shade(base, 0.78f))
                        drawPoly(box.top, shade(base, 1.12f))
                        drawPoly(box.front, base)
                        drawFurnitureDetails(
                            obj, box, base, dark, living, tick, layout
                        )
                    }
                    // Day/night tint over the whole scene.
                    val tintAlpha = ((1.0 - light.brightness) * 0.5)
                        .toFloat().coerceIn(0f, 0.55f)
                    if (tintAlpha > 0.01f) {
                        drawRect(
                            color = if (light.warmth > 0.5) {
                                Color(0xFF3E2723).copy(alpha = tintAlpha)
                            } else {
                                Color(0xFF0D1B3E).copy(alpha = tintAlpha)
                            },
                            size = size
                        )
                    }
                    if (light.lampOn && !lightRoom) {
                        drawCircle(
                            color = Color(0xFFFFECB3).copy(alpha = 0.20f),
                            radius = (size.minDimension * 0.42f),
                            center = Offset(size.width * 0.82f, size.height * 0.30f)
                        )
                    }
                }

                // Icon/label overlays at projected anchors.
                order.forEach { key ->
                    val (obj, box) = byKey.getValue(key)
                    RoomObjectOverlay(
                        obj = obj, box = box, layout = layout, counts = counts,
                        mainState = mainState, editing = editing,
                        widthDp = widthDp, heightDp = heightDp, camera = camera,
                        grid = grid, shell = shell,
                        dimmed = focusMode && focusId != null &&
                            obj.placement?.id != focusId,
                        onTap = { objectTap(obj) },
                        onOpenOriginal = onTap,
                        onLongPress = onLongPress,
                        onToggleGroup = onToggleGroup,
                        onMovePlacement = onMovePlacement
                    )
                }
                // YOUR-2: the pet lives in the room.
                RoomPet(
                    petChoice = petChoice,
                    presence = pageSettings[MainSettings.ROOM_PET] != "0",
                    allowed = pageSettings[MainSettings.ROOM_PET_ALLOWED]
                        ?: "all",
                    free = pageSettings[MainSettings.ROOM_PET_FREE] != "0",
                    living = living,
                    counts = counts,
                    widthDp = widthDp, heightDp = heightDp, camera = camera
                )
            }
        }
    }

    if (topDown) {
        TopDownEditor(
            objects = objects, layout = layout,
            onDismiss = { topDown = false },
            onMovePlacement = onMovePlacement
        )
    }

    if (shellPicker) {
        AlertDialog(
            onDismissRequest = { shellPicker = false },
            title = { Text(stringResource(R.string.main_room_shell)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RoomShell.values().forEach { candidate ->
                        Row(
                            Modifier.fillMaxWidth()
                                .combinedClickable(onClick = {
                                    onPageConfig(
                                        MainSettings.ROOM_SHELL, candidate.name
                                    )
                                    shellPicker = false
                                })
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(shellLabelRes(candidate)),
                                modifier = Modifier.weight(1f)
                            )
                            if (candidate == shell) {
                                Icon(Icons.Filled.Star, contentDescription = null)
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.main_room_shell_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { shellPicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

internal fun Color.luminanceIsDark(): Boolean =
    (0.299f * red + 0.587f * green + 0.114f * blue) < 0.5f

internal fun objectColor(obj: RoomObjectUi, dark: Boolean): Color =
    when (obj.placement?.kind) {
        SlotKind.CLOCK -> if (dark) Color(0xFF4A5D8F) else Color(0xFF9FA8DA)
        SlotKind.GROUP -> if (dark) Color(0xFF5D4037) else Color(0xFFD7CCC8)
        SlotKind.EMPTY -> if (dark) Color(0xFF37474F) else Color(0xFFECEFF1)
        SlotKind.ACTION -> if (dark) Color(0xFF6A5A2E) else Color(0xFFFFE082)
        else -> if (dark) Color(0xFF455A64) else Color(0xFFCFD8DC)
    }

internal fun shellLabelRes(shell: RoomShell): Int = when (shell) {
    RoomShell.STUDIO -> R.string.main_room_shell_studio
    RoomShell.L_SHAPE -> R.string.main_room_shell_l
    RoomShell.LOFT -> R.string.main_room_shell_loft
    RoomShell.LIBRARY -> R.string.main_room_shell_library
    RoomShell.GARDEN -> R.string.main_room_shell_garden
    RoomShell.CABIN -> R.string.main_room_shell_cabin
    RoomShell.GALLERY -> R.string.main_room_shell_gallery
}

internal fun cameraLabelRes(preset: CameraPreset): Int = when (preset) {
    CameraPreset.FRONT -> R.string.main_room_cam_front
    CameraPreset.HIGH -> R.string.main_room_cam_high
    CameraPreset.CLOSE -> R.string.main_room_cam_close
    CameraPreset.LEFT -> R.string.main_room_cam_left
    CameraPreset.RIGHT -> R.string.main_room_cam_right
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoomObjectOverlay(
    obj: RoomObjectUi,
    box: ProjectedBox,
    layout: MainLayout,
    counts: Map<String, Int>,
    mainState: MainReturnState,
    editing: Boolean,
    widthDp: Double,
    heightDp: Double,
    camera: RoomCamera,
    grid: Boolean,
    shell: RoomShell,
    dimmed: Boolean,
    onTap: () -> Unit,
    onOpenOriginal: (MainPlacement) -> Unit,
    onLongPress: (MainPlacement) -> Unit,
    onToggleGroup: (MainGroup) -> Unit,
    onMovePlacement: (String, Double, Double, RoomZone?) -> Unit
) {
    val density = LocalDensity.current
    val placement = obj.placement
    val settings = placement?.let { resolvedSettings(mainState, layout, it) }
        ?: resolvedSettings(mainState, layout, null)
    val shapeOnly = settings[MainSettings.SHAPE_ONLY] == "1"
    val showLabel = settings[MainSettings.SHOW_LABELS] != "0" && !shapeOnly
    val title = placement?.let { rememberSlotTitle(it, layout) }
        ?: obj.group!!.name
    val contentVisible = placement?.let {
        FurnitureCatalog.contentVisible(it)
    } ?: true
    val inner = placement?.let { RoomContainers.innerItems(layout, it) }
        ?: obj.group?.let { layout.inGroup(it.id) } ?: emptyList()
    val counter = placement?.let { RoomContainers.counter(layout, it) }
    val open = placement?.let { RoomContainers.isOpen(it) } ?: false
    val count = when {
        !contentVisible -> null
        counter != null -> counter
        placement?.kind == SlotKind.SECTION ||
            placement?.kind == SlotKind.SAVED_VIEW -> counts[placement.sectionId]
        obj.group != null -> layout.inGroup(obj.group.id).size
        else -> null
    }
    val badge = count?.let {
        BadgeRule.fromSettings(settings).resolve(it, shapeOnly = shapeOnly)
    } ?: BadgeState.None
    val iconSize = (26 * box.scale).dp.coerceIn(20.dp, 44.dp)

    var dragOffset by remember(obj.key) { mutableStateOf(Offset.Zero) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .offset {
                IntOffset(
                    with(density) { (box.anchor.x - 48).dp.roundToPx() } +
                        dragOffset.x.roundToInt(),
                    with(density) { (box.anchor.y - 30).dp.roundToPx() } +
                        dragOffset.y.roundToInt()
                )
            }
            .width(96.dp)
            .alpha(if (dimmed) 0.35f else 1f)
            .semantics { contentDescription = title }
            .combinedClickable(
                onClick = onTap,
                onLongClick = { placement?.let(onLongPress) },
                onDoubleClick = {
                    when {
                        // MT33 override in Customize.
                        editing && placement != null -> {
                            val next = if (obj.zone == RoomZone.FLOOR) {
                                RoomZone.WALL_BACK
                            } else RoomZone.FLOOR
                            onMovePlacement(placement.id, obj.x, obj.z, next)
                        }
                        // Work: double-tap opens the original even
                        // for containers (single tap opens/closes).
                        placement != null -> onOpenOriginal(placement)
                        obj.group != null -> onToggleGroup(obj.group)
                    }
                }
            )
            .pointerInput(obj.key, editing) {
                if (placement == null) return@pointerInput
                detectDragGestures(
                    onDragEnd = {
                        if (editing) {
                            val px = box.anchor.x + with(density) {
                                dragOffset.x.toDp().value
                            }
                            val py = box.anchor.y + with(density) {
                                dragOffset.y.toDp().value
                            }
                            val (nx, nz) = RoomEngine.unprojectFloor(
                                px, py, widthDp, heightDp, camera
                            )
                            val (gx, gz) = RoomEngine.applyGrid(nx, nz, grid)
                            val (cx, cz) =
                                RoomEngine.clampToShell(shell, gx, gz)
                            onMovePlacement(
                                placement.id, cx, cz,
                                RoomEngine.snapZone(cx, cz)
                            )
                        } else {
                            // MT31: drag to the bottom bar opens it —
                            // Work mode only, never rearranges.
                            val endY = box.anchor.y + with(density) {
                                dragOffset.y.toDp().value
                            }
                            if (endY > heightDp - 64) {
                                onOpenOriginal(placement)
                            }
                        }
                        dragOffset = Offset.Zero
                    },
                    onDragCancel = { dragOffset = Offset.Zero }
                ) { change, drag ->
                    dragOffset += drag
                    change.consume()
                }
            }
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                placement?.let { slotIcon(it) } ?: Icons.Filled.List,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(iconSize)
            )
            when (badge) {
                BadgeState.None -> Unit
                BadgeState.Dot -> Box(
                    Modifier.size(10.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                is BadgeState.Count -> Surface(
                    shape = CircleShape, color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        badge.text,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
        if (showLabel) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                        CircleShape
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
        if (obj.pinned) {
            Icon(
                Icons.Filled.Lock, contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        // MT4: open container shows what's inside, tappable.
        if (open && contentVisible && inner.isNotEmpty() && !editing) {
            inner.take(3).forEach { member ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.padding(top = 3.dp)
                        .combinedClickable(onClick = { onOpenOriginal(member) })
                ) {
                    Row(
                        Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            slotIcon(member), contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            rememberSlotTitle(member, layout),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (inner.size > 3) {
                Text(
                    "+${inner.size - 3}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---- Furniture shape/color (G10) ----------------------------------

internal fun furnitureBox(
    obj: RoomObjectUi, roomScale: Double,
    width: Double, height: Double, camera: RoomCamera
): ProjectedBox {
    val placement = obj.placement
    val def = placement?.let { FurnitureCatalog.resolve(it) }
    val sizeFactor = when (placement?.size) {
        SlotSize.S -> 0.8; SlotSize.L -> 1.3; else -> 1.0
    } * roomScale
    val wall = obj.zone != RoomZone.FLOOR
    return RoomEngine.projectBox(
        x = if (obj.zone == RoomZone.WALL_LEFT) 0.03 else obj.x,
        z = if (obj.zone == RoomZone.WALL_BACK) 0.03 else obj.z,
        w = (def?.w ?: 0.24) * sizeFactor,
        d = (def?.d ?: 0.16) * sizeFactor,
        h = (def?.h ?: 0.8) * sizeFactor,
        baseUp = if (wall) 0.38 else 0.0,
        width = width, height = height, camera = camera
    )
}

internal fun furnitureColor(obj: RoomObjectUi, dark: Boolean): Color {
    val placement = obj.placement
    FurnitureCatalog.parseColor(placement?.config?.get("roomColor"))?.let {
        return Color(it.toInt())
    }
    val material = RoomMaterial.values().firstOrNull {
        it.name == placement?.config?.get("roomMaterial")
    } ?: placement?.let { FurnitureCatalog.resolve(it).material }
    if (material != null && placement != null) {
        val base = materialColor(material, dark)
        // Keep kind identity readable over the material tint.
        return when (placement.kind) {
            SlotKind.CLOCK, SlotKind.ACTION, SlotKind.EMPTY ->
                objectColor(obj, dark)
            else -> base
        }
    }
    return objectColor(obj, dark)
}

internal fun seasonColor(season: String): Color = when (season) {
    "spring" -> Color(0xFFF48FB1)
    "summer" -> Color(0xFFFFD54F)
    "autumn" -> Color(0xFFFF8A65)
    else -> Color(0xFF90CAF9)
}

internal fun furnitureLabelRes(kind: FurnitureKind): Int = when (kind) {
    FurnitureKind.DESK -> R.string.main_furn_desk
    FurnitureKind.SHELF -> R.string.main_furn_shelf
    FurnitureKind.CUPBOARD -> R.string.main_furn_cupboard
    FurnitureKind.DRAWER -> R.string.main_furn_drawer
    FurnitureKind.BOARD -> R.string.main_furn_board
    FurnitureKind.SOFA -> R.string.main_furn_sofa
    FurnitureKind.BED -> R.string.main_furn_bed
    FurnitureKind.PLANT -> R.string.main_furn_plant
    FurnitureKind.SAFE -> R.string.main_furn_safe
    FurnitureKind.CLOCK -> R.string.main_furn_clock
    FurnitureKind.RUG -> R.string.main_furn_rug
    FurnitureKind.WINDOW -> R.string.main_furn_window
}

private fun lerp(a: RoomPoint, b: RoomPoint, t: Double): RoomPoint =
    RoomPoint(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

private fun DrawScope.line(a: RoomPoint, b: RoomPoint, color: Color, w: Float = 2f) {
    drawLine(
        color, Offset(a.x.toFloat(), a.y.toFloat()),
        Offset(b.x.toFloat(), b.y.toFloat()), strokeWidth = w
    )
}

/** Per-kind details so furniture reads as furniture, not boxes. */
private fun DrawScope.drawFurnitureDetails(
    obj: RoomObjectUi,
    box: ProjectedBox,
    base: Color,
    dark: Boolean,
    living: Boolean,
    tick: Int,
    layout: MainLayout
) {
    val placement = obj.placement ?: return
    val def = FurnitureCatalog.resolve(placement)
    val f = box.front // TL, TR, BR, BL
    val ink = shade(base, 0.62f)
    val light = shade(base, 1.25f)
    fun hLine(t: Double, color: Color = ink, w: Float = 2f) =
        line(lerp(f[0], f[3], t), lerp(f[1], f[2], t), color, w)
    fun vLine(t: Double, color: Color = ink, w: Float = 2f) =
        line(lerp(f[0], f[1], t), lerp(f[3], f[2], t), color, w)
    when (def.kind) {
        FurnitureKind.SHELF -> {
            hLine(0.33); hLine(0.66)
            // Book spines.
            for (i in 0..4) vLine(0.15 + i * 0.17, light, 3f)
        }
        FurnitureKind.CUPBOARD -> {
            val open = RoomContainers.isOpen(placement)
            if (open) {
                drawPoly(
                    listOf(f[0], lerp(f[0], f[1], 0.45),
                        lerp(f[3], f[2], 0.45), f[3]),
                    shade(base, 0.7f)
                )
                hLine(0.5, light)
            } else {
                vLine(0.5)
                drawCircle(ink, 3.5f, Offset(
                    lerp(f[0], f[2], 0.44).x.toFloat(),
                    lerp(f[0], f[2], 0.5).y.toFloat()
                ))
                drawCircle(ink, 3.5f, Offset(
                    lerp(f[0], f[2], 0.56).x.toFloat(),
                    lerp(f[0], f[2], 0.5).y.toFloat()
                ))
            }
        }
        FurnitureKind.DRAWER -> {
            hLine(0.5)
            // MT12 accent: dominant inner section colors the handle.
            val accent = RoomContainers.dominantSection(layout, placement)
                ?.let { sectionAccent(it) } ?: ink
            hLine(0.25, accent, 4f)
            hLine(0.75, accent, 4f)
        }
        FurnitureKind.BOARD -> {
            hLine(0.3, light, 3f); hLine(0.55, light, 3f); hLine(0.8, light, 3f)
            drawCircle(Color(0xFFE53935), 4f, Offset(
                lerp(f[0], f[1], 0.2).x.toFloat(),
                lerp(f[0], f[3], 0.2).y.toFloat()
            ))
            drawCircle(Color(0xFF1E88E5), 4f, Offset(
                lerp(f[0], f[1], 0.8).x.toFloat(),
                lerp(f[0], f[3], 0.45).y.toFloat()
            ))
        }
        FurnitureKind.SOFA -> {
            hLine(0.42)
            vLine(0.14); vLine(0.86); vLine(0.5, ink, 1.5f)
        }
        FurnitureKind.BED -> {
            hLine(0.35, light, 5f)
            drawPoly(
                listOf(f[0], lerp(f[0], f[1], 0.4),
                    lerp(f[3], f[2], 0.4), f[3]).map {
                    lerp(it, box.anchor, 0.18)
                },
                Color.White.copy(alpha = 0.85f)
            )
        }
        FurnitureKind.PLANT -> {
            val sway = if (living) kotlin.math.sin(tick * 1.4) * 4.0 else 0.0
            val cx = box.anchor.x + sway
            val topY = f[0].y
            drawCircle(Color(0xFF43A047), (box.shadowRx * 0.34).toFloat()
                .coerceAtLeast(10f), Offset(cx.toFloat(), topY.toFloat()))
            drawCircle(Color(0xFF66BB6A), (box.shadowRx * 0.24).toFloat()
                .coerceAtLeast(7f), Offset((cx - 12).toFloat(), (topY + 12).toFloat()))
            drawCircle(Color(0xFF2E7D32), (box.shadowRx * 0.24).toFloat()
                .coerceAtLeast(7f), Offset((cx + 12).toFloat(), (topY + 12).toFloat()))
            hLine(0.72, ink, 3f)
        }
        FurnitureKind.SAFE -> {
            // Lock dial only — contents never show (vault privacy).
            val c = box.anchor
            drawCircle(ink, (box.shadowRx * 0.22).toFloat().coerceAtLeast(8f),
                Offset(c.x.toFloat(), c.y.toFloat()))
            drawCircle(light, 3.5f, Offset(c.x.toFloat(), c.y.toFloat()))
            vLine(0.12); vLine(0.88)
        }
        FurnitureKind.CLOCK -> {
            val c = box.anchor
            val r = (box.shadowRx * 0.36).toFloat().coerceAtLeast(14f)
            drawCircle(Color.White.copy(alpha = 0.92f), r,
                Offset(c.x.toFloat(), c.y.toFloat()))
            val now = LocalTime.now()
            val hourAngle = ((now.hour % 12) + now.minute / 60.0) / 12.0 *
                2 * Math.PI - Math.PI / 2
            val minAngle = now.minute / 60.0 * 2 * Math.PI - Math.PI / 2
            line(c, RoomPoint(
                c.x + kotlin.math.cos(hourAngle) * r * 0.55,
                c.y + kotlin.math.sin(hourAngle) * r * 0.55
            ), Color.Black, 3f)
            line(c, RoomPoint(
                c.x + kotlin.math.cos(minAngle) * r * 0.8,
                c.y + kotlin.math.sin(minAngle) * r * 0.8
            ), Color.Black, 2f)
        }
        FurnitureKind.RUG -> {
            hLine(0.5, light, 3f)
            vLine(0.5, light, 3f)
        }
        FurnitureKind.WINDOW -> {
            vLine(0.5, light, 3f)
            hLine(0.5, light, 3f)
        }
        FurnitureKind.DESK -> {
            hLine(0.22, ink, 3f)
            vLine(0.08); vLine(0.92)
            if (living) {
                // A little lamp glow on the desk.
                drawCircle(Color(0xFFFFECB3).copy(alpha = 0.5f), 12f,
                    Offset(lerp(f[0], f[1], 0.85).x.toFloat(),
                        f[0].y.toFloat()))
            }
        }
    }
}

private fun sectionAccent(sectionId: String): Color = when (sectionId) {
    "tasks" -> Color(0xFFE53935)
    "notes" -> Color(0xFF1E88E5)
    "ideas" -> Color(0xFFFDD835)
    "habits" -> Color(0xFF43A047)
    "people" -> Color(0xFF8E24AA)
    "debts" -> Color(0xFF6D4C41)
    else -> Color(0xFF546E7A)
}

// ---- Pet in the room (YOUR-2) --------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoomPet(
    petChoice: PetChoice,
    presence: Boolean,
    allowed: String,
    free: Boolean,
    living: Boolean,
    counts: Map<String, Int>,
    widthDp: Double,
    heightDp: Double,
    camera: RoomCamera
) {
    // Hooks stay unconditional; presence only gates rendering.
    val pet = when {
        !presence || petChoice == PetChoice.NONE -> null
        allowed == "none" -> null
        allowed == "bear" && petChoice != PetChoice.BEAR -> null
        allowed == "duck" && petChoice != PetChoice.DUCK -> null
        else -> petChoice
    }
    val density = LocalDensity.current
    var pos by remember { mutableStateOf(0.72 to 0.78) }
    var target by remember { mutableStateOf(0.72 to 0.78) }
    var speech by remember { mutableStateOf<Int?>(null) }
    var hop by remember { mutableStateOf(0) }
    val random = remember { kotlin.random.Random(System.currentTimeMillis()) }

    // Wander (free) + walk toward the target; fixed stays put.
    LaunchedEffect(free, living) {
        while (true) {
            delay(2600)
            if (free && living) {
                target = (0.15 + random.nextDouble() * 0.7) to
                    (0.45 + random.nextDouble() * 0.45)
            }
        }
    }
    LaunchedEffect(target) {
        while (pos != target) {
            withFrameMillis { }
            val dx = target.first - pos.first
            val dz = target.second - pos.second
            val step = 0.012
            pos = if (kotlin.math.abs(dx) < step && kotlin.math.abs(dz) < step) {
                target
            } else {
                (pos.first + dx.coerceIn(-step, step)) to
                    (pos.second + dz.coerceIn(-step, step))
            }
        }
    }
    if (pet == null) return
    val projected = RoomEngine.project(
        pos.first, pos.second, 0.0, widthDp, heightDp, camera
    )
    val scale = RoomEngine.depthScale(pos.second, camera)
    val size = (54 * scale).dp.coerceIn(36.dp, 84.dp)
    val hopOffset = if (hop > 0) {
        -kotlin.math.abs(kotlin.math.sin(hop * 0.9)) * 14
    } else 0.0
    LaunchedEffect(hop) {
        if (hop > 0) {
            delay(120)
            hop = if (hop >= 6) 0 else hop + 1
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .offset {
                IntOffset(
                    with(density) { (projected.x - 40).dp.roundToPx() },
                    with(density) {
                        (projected.y - 64 + hopOffset).dp.roundToPx()
                    }
                )
            }
            .width(80.dp)
            .semantics { contentDescription = "pet" }
            .combinedClickable(
                onClick = {
                    // Tap: it walks somewhere new and talks.
                    if (free) {
                        target = (0.15 + random.nextDouble() * 0.7) to
                            (0.45 + random.nextDouble() * 0.45)
                    }
                    speech = ((speech ?: -1) + 1) % 3
                },
                onDoubleClick = { hop = 1 } // play
            )
    ) {
        speech?.let { index ->
            val open = counts["tasks"] ?: 0
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    when {
                        index == 0 && open > 0 -> stringResource(
                            R.string.main_pet_talk_tasks, open
                        )
                        index == 1 -> stringResource(R.string.main_pet_talk_room)
                        else -> stringResource(R.string.main_pet_talk_hi)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Image(
            painter = painterResource(
                if (pet == PetChoice.DUCK) R.drawable.ic_pet_duck
                else R.drawable.ic_pet_bear
            ),
            contentDescription = null,
            modifier = Modifier.size(size)
        )
    }
}

// ---- 2D top-down editor ---------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopDownEditor(
    objects: List<RoomObjectUi>,
    layout: MainLayout,
    onDismiss: () -> Unit,
    onMovePlacement: (String, Double, Double, RoomZone?) -> Unit
) {
    var selected by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.main_room_topdown)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.main_room_topdown_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BoxWithConstraints(
                    Modifier.fillMaxWidth().size(300.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                        )
                        .pointerInput(objects) {
                            detectDragGestures { change, _ ->
                                val id = selected ?: return@detectDragGestures
                                val x = (change.position.x / size.width)
                                    .toDouble().coerceIn(0.04, 0.96)
                                val z = (change.position.y / size.height)
                                    .toDouble().coerceIn(0.04, 0.96)
                                onMovePlacement(
                                    id, x, z, RoomEngine.snapZone(x, z)
                                )
                                change.consume()
                            }
                        }
                ) {
                    val w = maxWidth.value.toDouble()
                    val h = maxHeight.value.toDouble()
                    objects.forEach { obj ->
                        val placement = obj.placement
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        ((obj.x * w - 24).dp).roundToPx(),
                                        ((obj.z * h - 24).dp).roundToPx()
                                    )
                                }
                                .width(48.dp)
                                .combinedClickable(onClick = {
                                    selected = placement?.id
                                })
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .background(
                                        if (selected == placement?.id) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    placement?.let { slotIcon(it) }
                                        ?: Icons.Filled.List,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                placement?.let { rememberSlotTitle(it, layout) }
                                    ?: obj.group!!.name,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.main_done))
            }
        }
    )
}
