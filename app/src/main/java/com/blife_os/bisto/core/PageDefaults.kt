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
    val font: String = "sans",
    /** Margin-area colour (#RRGGBB), independent of the page colour; null = app ground. */
    val marginColor: String? = null,
    /**
     * Page background image (an `images/…` app file), drawn instead of the
     * solid page colour. The colour stays stored underneath, so removing
     * the image restores it exactly.
     */
    val backgroundImage: String? = null,
    /** Default paragraph alignment for blocks that never chose their own. */
    val alignment: String = BlockAlign.START.name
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
    val font: String? = null,
    val marginColor: String? = null,
    val backgroundImage: String? = null,
    val alignment: String? = null
) {
    val any: Boolean
        get() = paper != null || background != null || ink != null || fontSp != null ||
            font != null || marginColor != null || backgroundImage != null || alignment != null

    companion object {
        /**
         * The legacy per-document ink/size columns as overrides: an empty ink or a size of zero
         * (or less) meant "never chosen", so those become null (inherit) rather than a real
         * choice that would shadow the defaults forever.
         */
        fun fromDocument(ink: String, fontSp: Float): PageOverrides = PageOverrides(
            ink = ink.trim().ifEmpty { null },
            fontSp = fontSp.takeIf { it > 0f }
        )
    }
}

object PageDefaults {

    /** The document's own defaults, plus the two navigation choices that are not per page. */
    data class Document(
        val look: PageLook = PageLook(),
        val nav: PageNav = PageNav.HORIZONTAL,
        val separator: PageSeparator = PageSeparator.VERTICAL
    )

    /**
     * The one resolution rule for the three settings layers, field by field: the page's own
     * choice wins, then the document's, then the module default. Each field is decided on its
     * own, so a page that only chose its paper still inherits ink and size from below.
     */
    fun resolvePageLook(defaults: PageLook, document: PageOverrides, page: PageOverrides): PageLook =
        PageLook(
            paper = page.paper ?: document.paper ?: defaults.paper,
            background = page.background ?: document.background ?: defaults.background,
            ink = page.ink ?: document.ink ?: defaults.ink,
            fontSp = page.fontSp ?: document.fontSp ?: defaults.fontSp,
            font = page.font ?: document.font ?: defaults.font,
            marginColor = page.marginColor ?: document.marginColor ?: defaults.marginColor,
            backgroundImage = page.backgroundImage ?: document.backgroundImage
                ?: defaults.backgroundImage,
            alignment = page.alignment ?: document.alignment ?: defaults.alignment
        )

    /** The page as it will actually be drawn: its own choice wins, otherwise the default. */
    fun resolve(defaults: PageLook, overrides: PageOverrides): PageLook =
        resolvePageLook(defaults, PageOverrides(), overrides)

    /** Which of the page's settings are its own, for the "inherited or overridden" labels. */
    fun overridden(overrides: PageOverrides): Set<PageField> = buildSet {
        if (overrides.paper != null) add(PageField.PAPER)
        if (overrides.background != null) add(PageField.BACKGROUND)
        if (overrides.ink != null) add(PageField.INK)
        if (overrides.fontSp != null) add(PageField.SIZE)
        if (overrides.font != null) add(PageField.FONT)
        if (overrides.marginColor != null) add(PageField.MARGIN_COLOR)
        if (overrides.backgroundImage != null) add(PageField.BACKGROUND_IMAGE)
        if (overrides.alignment != null) add(PageField.ALIGNMENT)
    }

    /**
     * "Reset page to defaults": every field back to inherit at once. The page then resolves
     * exactly like a page that never chose anything — document layer, then default look.
     * Only this page's stored overrides are cleared; no other page is touched.
     */
    fun resetAll(overrides: PageOverrides): PageOverrides = PageOverrides()

    /** Puts one setting back to "inherit", which is what the reset control does. */
    fun reset(overrides: PageOverrides, field: PageField): PageOverrides = when (field) {
        PageField.PAPER -> overrides.copy(paper = null)
        PageField.BACKGROUND -> overrides.copy(background = null)
        PageField.INK -> overrides.copy(ink = null)
        PageField.SIZE -> overrides.copy(fontSp = null)
        PageField.FONT -> overrides.copy(font = null)
        PageField.MARGIN_COLOR -> overrides.copy(marginColor = null)
        PageField.BACKGROUND_IMAGE -> overrides.copy(backgroundImage = null)
        PageField.ALIGNMENT -> overrides.copy(alignment = null)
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
enum class PageField { PAPER, BACKGROUND, INK, SIZE, FONT, MARGIN_COLOR, BACKGROUND_IMAGE, ALIGNMENT }
