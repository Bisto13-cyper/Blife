package com.blife_os.bisto.core.engines.room

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Room scene geometry engine (G9): pure math for the ROOM renderer.
 *
 * The room is a floor plane: x 0..1 left→right, z 0..1 back wall→
 * front edge, height in room units up from the floor. Projection
 * is a real perspective-ish mapping (scale grows with depth, floor
 * lines converge to a horizon) so nearer furniture is bigger,
 * lower, and occludes what is behind it (painter order by z).
 * Compose Canvas draws the polygons this engine returns — no heavy
 * 3D library, no Rust: the geometry is cheap and measured first.
 *
 * Positions are relative (0..1), so changing shells keeps the
 * arrangement's meaning; shells only clamp what falls outside.
 */
data class RoomPoint(val x: Double, val y: Double)

enum class RoomShell {
    STUDIO, L_SHAPE, LOFT, LIBRARY, GARDEN, CABIN, GALLERY;

    /** Wall height factor (loft/gallery taller, garden open). */
    val wallHeight: Double
        get() = when (this) {
            LOFT, GALLERY -> 1.25
            GARDEN -> 0.25
            CABIN -> 0.85
            else -> 1.0
        }

    val hasLeftWall: Boolean get() = this != GARDEN && this != GALLERY
    val windowCount: Int
        get() = when (this) {
            LOFT -> 3; STUDIO, LIBRARY -> 2; GARDEN -> 0; else -> 1
        }

    companion object {
        fun fromName(name: String?): RoomShell =
            values().firstOrNull { it.name == name } ?: STUDIO
    }
}

enum class RoomMaterial { WOOD, STONE, FABRIC, METAL, GLASS, PLANT, PAPER }

enum class RoomZone { FLOOR, WALL_BACK, WALL_LEFT }

enum class CameraPreset { FRONT, HIGH, CLOSE, LEFT, RIGHT }

data class RoomCamera(
    val preset: CameraPreset = CameraPreset.FRONT,
    /** MT9: pan range, clamped; [locked] = camera movement off. */
    val panX: Double = 0.0,
    val tilt: Double = 0.0,
    val zoom: Double = 1.0,
    val locked: Boolean = false
) {
    fun clamped(): RoomCamera = copy(
        panX = panX.coerceIn(-0.35, 0.35),
        tilt = tilt.coerceIn(-0.2, 0.2),
        zoom = zoom.coerceIn(0.8, 1.6)
    )

    /** Applying a preset keeps the lock choice (MT9 off stays off). */
    fun withPreset(p: CameraPreset): RoomCamera = when (p) {
        CameraPreset.FRONT -> copy(preset = p, panX = 0.0, tilt = 0.0, zoom = 1.0)
        CameraPreset.HIGH -> copy(preset = p, panX = 0.0, tilt = 0.18, zoom = 0.92)
        CameraPreset.CLOSE -> copy(preset = p, panX = 0.0, tilt = -0.05, zoom = 1.35)
        CameraPreset.LEFT -> copy(preset = p, panX = -0.22, tilt = 0.0, zoom = 1.05)
        CameraPreset.RIGHT -> copy(preset = p, panX = 0.22, tilt = 0.0, zoom = 1.05)
    }.clamped()

    fun reset(): RoomCamera = RoomCamera(locked = locked)

    fun encode(): String =
        "${preset.name}|$panX|$tilt|$zoom|${if (locked) 1 else 0}"

    companion object {
        fun decode(raw: String?): RoomCamera {
            if (raw.isNullOrBlank()) return RoomCamera()
            val p = raw.split("|")
            return RoomCamera(
                preset = CameraPreset.values()
                    .firstOrNull { it.name == p.getOrNull(0) }
                    ?: CameraPreset.FRONT,
                panX = p.getOrNull(1)?.toDoubleOrNull() ?: 0.0,
                tilt = p.getOrNull(2)?.toDoubleOrNull() ?: 0.0,
                zoom = p.getOrNull(3)?.toDoubleOrNull() ?: 1.0,
                locked = p.getOrNull(4) == "1"
            ).clamped()
        }
    }
}

/** A projected box: faces to draw back-to-front + contact shadow. */
data class ProjectedBox(
    val front: List<RoomPoint>,
    val top: List<RoomPoint>,
    val side: List<RoomPoint>,
    val shadowCx: Double,
    val shadowCy: Double,
    val shadowRx: Double,
    val shadowRy: Double,
    /** Label/icon anchor (front face center). */
    val anchor: RoomPoint,
    val scale: Double,
    val depth: Double
)

