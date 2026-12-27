package com.blife_os.bisto.core

import java.util.Locale

/**
 * The Notes/Ideas-wide editor settings that are not a page look: page margin, line spacing,
 * toolbar density and page-turn animation. Kept pure so the choices the settings screen offers
 * are exactly the values the editor can draw, and a stored value from an older build (or a
 * restored backup) is clamped to a real choice instead of breaking layout.
 */
object NotesSettings {

    /** Page side margins in dp. 18 is what the editor always used, so it stays the default. */
    val marginChoicesDp: List<Int> = listOf(10, 14, 18, 24, 32)
    const val DEFAULT_MARGIN_DP = 18

    /** Line-height multipliers over the page font size. 1.5 is the historic value. */
    val lineSpacingChoices: List<Float> = listOf(1.25f, 1.5f, 1.75f, 2.0f)
    const val DEFAULT_LINE_SPACING = 1.5f

    /** A stored margin snapped to the nearest offered choice; nonsense falls back to default. */
    fun clampMarginDp(stored: Int): Int =
        if (stored <= 0) DEFAULT_MARGIN_DP
        else marginChoicesDp.minByOrNull { kotlin.math.abs(it - stored) } ?: DEFAULT_MARGIN_DP

    /** A stored line spacing snapped to the nearest offered choice. */
    fun clampLineSpacing(stored: Float): Float =
        if (!stored.isFinite() || stored <= 0f) DEFAULT_LINE_SPACING
        else lineSpacingChoices.minByOrNull { kotlin.math.abs(it - stored) }
            ?: DEFAULT_LINE_SPACING

    /**
     * Human storage size for the Storage/Media section: B, KB, MB or GB with one decimal
     * (none for whole bytes). Negative input is shown as zero — a size is never negative.
     */
    fun formatBytes(bytes: Long): String {
        val size = bytes.coerceAtLeast(0L)
        if (size < 1024L) return "$size B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = size.toDouble()
        var unit = "B"
        for (next in units) {
            if (value < 1024.0) break
            value /= 1024.0
            unit = next
        }
        return String.format(Locale.US, "%.1f %s", value, unit)
    }
}
