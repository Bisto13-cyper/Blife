package com.blife_os.bisto.core

import java.util.Locale

/**
 * The Notes/Ideas-wide editor settings that are not a page look: page margin, line spacing,
 * toolbar density and page-turn animation. Kept pure so the choices the settings screen offers
 * are exactly the values the editor can draw, and a stored value from an older build (or a
 * restored backup) is clamped to a real choice instead of breaking layout.
 */
object NotesSettings {

    /**
     * Page side margins in dp, any value from 10 to 32 (settings spec §2.3C).
     * 18 is what the editor always used, so it stays the default. The old
     * five chip values are all inside the range and keep working untouched.
     */
    const val MIN_MARGIN_DP = 10
    const val MAX_MARGIN_DP = 32
    val marginChoicesDp: List<Int> = (MIN_MARGIN_DP..MAX_MARGIN_DP).toList()
    const val DEFAULT_MARGIN_DP = 18

    /** Line-height multipliers over the page font size (spec §2.1H, exact set). */
    val lineSpacingChoices: List<Float> = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    const val DEFAULT_LINE_SPACING = 1.5f

    /** Text sizes the Appearance block offers, 12 to 20 (spec §2.1G). */
    val textSizeChoices: List<Int> = (12..20).toList()
    const val DEFAULT_TEXT_SIZE = 16

    /** A stored margin kept inside 10..32; nonsense falls back to default. */
    fun clampMarginDp(stored: Int): Int =
        if (stored <= 0) DEFAULT_MARGIN_DP else stored.coerceIn(MIN_MARGIN_DP, MAX_MARGIN_DP)

    /**
     * A stored text size for the 12..20 block. A page that chose a larger
     * size before this range existed keeps it until the user picks a new
     * one — clamping here is only for values the block itself writes.
     */
    fun clampTextSize(stored: Float): Int =
        if (!stored.isFinite() || stored <= 0f) DEFAULT_TEXT_SIZE
        else stored.toInt().coerceIn(textSizeChoices.first(), textSizeChoices.last())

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

/** How pages are turned (spec §2.3A): exactly one method is active. */
enum class PageMovingMode {
    SWIPE, BUTTONS;

    companion object {
        fun fromKey(key: String?): PageMovingMode =
            entries.firstOrNull { it.name == key } ?: SWIPE
    }
}

/** Page-transition animation style (spec §2.3D); only styles the editor draws. */
enum class TransitionStyle {
    SLIDE, FADE, NONE;

    companion object {
        fun fromKey(key: String?): TransitionStyle =
            entries.firstOrNull { it.name == key } ?: SLIDE
    }
}

/** Page-transition speed: a multiplier on the standard slide duration. */
enum class TransitionSpeed(val scale: Float) {
    SLOW(1.6f), NORMAL(1f), FAST(0.55f);

    companion object {
        fun fromKey(key: String?): TransitionSpeed =
            entries.firstOrNull { it.name == key } ?: NORMAL
    }
}

/** Bottom-toolbar glyph size (spec §2.4C), independent of compact density. */
enum class ToolbarIconSize(val glyphSp: Int) {
    SMALL(13), MEDIUM(16), LARGE(19);

    companion object {
        fun fromKey(key: String?): ToolbarIconSize =
            entries.firstOrNull { it.name == key } ?: MEDIUM
    }
}

/**
 * The template a new page starts from (spec §2.1K). A template is starting
 * words plus the paper they sit on; choosing one never touches existing
 * pages. Headings are plain Markdown the editor already renders.
 */
enum class PageTemplate(val key: String, val paper: String, val content: String) {
    BLANK("blank", PaperStyle.BLANK.key, ""),
    RULED("ruled", PaperStyle.RULED.key, ""),
    JOURNAL("journal", PaperStyle.RULED.key, "# \n\n## Today\n\n- \n"),
    CHECKLIST("checklist", PaperStyle.BLANK.key, "- [ ] \n"),
    MEETING("meeting", PaperStyle.BLANK.key, "# Meeting\n\n## Notes\n\n- \n\n## Actions\n\n- [ ] \n"),
    CORNELL("cornell", PaperStyle.GRID.key, "# \n\n## Cues\n\n- \n\n## Notes\n\n\n## Summary\n\n");

    companion object {
        fun fromKey(key: String?): PageTemplate =
            entries.firstOrNull { it.key == key } ?: BLANK
    }
}
