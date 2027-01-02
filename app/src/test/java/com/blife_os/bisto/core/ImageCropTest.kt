package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Image crop: the permille codec in block data (other keys kept,
 * full frame removes the key), sanitising, edge/window dragging
 * maths, aspect presets centred on the current framing, and pixel
 * rectangles that are always drawable. The image file and Markdown
 * line are never touched; an old block has no crop key and draws
 * whole.
 */
class ImageCropTest {

    private fun assertCrop(
        expected: CropRect, actual: CropRect?, delta: Float = 0.001f
    ) {
        val rect = actual ?: throw AssertionError("crop was null")
        assertEquals(expected.left, rect.left, delta)
        assertEquals(expected.top, rect.top, delta)
        assertEquals(expected.right, rect.right, delta)
        assertEquals(expected.bottom, rect.bottom, delta)
    }

    @Test
    fun old_image_data_has_no_crop() {
        assertNull(ImageCrop.parse(""))
        assertNull(ImageCrop.parse("scale=0.5,align=center"))
        assertNull(ImageCrop.parse("crop=nonsense"))
        assertNull(ImageCrop.parse("crop=0-0-1000-1000"))
    }

    @Test
    fun codec_round_trips_and_keeps_other_keys() {
        val crop = CropRect(0.1f, 0.2f, 0.9f, 0.8f)
        val data = ImageCrop.encode("scale=0.5,align=start", crop)
        assertTrue(data.contains("scale=0.5"))
        assertTrue(data.contains("align=start"))
        assertCrop(crop, ImageCrop.parse(data))
        // Clearing (or a full frame) removes the key byte-identically.
        assertEquals("scale=0.5,align=start", ImageCrop.encode(data, null))
        assertEquals(
            "scale=0.5,align=start",
            ImageCrop.encode(data, ImageCrop.FULL)
        )
        // Scale/alignment writes keep the crop (encodeMeta keeps
        // unknown keys, which is what makes resize-after-crop safe).
        val resized = ImageSize.encodeMeta(data, 0.75f, ImageAlign.END)
        assertCrop(crop, ImageCrop.parse(resized))
    }

    @Test
    fun sanitise_clamps_inside_and_enforces_minimum() {
        assertCrop(
            CropRect(0f, 0f, 1f, 1f),
            ImageCrop.sanitise(CropRect(-0.5f, -1f, 2f, 3f))
        )
        val tiny = ImageCrop.sanitise(CropRect(0.5f, 0.5f, 0.51f, 0.49f))
        assertTrue(tiny.width >= ImageCrop.MIN_SIZE - 0.0001f)
        assertTrue(tiny.height >= ImageCrop.MIN_SIZE - 0.0001f)
        assertTrue(tiny.left < tiny.right && tiny.top < tiny.bottom)
    }

    @Test
    fun dragging_an_edge_stops_at_boundary_and_minimum() {
        val crop = CropRect(0.2f, 0.2f, 0.8f, 0.8f)
        assertCrop(
            CropRect(0.3f, 0.2f, 0.8f, 0.8f),
            ImageCrop.moveEdge(crop, ImageCrop.Edge.LEFT, 0.1f)
        )
        // Past the opposite edge: stops at the minimum width.
        val squeezed = ImageCrop.moveEdge(crop, ImageCrop.Edge.LEFT, 0.9f)
        assertEquals(ImageCrop.MIN_SIZE, squeezed.width, 0.001f)
        assertEquals(0.8f, squeezed.right, 0.001f)
        // Past the image edge: stops at the boundary.
        assertCrop(
            CropRect(0.2f, 0.2f, 1f, 0.8f),
            ImageCrop.moveEdge(crop, ImageCrop.Edge.RIGHT, 0.9f)
        )
        assertCrop(
            CropRect(0.2f, 0f, 0.8f, 0.8f),
            ImageCrop.moveEdge(crop, ImageCrop.Edge.TOP, -0.9f)
        )
    }

    @Test
    fun moving_the_window_keeps_size_and_stops_at_edges() {
        val crop = CropRect(0.2f, 0.2f, 0.6f, 0.6f)
        assertCrop(
            CropRect(0.3f, 0.1f, 0.7f, 0.5f),
            ImageCrop.move(crop, 0.1f, -0.1f)
        )
        assertCrop(
            CropRect(0.6f, 0.6f, 1f, 1f),
            ImageCrop.move(crop, 0.9f, 0.9f)
        )
    }

    @Test
    fun presets_are_centred_windows_of_the_asked_shape() {
        // Square from a 2:1 image: half the width, all the height.
        val square = ImageCrop.preset(null, 1f, imageAspect = 2f)
        assertCrop(CropRect(0.25f, 0f, 0.75f, 1f), square)
        assertEquals(1f, ImageCrop.displayAspect(square, 2f), 0.001f)
        // 16:9 from a square image: full width, 9/16 of the height.
        val wide = ImageCrop.preset(null, 16f / 9f, imageAspect = 1f)
        assertEquals(16f / 9f, ImageCrop.displayAspect(wide, 1f), 0.001f)
        assertEquals(1f, wide.width, 0.001f)
        // Centred on the current framing, clamped inside.
        val current = CropRect(0f, 0f, 0.4f, 0.4f)
        val refined = ImageCrop.preset(current, 1f, imageAspect = 2f)
        assertEquals(0f, refined.left, 0.001f)
        assertEquals(0.5f, refined.width, 0.001f)
        // No ratio = whole image; nonsense inputs are safe.
        assertEquals(ImageCrop.FULL, ImageCrop.preset(square, null, 2f))
        assertEquals(ImageCrop.FULL, ImageCrop.preset(null, 1f, 0f))
    }

    @Test
    fun pixel_rect_is_always_inside_and_non_empty() {
        assertEquals(
            ImageCrop.PixelRect(0, 0, 400, 200),
            ImageCrop.pixelRect(null, 400, 200)
        )
        assertEquals(
            ImageCrop.PixelRect(100, 50, 200, 100),
            ImageCrop.pixelRect(CropRect(0.25f, 0.25f, 0.75f, 0.75f), 400, 200)
        )
        val sliver = ImageCrop.pixelRect(
            CropRect(0.999f, 0.999f, 1f, 1f), 10, 10
        )
        assertTrue(sliver.width >= 1 && sliver.height >= 1)
        assertTrue(sliver.left + sliver.width <= 10)
        assertTrue(sliver.top + sliver.height <= 10)
    }
}
