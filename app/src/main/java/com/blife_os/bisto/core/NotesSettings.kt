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
     * Heading-size scales over the historic heading sizes (H1 26sp,
     * H2 22sp, H3 19sp). 1.0 is exactly what the editor always drew, so
     * it stays the default and old pages render unchanged.
     */
    val headingScaleChoices: List<Float> = listOf(0.85f, 1.0f, 1.15f, 1.3f)
    const val DEFAULT_HEADING_SCALE = 1.0f

    /** A stored heading scale snapped to the nearest offered choice. */
    fun clampHeadingScale(stored: Float): Float =
        if (!stored.isFinite() || stored <= 0f) DEFAULT_HEADING_SCALE
        else headingScaleChoices.minByOrNull { kotlin.math.abs(it - stored) }
            ?: DEFAULT_HEADING_SCALE

    /** The drawn size of a heading [level] (1..3) at [scale], in sp. */
    fun headingSp(level: Int, scale: Float): Float {
        val base = when (level) {
            1 -> 26f
            2 -> 22f
            else -> 19f
        }
        return base * clampHeadingScale(scale)
    }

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

/**
 * The two document sections. Notes and Ideas each own their general
 * settings store (defaults, external/top/bottom toolbar colours, layout
 * and toolbar behaviour): changing one section never changes the other.
 * Saved themes are the one deliberate exception — they are global, shared
 * by both sections, organised by user categories (see [NotesThemes]).
 */
enum class DocumentSection(val ownerKind: String) {
    NOTES("note"),
    IDEAS("idea");

    companion object {
        fun fromOwnerKind(ownerKind: String): DocumentSection =
            if (ownerKind == IDEAS.ownerKind) IDEAS else NOTES
    }
}

/**
 * The three scopes a page-changing setting can be applied to, chosen in
 * the small centred popup before anything is written. The scopes never
 * merge: this page's override, every page of this document, or the
 * section defaults new pages start from.
 */
enum class PageSettingScope { THIS_PAGE, ALL_PAGES_IN_DOCUMENT, NEW_PAGES }

/**
 * Settings Filter criteria, distinct from Search: Search matches text,
 * Filter narrows by what a setting is. A row declares its kind and
 * whether it differs from its default; the filter decides visibility.
 */
enum class SettingsFilter { ALL, CHANGED, COLORS, BEHAVIOUR }

enum class SettingsRowKind { COLOR, BEHAVIOUR, OTHER }

object SettingsFiltering {
    fun matches(
        filter: SettingsFilter,
        kind: SettingsRowKind,
        changedFromDefault: Boolean
    ): Boolean = when (filter) {
        SettingsFilter.ALL -> true
        SettingsFilter.CHANGED -> changedFromDefault
        SettingsFilter.COLORS -> kind == SettingsRowKind.COLOR
        SettingsFilter.BEHAVIOUR -> kind == SettingsRowKind.BEHAVIOUR
    }

    /** Search: blank matches all; otherwise title or group must contain it. */
    fun matchesSearch(query: String, title: String, group: String = ""): Boolean {
        val clean = query.trim()
        return clean.isEmpty() ||
            title.contains(clean, ignoreCase = true) ||
            group.contains(clean, ignoreCase = true)
    }
}
