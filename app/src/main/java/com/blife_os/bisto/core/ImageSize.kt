package com.blife_os.bisto.core

/**
 * How wide a picture sits on the page.
 *
 * The size belongs to the block, not to the screen, so it survives a reload and travels with the
 * note. It is stored in the block's own data field as a plain fraction of the page width, which
 * keeps the image's line of Markdown untouched and readable by any other tool.
 */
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