data class RoomLight(
    /** 0..1 overall brightness. */
    val brightness: Double,
    /** 0 cool daylight .. 1 warm lamp light. */
    val warmth: Double,
    val isNight: Boolean,
    val lampOn: Boolean
)

data class SurfaceChoice(
    val floor: RoomMaterial,
    val wall: RoomMaterial,
    /** True when the app look drives it (L11), false = manual/shell. */
    val fromAppLook: Boolean
)

object RoomEngine {
    const val GRID_STEP = 0.05
    const val LIGHT_ROOM_FRAME_MS = 24.0

    // ---- Shells & relative placement ------------------------------

    /** L-shape has a notch; garden is open; others are rectangles. */
    fun isInsideShell(shell: RoomShell, x: Double, z: Double): Boolean {
        if (x !in 0.02..0.98 || z !in 0.02..0.98) return false
        if (shell == RoomShell.L_SHAPE && x > 0.68 && z < 0.34) return false
        return true
    }

    /** Clamp a relative position into the shell (shell change safe). */
    fun clampToShell(
        shell: RoomShell, x: Double, z: Double
    ): Pair<Double, Double> {
        var cx = x.coerceIn(0.04, 0.96)
        var cz = z.coerceIn(0.04, 0.96)
        if (shell == RoomShell.L_SHAPE && cx > 0.68 && cz < 0.34) {
            // Push out of the notch by the shorter escape.
            if (cx - 0.68 < 0.34 - cz) cx = 0.66 else cz = 0.36
        }
        return cx to cz
    }

    /** Default spot for the [index]-th object when none is saved. */
    fun defaultPosition(index: Int, count: Int): Pair<Double, Double> {
        val cols = when {
            count <= 4 -> 2
            count <= 9 -> 3
            else -> 4
        }
        val col = index % cols
        val row = index / cols
        val x = if (cols == 1) 0.5 else 0.16 + 0.68 * col / (cols - 1)
        val z = (0.30 + row * 0.24).coerceAtMost(0.9)
        return x to z
    }

    // ---- Zones & snapping (MT11/MT33/MT7) -------------------------

    /**
     * Logical snap: near the back wall hangs on it (MT11), near the
     * left wall hangs there, otherwise it stands on the floor.
     * Double-tap override is the UI writing an explicit zone.
     */
    fun snapZone(x: Double, z: Double): RoomZone = when {
        z <= 0.14 -> RoomZone.WALL_BACK
        x <= 0.10 -> RoomZone.WALL_LEFT
        else -> RoomZone.FLOOR
    }

    /** MT7: free placement, or snapped to the grid when grid is on. */
    fun applyGrid(x: Double, z: Double, grid: Boolean): Pair<Double, Double> {
        if (!grid) return x to z
        fun snap(v: Double) =
            (Math.round(v / GRID_STEP) * GRID_STEP).coerceIn(0.04, 0.96)
        return snap(x) to snap(z)
    }

    /** MT20 room scale choices. */
    fun scaleFactor(name: String?): Double = when (name) {
        "small" -> 0.82
        "large" -> 1.22
        else -> 1.0
    }

    // ---- Surfaces (material rules + L11) --------------------------

    fun shellSurfaces(shell: RoomShell): SurfaceChoice = when (shell) {
        RoomShell.STUDIO -> SurfaceChoice(RoomMaterial.WOOD, RoomMaterial.PAPER, false)
        RoomShell.L_SHAPE -> SurfaceChoice(RoomMaterial.WOOD, RoomMaterial.PAPER, false)
        RoomShell.LOFT -> SurfaceChoice(RoomMaterial.STONE, RoomMaterial.METAL, false)
        RoomShell.LIBRARY -> SurfaceChoice(RoomMaterial.WOOD, RoomMaterial.WOOD, false)
        RoomShell.GARDEN -> SurfaceChoice(RoomMaterial.PLANT, RoomMaterial.PLANT, false)
        RoomShell.CABIN -> SurfaceChoice(RoomMaterial.WOOD, RoomMaterial.WOOD, false)
        RoomShell.GALLERY -> SurfaceChoice(RoomMaterial.STONE, RoomMaterial.PAPER, false)
    }

