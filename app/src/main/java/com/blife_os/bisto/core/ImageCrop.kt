package com.blife_os.bisto.core

import kotlin.math.roundToInt

/**
 * Cropping a picture on the page, without touching the picture.
 *
 * The crop is a rectangle in fractions of the image's own size
 * (0..1 on both axes), stored in the block's data field beside the
 * scale and alignment as permille integers:
 *
 *     crop=100-0-900-1000
 *
 * (left-top-right-bottom). The file on disk and the Markdown line are
 * never modified — the page simply draws that window of the picture —
 * so clearing the crop always brings the whole picture back, backup
 * carries it with the data field it already carries, and Markdown
 * export keeps referencing the original file (the export warning
 * names image layout, crop included, as app-only). A block with no
 * `crop` key — every image written before this existed — draws whole,
 * exactly as before. Malformed values read as no crop, never a crash.
 */

/** The visible window of an image, as fractions of its width/height. */
data class CropRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    val isFull: Boolean
        get() = left <= 0f && top <= 0f && right >= 1f && bottom >= 1f
}

object ImageCrop {

    const val KEY = "crop"

    /** The smallest window, as a fraction of the image: below this a
     *  crop is a sliver nobody can aim at or undo by dragging. */
    const val MIN_SIZE = 0.05f

    val FULL = CropRect(0f, 0f, 1f, 1f)

    /** The crop stored in a block's data, or null for the whole image. */
    fun parse(data: String): CropRect? {
        val value = data.split(",")
            .map { it.trim() }
            .firstOrNull { it.startsWith("$KEY=") }
            ?.removePrefix("$KEY=")
            ?: return null
        val numbers = value.split("-").map { it.toIntOrNull() }
        if (numbers.size != 4 || numbers.any { it == null }) return null
        val rect = sanitise(
            CropRect(
                numbers[0]!! / 1000f, numbers[1]!! / 1000f,
                numbers[2]!! / 1000f, numbers[3]!! / 1000f
            )
        )
        return if (rect.isFull) null else rect
    }

