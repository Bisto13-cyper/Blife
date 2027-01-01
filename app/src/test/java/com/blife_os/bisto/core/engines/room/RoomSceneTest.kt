package com.blife_os.bisto.core.engines.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** G9 room geometry: projection, shells, zones, light, fallback. */
class RoomSceneTest {

    private val cam = RoomCamera()

    @Test
    fun `nearer is bigger lower and occludes`() {
        val back = RoomEngine.project(0.5, 0.1, 0.0, 400.0, 640.0, cam)
        val front = RoomEngine.project(0.5, 0.9, 0.0, 400.0, 640.0, cam)
        assertTrue(front.y > back.y)
        assertTrue(
            RoomEngine.depthScale(0.9, cam) > RoomEngine.depthScale(0.1, cam)
        )
        val order = RoomEngine.drawOrder(
            listOf(
                Triple("front", 0.9, false),
                Triple("back", 0.1, false),
                Triple("pinned", 0.1, true)
            )
        )
        assertEquals(listOf("back", "front", "pinned"), order)
    }

    @Test
    fun `project and unproject round trip on the floor`() {
        val p = RoomEngine.project(0.3, 0.6, 0.0, 400.0, 640.0, cam)
        val (x, z) = RoomEngine.unprojectFloor(p.x, p.y, 400.0, 640.0, cam)
        assertEquals(0.3, x, 0.02)
        assertEquals(0.6, z, 0.02)
    }

    @Test
    fun `camera presets clamp and lock survives`() {
        val locked = RoomCamera(locked = true).withPreset(CameraPreset.CLOSE)
        assertTrue(locked.locked)
        assertEquals(1.35, locked.zoom, 0.001)
        val wild = RoomCamera(panX = 9.0, tilt = -9.0, zoom = 9.0).clamped()
        assertEquals(0.35, wild.panX, 0.001)
        assertEquals(-0.2, wild.tilt, 0.001)
        assertEquals(1.6, wild.zoom, 0.001)
        assertEquals(cam, RoomCamera.decode(cam.encode()))
        assertEquals(RoomCamera(), RoomCamera.decode("junk"))
        assertTrue(RoomCamera(locked = true).reset().locked)
    }

    @Test
    fun `shells clamp relative positions`() {
        assertFalse(RoomEngine.isInsideShell(RoomShell.L_SHAPE, 0.9, 0.1))
        assertTrue(RoomEngine.isInsideShell(RoomShell.L_SHAPE, 0.5, 0.1))
        val (x, z) = RoomEngine.clampToShell(RoomShell.L_SHAPE, 0.9, 0.1)
        assertTrue(RoomEngine.isInsideShell(RoomShell.L_SHAPE, x, z))
        // Same relative spot survives a shell change when valid.
        val (x2, z2) = RoomEngine.clampToShell(RoomShell.LOFT, 0.3, 0.6)
        assertEquals(0.3, x2, 0.001)
        assertEquals(0.6, z2, 0.001)
        assertEquals(0, RoomEngine.windowQuads(RoomShell.GARDEN, 400.0, 640.0, cam).size)
        assertEquals(3, RoomEngine.windowQuads(RoomShell.LOFT, 400.0, 640.0, cam).size)
    }

    @Test
    fun `zones snap logically and grid is optional`() {
        assertEquals(RoomZone.WALL_BACK, RoomEngine.snapZone(0.5, 0.05))
        assertEquals(RoomZone.WALL_LEFT, RoomEngine.snapZone(0.05, 0.6))
        assertEquals(RoomZone.FLOOR, RoomEngine.snapZone(0.5, 0.6))
        val (gx, gz) = RoomEngine.applyGrid(0.513, 0.587, grid = true)
        assertEquals(0.5, gx, 0.001)
        assertEquals(0.6, gz, 0.001)
        val (fx, _) = RoomEngine.applyGrid(0.513, 0.587, grid = false)
        assertEquals(0.513, fx, 0.001)
    }

    @Test
    fun `surfaces manual beats app look beats shell`() {
        val manual = RoomEngine.resolveSurfaces(
            RoomShell.STUDIO, followAppLook = true,
            appLookMaterial = RoomMaterial.STONE,
            manualFloor = RoomMaterial.FABRIC, manualWall = null
        )
        assertEquals(RoomMaterial.FABRIC, manual.floor)
        assertFalse(manual.fromAppLook)
        val followed = RoomEngine.resolveSurfaces(
            RoomShell.STUDIO, followAppLook = true,
            appLookMaterial = RoomMaterial.STONE,
            manualFloor = null, manualWall = null
        )
        assertEquals(RoomMaterial.STONE, followed.floor)
        assertTrue(followed.fromAppLook)
        val shell = RoomEngine.resolveSurfaces(
            RoomShell.GARDEN, followAppLook = false,
            appLookMaterial = RoomMaterial.STONE,
            manualFloor = null, manualWall = null
        )
        assertEquals(RoomMaterial.PLANT, shell.floor)
    }

    @Test
    fun `light follows phone time and lamp overrides`() {
        val noon = RoomEngine.lightFor(12, 0, followPhoneTime = true, manualLamp = null)
        assertFalse(noon.isNight)
        assertTrue(noon.brightness > 0.9)
        val night = RoomEngine.lightFor(23, 0, followPhoneTime = true, manualLamp = null)
        assertTrue(night.isNight)
        assertTrue(night.lampOn)
        assertTrue(night.warmth > 0.8)
        val lampOff = RoomEngine.lightFor(23, 0, followPhoneTime = true, manualLamp = false)
        assertFalse(lampOff.lampOn)
        assertTrue(lampOff.brightness < night.brightness)
        val fixed = RoomEngine.lightFor(23, 0, followPhoneTime = false, manualLamp = null)
        assertFalse(fixed.isNight)
    }

    @Test
    fun `light room auto manual and off`() {
        assertTrue(RoomEngine.lightRoomActive("1", 8.0, 3))
        assertFalse(RoomEngine.lightRoomActive("0", 90.0, 99))
        assertTrue(RoomEngine.lightRoomActive("auto", 30.0, 3))
        assertTrue(RoomEngine.lightRoomActive(null, 8.0, 40))
        assertFalse(RoomEngine.lightRoomActive("auto", 8.0, 5))
    }

    @Test
    fun `box faces and shadow are sane`() {
        val box = RoomEngine.projectBox(
            0.5, 0.6, 0.22, 0.16, 0.8,
            width = 400.0, height = 640.0, camera = cam
        )
        assertEquals(4, box.front.size)
        assertEquals(4, box.top.size)
        assertTrue(box.shadowRx > box.shadowRy)
        assertTrue(box.front[0].y < box.front[2].y) // top above base
        val wall = RoomEngine.projectBox(
            0.5, 0.03, 0.3, 0.04, 0.5, baseUp = 0.45,
            width = 400.0, height = 640.0, camera = cam
        )
        assertTrue(wall.anchor.y < box.anchor.y)
    }

    @Test
    fun `default positions stay in the room`() {
        for (count in listOf(1, 4, 9, 16)) {
            for (i in 0 until count) {
                val (x, z) = RoomEngine.defaultPosition(i, count)
                assertTrue(x in 0.02..0.98 && z in 0.02..0.98)
            }
        }
        assertEquals(0.82, RoomEngine.scaleFactor("small"), 0.001)
        assertEquals(1.0, RoomEngine.scaleFactor(null), 0.001)
    }
}
