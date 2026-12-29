package com.blife_os.bisto.core

/**
 * Colour arithmetic, so "can you read this?" is a number instead of an opinion.
 *
 * A colour is an ARGB [Long] here rather than a Compose [androidx.compose.ui.graphics.Color], so
 * the contrast of every page, ink and palette can be checked in a plain unit test without a screen.
 */
object Contrast {

    const val BLACK: Long = 0xFF000000L
    const val WHITE: Long = 0xFFFFFFFFL

    /** The accessibility floor for body text: 4.5:1. */
    const val BODY: Double = 4.5

    /** Enough for a coloured word or a dot that only has to be seen, not read. */
    const val GRAPHIC: Double = 3.0

    private fun channel(argb: Long, shift: Int): Double {
        val raw = ((argb shr shift) and 0xFFL).toInt()
        val srgb = raw / 255.0
        return if (srgb <= 0.03928) srgb / 12.92 else Math.pow((srgb + 0.055) / 1.055, 2.4)
    }

    fun luminance(argb: Long): Double =
        0.2126 * channel(argb, 16) + 0.7152 * channel(argb, 8) + 0.0722 * channel(argb, 0)

    fun ratio(a: Long, b: Long): Double {
        val first = luminance(a)
        val second = luminance(b)
        return (maxOf(first, second) + 0.05) / (minOf(first, second) + 0.05)
    }

    /** [base] with [tint] mixed into it, opaquely. Never returns a see-through colour. */
    fun blend(base: Long, tint: Long, amount: Float): Long {
        val t = amount.coerceIn(0f, 1f)
        fun mix(shift: Int): Long {
            val from = (base shr shift) and 0xFFL
            val to = (tint shr shift) and 0xFFL
            return (from + (to - from) * t).toLong().coerceIn(0L, 255L)
        }
        return 0xFF000000L or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    /** Black or white, whichever can actually be read on [ground]. */
    fun readable(ground: Long): Long =
        if (ratio(ground, WHITE) >= ratio(ground, BLACK)) WHITE else BLACK

    /**
     * [ink] moved towards black or white until it reaches [minimum] against [ground]. A colour that
     * already reads is returned untouched, so the palette he picks from is the palette he sees.
     */
    fun adjust(ink: Long, ground: Long, minimum: Double = GRAPHIC): Long {
        if (ratio(ink, ground) >= minimum) return ink
        val target = readable(ground)
        var step = 1
        while (step <= 20) {
            val candidate = blend(ink, target, step / 20f)
            if (ratio(candidate, ground) >= minimum) return candidate
            step += 1
        }
        return target
    }

    /** True when [ink] can be read on [ground] without changing it. */
    fun reads(ink: Long, ground: Long, minimum: Double = GRAPHIC): Boolean =
        ratio(ink, ground) >= minimum

    // ---------- analyzer (Phase 3): context pairs, levels, suggestions ----------

    /** What the foreground is for; the threshold follows the content, not taste. */
    enum class Context(val required: Double, val warningFloor: Double) {
        TEXT_ON_BACKGROUND(BODY, GRAPHIC),
        TABLE_TEXT_ON_CELL(BODY, GRAPHIC),
        HEADER_TEXT_ON_HEADER(BODY, GRAPHIC),
        BORDER_ON_BACKGROUND(GRAPHIC, 2.0),
        ICON_ON_BACKGROUND(GRAPHIC, 2.0),
        SELECTION_ON_BACKGROUND(GRAPHIC, 2.0)
    }

    enum class Level { GOOD, WARNING, CRITICAL }

    /**
     * One checked pair. [suggestion] is the closest colour to the foreground
     * (lightness moved the least, hue/saturation kept) that reaches the
     * context threshold — offered, never applied silently, and null when the
     * pair already passes. Keeping the original is always allowed: this
     * analysis informs, it never blocks or replaces.
     */
    data class Analysis(
        val foreground: String,
        val background: String,
        val context: Context,
        val ratio: Double,
        val level: Level,
        val suggestion: String?,
        /** Lightness distance of [suggestion] from the foreground, 0 when none. */
        val suggestionDelta: Float
    ) {
        val passes: Boolean get() = level == Level.GOOD
    }

    fun levelOf(ratio: Double, context: Context): Level = when {
        ratio >= context.required -> Level.GOOD
        ratio >= context.warningFloor -> Level.WARNING
        else -> Level.CRITICAL
    }

    /**
     * Analyse a `#RRGGBB` pair in [context]; null when either side is not a
     * colour (malformed input is "unknown", never a fabricated verdict).
     */
    fun analyze(foreground: String?, background: String?, context: Context): Analysis? {
        val fg = BlifeColor.normalize(foreground) ?: return null
        val bg = BlifeColor.normalize(background) ?: return null
        val value = ratio(BlifeColor.argb(fg)!!, BlifeColor.argb(bg)!!)
        val level = levelOf(value, context)
        val suggestion = if (level == Level.GOOD) null
            else suggest(fg, bg, context.required)
        val delta = if (suggestion == null) 0f else kotlin.math.abs(
            (BlifeColor.hslOf(suggestion)?.lightness ?: 0f) -
                (BlifeColor.hslOf(fg)?.lightness ?: 0f)
        )
        return Analysis(fg, bg, context, value, level, suggestion, delta)
    }

    /**
     * The closest passing alternative to [foreground] on [background]:
     * lightness walks outward in 0.01 steps in both directions (darker and
     * lighter), hue and saturation untouched, and the first step that
     * reaches [minimum] wins — so the change is the smallest one that
     * works. Returns the foreground itself when it already passes, and
     * black/white (whichever reads) in the unreachable corner where no
     * lightness of this hue can pass. Null on malformed input.
     */
    fun suggest(foreground: String?, background: String?, minimum: Double = BODY): String? {
        val fg = BlifeColor.normalize(foreground) ?: return null
        val bg = BlifeColor.normalize(background) ?: return null
        val bgArgb = BlifeColor.argb(bg)!!
        if (ratio(BlifeColor.argb(fg)!!, bgArgb) >= minimum) return fg
        val hsl = BlifeColor.hslOf(fg) ?: return null
        var step = 1
        while (step <= 100) {
            val distance = step * 0.01f
            // Try the direction away from the background's lightness first
            // at each distance, but both are checked before stepping further,
            // so the winner is always a closest passing colour.
            val bgLight = BlifeColor.hslOf(bg)?.lightness ?: 0.5f
            val order = if (hsl.lightness <= bgLight) listOf(-distance, distance)
                else listOf(distance, -distance)
            for (offset in order) {
                val lightness = hsl.lightness + offset
                if (lightness < 0f || lightness > 1f) continue
                val candidate = BlifeColor.hexOf(hsl.copy(lightness = lightness))
                if (ratio(BlifeColor.argb(candidate)!!, bgArgb) >= minimum) {
                    return candidate
                }
            }
            step += 1
        }
        return BlifeColor.hex(readable(bgArgb))
    }
}