    /**
     * [data] with the crop set, every other key (scale, align, and
     * anything a future version wrote) kept. A null or full-frame crop
     * removes the key, so an uncropped image's data is byte-identical
     * to one that never cropped.
     */
    fun encode(data: String, crop: CropRect?): String {
        val kept = data.split(",").map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("$KEY=") }
        val clean = crop?.let { sanitise(it) }
        val parts = if (clean == null || clean.isFull) {
            kept
        } else {
            kept + (KEY + "=" + listOf(
                clean.left, clean.top, clean.right, clean.bottom
            ).joinToString("-") { (it * 1000f).roundToInt().toString() })
        }
        return parts.joinToString(",")
    }

    /**
     * A rectangle safe to draw: inside the image, left before right
     * and top before bottom, at least [MIN_SIZE] on both axes. The
     * window is shifted rather than shrunk where it can be, so
     * dragging an edge past the opposite edge stops at the minimum
     * instead of flipping the crop inside out.
     */
    fun sanitise(crop: CropRect): CropRect {
        fun axis(start: Float, end: Float): Pair<Float, Float> {
            var from = start.coerceIn(0f, 1f - MIN_SIZE)
            var to = end.coerceIn(MIN_SIZE, 1f)
            if (to - from < MIN_SIZE) {
                to = (from + MIN_SIZE).coerceAtMost(1f)
                from = (to - MIN_SIZE).coerceAtLeast(0f)
            }
            return from to to
        }
        val (left, right) = axis(crop.left, crop.right)
        val (top, bottom) = axis(crop.top, crop.bottom)
        return CropRect(left, top, right, bottom)
    }

    /** Which edge a crop handle drags. */
    enum class Edge { LEFT, TOP, RIGHT, BOTTOM }

    /**
     * The crop after dragging [edge] by [delta] (a fraction of the
     * image's width for LEFT/RIGHT, of its height for TOP/BOTTOM).
     * The edge stops at the image boundary and at [MIN_SIZE] from the
     * opposite edge; the other three edges never move.
     */
    fun moveEdge(crop: CropRect, edge: Edge, delta: Float): CropRect {
        val clean = sanitise(crop)
        return sanitise(
            when (edge) {
                Edge.LEFT -> clean.copy(
                    left = (clean.left + delta)
                        .coerceIn(0f, clean.right - MIN_SIZE)
                )
                Edge.RIGHT -> clean.copy(
                    right = (clean.right + delta)
                        .coerceIn(clean.left + MIN_SIZE, 1f)
                )
                Edge.TOP -> clean.copy(
                    top = (clean.top + delta)
                        .coerceIn(0f, clean.bottom - MIN_SIZE)
                )
                Edge.BOTTOM -> clean.copy(
                    bottom = (clean.bottom + delta)
                        .coerceIn(clean.top + MIN_SIZE, 1f)
                )
            }
        )
    }

    /** The whole window moved by ([dx], [dy]) fractions, size kept,
     *  stopping at the image edges — dragging inside the crop frame. */
    fun move(crop: CropRect, dx: Float, dy: Float): CropRect {
        val clean = sanitise(crop)
        val left = (clean.left + dx).coerceIn(0f, 1f - clean.width)
        val top = (clean.top + dy).coerceIn(0f, 1f - clean.height)
        return CropRect(left, top, left + clean.width, top + clean.height)
    }

    /**
     * The largest centred window of the image whose displayed shape is
     * [ratio] (width ÷ height), given the image's own [imageAspect]
     * (width ÷ height). A null ratio is the whole image. The window
     * is centred on the current crop's centre where it fits, so
     * choosing a preset refines the framing instead of jumping to the
     * middle of the picture.
     */
    fun preset(
        current: CropRect?,
        ratio: Float?,
        imageAspect: Float
    ): CropRect {
        if (ratio == null || ratio <= 0f || imageAspect <= 0f) return FULL
        // Displayed ratio = (w * imageW) / (h * imageH)
        //                 = (w / h) * imageAspect, so w/h = ratio/imageAspect.
        val windowRatio = ratio / imageAspect
        val width: Float
        val height: Float
        if (windowRatio >= 1f) {
            width = 1f
            height = 1f / windowRatio
        } else {
            width = windowRatio
            height = 1f
        }
        val centreX = current?.let { (it.left + it.right) / 2f } ?: 0.5f
        val centreY = current?.let { (it.top + it.bottom) / 2f } ?: 0.5f
        val left = (centreX - width / 2f).coerceIn(0f, 1f - width)
        val top = (centreY - height / 2f).coerceIn(0f, 1f - height)
        return sanitise(CropRect(left, top, left + width, top + height))
    }

    /** The displayed width÷height of [crop] of an image with
     *  [imageAspect]; what the page reserves height for. */
    fun displayAspect(crop: CropRect?, imageAspect: Float): Float {
        if (imageAspect <= 0f) return 1f
        val clean = crop?.let { sanitise(it) } ?: return imageAspect
        return (clean.width / clean.height) * imageAspect
    }

    /** A pixel rectangle inside a bitmap, for drawing the window. */
    data class PixelRect(val left: Int, val top: Int, val width: Int, val height: Int)

    /**
     * [crop] in pixels of a [bitmapWidth] × [bitmapHeight] bitmap:
     * always at least one pixel, always inside the bitmap, so the
     * draw call can never be handed an empty or out-of-range source.
     */
    fun pixelRect(crop: CropRect?, bitmapWidth: Int, bitmapHeight: Int): PixelRect {
        val w = bitmapWidth.coerceAtLeast(1)
        val h = bitmapHeight.coerceAtLeast(1)
        val clean = crop?.let { sanitise(it) } ?: return PixelRect(0, 0, w, h)
        val left = (clean.left * w).roundToInt().coerceIn(0, w - 1)
        val top = (clean.top * h).roundToInt().coerceIn(0, h - 1)
        val right = (clean.right * w).roundToInt().coerceIn(left + 1, w)
        val bottom = (clean.bottom * h).roundToInt().coerceIn(top + 1, h)
        return PixelRect(left, top, right - left, bottom - top)
    }
}