    /**
     * Precedence: a manual material always wins; else L11 follow
     * app look (when enabled) maps the app palette family; else
     * the shell default. Following never overwrites manual choices.
     */
    fun resolveSurfaces(
        shell: RoomShell,
        followAppLook: Boolean,
        appLookMaterial: RoomMaterial?,
        manualFloor: RoomMaterial?,
        manualWall: RoomMaterial?
    ): SurfaceChoice {
        val base = shellSurfaces(shell)
        val followed = followAppLook && appLookMaterial != null &&
            manualFloor == null && manualWall == null
        return SurfaceChoice(
            floor = manualFloor ?: if (followed) appLookMaterial!! else base.floor,
            wall = manualWall ?: if (followed) RoomMaterial.PAPER else base.wall,
            fromAppLook = followed
        )
    }

    // ---- Light (day/night green + MT10 + manual lamp) -------------

    fun lightFor(
        hour: Int,
        minute: Int,
        followPhoneTime: Boolean,
        manualLamp: Boolean?
    ): RoomLight {
        val t = hour + minute / 60.0
        val daylight = if (!followPhoneTime) 0.9 else when {
            t < 5.5 || t >= 20.5 -> 0.16
            t < 7.5 -> 0.16 + (t - 5.5) / 2.0 * 0.74
            t < 17.5 -> 0.95
            t < 20.5 -> 0.95 - (t - 17.5) / 3.0 * 0.79
            else -> 0.16
        }
        val isNight = daylight < 0.4
        val lampOn = manualLamp ?: isNight
        return RoomLight(
            brightness = (daylight + if (lampOn) 0.28 else 0.0)
                .coerceIn(0.12, 1.0),
            warmth = when {
                lampOn && isNight -> 0.85
                t in 17.5..20.5 && followPhoneTime -> 0.55
                else -> 0.15
            },
            isNight = isNight,
            lampOn = lampOn
        )
    }

    // ---- Performance fallback (MT27) ------------------------------

    /**
     * Light room: manual on/off wins; auto turns on when frames run
     * long. Light room drops shadows, pulse and ambient animation.
     */
    fun lightRoomActive(
        setting: String?, avgFrameMs: Double, itemCount: Int
    ): Boolean = when (setting) {
        "1" -> true
        "0" -> false
        else -> avgFrameMs > LIGHT_ROOM_FRAME_MS || itemCount > 24
    }

    // ---- Projection ------------------------------------------------

    private fun horizonY(height: Double, camera: RoomCamera): Double =
        height * (0.34 - camera.tilt * 0.55)

    /** Perspective scale at depth [z]: near things are bigger. */
    fun depthScale(z: Double, camera: RoomCamera): Double =
        (0.52 + 0.68 * z.coerceIn(0.0, 1.0)) * camera.zoom

    fun project(
        x: Double, z: Double, heightUp: Double,
        width: Double, height: Double, camera: RoomCamera
    ): RoomPoint {
        val horizon = horizonY(height, camera)
        val floorY = horizon + (height - horizon) * z.coerceIn(0.0, 1.0).pow(1.3)
        val scale = depthScale(z, camera)
        val unit = min(width, height) * 0.30
        return RoomPoint(
            x = width / 2 + (x - 0.5 + camera.panX) * width * 0.92 * scale,
            y = floorY - heightUp * unit * scale
        )
    }

    /** Inverse of [project] at floor level, for dragging. */
    fun unprojectFloor(
        px: Double, py: Double,
        width: Double, height: Double, camera: RoomCamera
    ): Pair<Double, Double> {
        val horizon = horizonY(height, camera)
        val t = ((py - horizon) / max(1.0, height - horizon))
            .coerceIn(0.0, 1.0)
        val z = t.pow(1.0 / 1.3).coerceIn(0.02, 0.98)
        val scale = depthScale(z, camera)
        val x = 0.5 - camera.panX +
            (px - width / 2) / (width * 0.92 * scale)
        return x.coerceIn(0.02, 0.98) to z
    }

    fun floorQuad(
        width: Double, height: Double, camera: RoomCamera
    ): List<RoomPoint> = listOf(
        project(0.0, 0.0, 0.0, width, height, camera),
        project(1.0, 0.0, 0.0, width, height, camera),
        project(1.0, 1.0, 0.0, width, height, camera),
        project(0.0, 1.0, 0.0, width, height, camera)
    )

