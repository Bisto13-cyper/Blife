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
}
