package com.blife_os.bisto.core

/** Which way the pages turn: left and right, or up and down. */
enum class PageNav { HORIZONTAL, VERTICAL }

/** The line drawn between pages, or none at all. */
enum class PageSeparator { NONE, VERTICAL, HORIZONTAL }

/**
 * How a page looks once the document's defaults and the page's own choices are put together.
 * Every value here is a real value - nothing is "unset" at this point.
 */
data class PageLook(
    val paper: String = PaperStyle.RULED.key,
    val background: String? = null,
    val ink: String = "auto",
    val fontSp: Float = 16f,
    val font: String = "sans"
)

/**
 * What a single page chose for itself. Null means "inherit", which is why a page only stores the
 * things he actually changed - changing a document default later still reaches every page that
 * never overrode it.
 */
data class PageOverrides(
    val paper: String? = null,
    val background: String? = null,
    val ink: String? = null,
    val fontSp: Float? = null,
    val font: String? = null
) {
    val any: Boolean
        get() = paper != null || background != null || ink != null || fontSp != null || font != null
}

object PageDefaults {

    /** The document's own defaults, plus the two navigation choices that are not per page. */
    data class Document(
        val look: PageLook = PageLook(),
        val nav: PageNav = PageNav.HORIZONTAL,
        val separator: PageSeparator = PageSeparator.VERTICAL
    )

    /** The page as it will actually be drawn: its own choice wins, otherwise the default. */
    fun resolve(defaults: PageLook, overrides: PageOverrides): PageLook = PageLook(
        paper = overrides.paper ?: defaults.paper,
        background = overrides.background ?: defaults.background,
        ink = overrides.ink ?: defaults.ink,
        fontSp = overrides.fontSp ?: defaults.fontSp,
        font = overrides.font ?: defaults.font
    )

    /** Which of the page's settings are its own, for the "inherited or overridden" labels. */
    fun overridden(overrides: PageOverrides): Set<PageField> = buildSet {
        if (overrides.paper != null) add(PageField.PAPER)
        if (overrides.background != null) add(PageField.BACKGROUND)
        if (overrides.ink != null) add(PageField.INK)
        if (overrides.fontSp != null) add(PageField.SIZE)
        if (overrides.font != null) add(PageField.FONT)
    }

    /** Puts one setting back to "inherit", which is what the reset control does. */
    fun reset(overrides: PageOverrides, field: PageField): PageOverrides = when (field) {
        PageField.PAPER -> overrides.copy(paper = null)
        PageField.BACKGROUND -> overrides.copy(background = null)
        PageField.INK -> overrides.copy(ink = null)
        PageField.SIZE -> overrides.copy(fontSp = null)
        PageField.FONT -> overrides.copy(font = null)
    }

    /**
     * How a bulk change reaches a set of pages. Pages that chose their own value are the reason
     * this exists: they must never be rewritten without being told first.
     */
    enum class BulkMode {
        /** Change every selected page, customised or not. */
        ALL,
        /** Change only the pages that still inherit the default. */
        INHERITED_ONLY
    }

    /** The pages a bulk change would actually touch, given the mode he chose. */
    fun targets(pages: List<Pair<Long, PageOverrides>>, field: PageField, mode: BulkMode): List<Long> =
        pages.filter { (_, overrides) ->
            mode == BulkMode.ALL || field !in overridden(overrides)
        }.map { it.first }

    /** True when at least one selected page would lose a choice it made. */
    fun losesCustomisation(pages: List<Pair<Long, PageOverrides>>, field: PageField): Boolean =
        pages.any { (_, overrides) -> field in overridden(overrides) }
}

/** The parts of a page's look that can be inherited or overridden one by one. */
enum class PageField { PAPER, BACKGROUND, INK, SIZE, FONT }