    fun backWallQuad(
        shell: RoomShell, width: Double, height: Double, camera: RoomCamera
    ): List<RoomPoint> {
        val h = 1.15 * shell.wallHeight
        return listOf(
            project(0.0, 0.0, h, width, height, camera),
            project(1.0, 0.0, h, width, height, camera),
            project(1.0, 0.0, 0.0, width, height, camera),
            project(0.0, 0.0, 0.0, width, height, camera)
        )
    }

    fun leftWallQuad(
        shell: RoomShell, width: Double, height: Double, camera: RoomCamera
    ): List<RoomPoint> {
        val h = 1.15 * shell.wallHeight
        return listOf(
            project(0.0, 0.0, h, width, height, camera),
            project(0.0, 1.0, h * 0.92, width, height, camera),
            project(0.0, 1.0, 0.0, width, height, camera),
            project(0.0, 0.0, 0.0, width, height, camera)
        )
    }

    /** Window rectangles on the back wall, per shell. */
    fun windowQuads(
        shell: RoomShell, width: Double, height: Double, camera: RoomCamera
    ): List<List<RoomPoint>> {
        val count = shell.windowCount
        if (count == 0) return emptyList()
        return (0 until count).map { i ->
            val cx = (i + 1).toDouble() / (count + 1)
            val halfW = 0.09
            val bottom = 0.42 * shell.wallHeight
            val top = 0.95 * shell.wallHeight
            listOf(
                project(cx - halfW, 0.0, top, width, height, camera),
                project(cx + halfW, 0.0, top, width, height, camera),
                project(cx + halfW, 0.0, bottom, width, height, camera),
                project(cx - halfW, 0.0, bottom, width, height, camera)
            )
        }
    }

    /**
     * Project an upright box standing at ([x],[z]) with footprint
     * [w]×[d] (relative) and [h] height units. Wall-zone objects
     * pass z≈0 and a base height via [baseUp].
     */
    fun projectBox(
        x: Double, z: Double, w: Double, d: Double, h: Double,
        baseUp: Double = 0.0,
        width: Double, height: Double, camera: RoomCamera
    ): ProjectedBox {
        val x0 = x - w / 2
        val x1 = x + w / 2
        val zFront = (z + d / 2).coerceAtMost(1.0)
        val zBack = (z - d / 2).coerceAtLeast(0.0)
        fun p(px: Double, pz: Double, up: Double) =
            project(px, pz, up, width, height, camera)
        val front = listOf(
            p(x0, zFront, baseUp + h), p(x1, zFront, baseUp + h),
            p(x1, zFront, baseUp), p(x0, zFront, baseUp)
        )
        val top = listOf(
            p(x0, zBack, baseUp + h), p(x1, zBack, baseUp + h),
            p(x1, zFront, baseUp + h), p(x0, zFront, baseUp + h)
        )
        // Side facing the room center gives the depth read.
        val side = if (x < 0.5) {
            listOf(
                p(x1, zBack, baseUp + h), p(x1, zFront, baseUp + h),
                p(x1, zFront, baseUp), p(x1, zBack, baseUp)
            )
        } else {
            listOf(
                p(x0, zFront, baseUp + h), p(x0, zBack, baseUp + h),
                p(x0, zBack, baseUp), p(x0, zFront, baseUp)
            )
        }
        val base = p(x, zFront, baseUp)
        val scale = depthScale(z, camera)
        val unit = min(width, height) * 0.30
        return ProjectedBox(
            front = front, top = top, side = side,
            shadowCx = base.x, shadowCy = base.y + 4 * scale,
            shadowRx = w * width * 0.46 * scale,
            shadowRy = max(3.0, w * width * 0.07 * scale),
            anchor = RoomPoint(
                (front[0].x + front[1].x) / 2,
                (front[0].y + front[2].y) / 2
            ),
            scale = scale,
            depth = z
        ).also { require(unit > 0) }
    }

    /**
     * Painter order: back first so nearer objects occlude; pinned
     * front (MT14) always last. Input is (id, z, pinned).
     */
    fun drawOrder(items: List<Triple<String, Double, Boolean>>): List<String> =
        items.sortedWith(
            compareBy({ it.third }, { it.second }, { it.first })
        ).map { it.first }
}
