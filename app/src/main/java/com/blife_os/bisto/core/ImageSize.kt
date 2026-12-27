package com.blife_os.bisto.core

/**
 * How wide a picture sits on the page.
 *
 * The size belongs to the block, not to the screen, so it survives a reload and travels with the
 * note. It is stored in the block's own data field as a plain fraction of the page width, which
 * keeps the image's line of Markdown untouched and readable by any other tool.
 */
/** Which side of the page a picture sits on when it is narrower than the page. */
enum class ImageAlign { START, CENTER, END }

/** Everything a block's data field says about its picture: how wide, and where it sits. */
data class ImageMeta(val scale: Float, val align: ImageAlign)

object ImageSize {

    const val FULL = 1f
    const val MIN = 0.25f
    private const val STEP = 0.25f

    /** The width fraction stored in a block's data, or the full width when it says nothing. */
    fun parse(data: String): Float {
        val value = data.split(",")
            .map { it.trim() }
            .firstOrNull { it.startsWith("scale=") }
            ?.removePrefix("scale=")
            ?.toFloatOrNull()
            ?: return FULL
        return value.coerceIn(MIN, FULL)
    }

    /** The data field for a block that should draw at [scale], keeping anything else it carried. */
    fun encode(data: String, scale: Float): String {
        val kept = data.split(",").map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("scale=") }
        val next = kept + ("scale=" + format(scale.coerceIn(MIN, FULL)))
        return next.joinToString(",")
    }

    /**
     * The size and alignment stored in a block's data. Data written before alignment existed
     * (a bare `scale=...`, or nothing) reads as centred, which is where a narrower picture
     * already sat; an alignment value this version does not know also reads as centred rather
     * than failing.
     */
    fun parseMeta(data: String): ImageMeta {
        val align = data.split(",")
            .map { it.trim() }
            .firstOrNull { it.startsWith("align=") }
            ?.removePrefix("align=")
            ?.let { value -> ImageAlign.values().firstOrNull { it.name.equals(value, ignoreCase = true) } }
            ?: ImageAlign.CENTER
        return ImageMeta(parse(data), align)
    }

    /**
     * The data field for a block that should draw at [scale] aligned to [align], keeping any
     * other keys it carried (including ones a future version wrote) untouched.
     */
    fun encodeMeta(data: String, scale: Float, align: ImageAlign): String {
        val kept = data.split(",").map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("scale=") && !it.startsWith("align=") }
        val next = kept + ("scale=" + format(scale.coerceIn(MIN, FULL))) +
            ("align=" + align.name.lowercase())
        return next.joinToString(",")
    }

    /** One step wider or narrower, stopping at the page width and at a quarter of it. */
    fun step(scale: Float, wider: Boolean): Float {
        val moved = if (wider) scale + STEP else scale - STEP
        return (Math.round(moved / STEP) * STEP).coerceIn(MIN, FULL)
    }

    private fun format(value: Float): String {
        val rounded = Math.round(value * 100f) / 100f
        return if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
    }
}
