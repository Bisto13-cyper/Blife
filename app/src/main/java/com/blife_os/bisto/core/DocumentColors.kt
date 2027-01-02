package com.blife_os.bisto.core

/**
 * Every colour a document already uses, for the colour picker's
 * eyedropper: ink runs in the text (palette and exact hex), table
 * colours, and each page's own background/margin/accent/ink choices,
 * plus whatever the caller adds (section defaults, external and
 * toolbar colours, saved themes). Highlight (`==…==`) carries no
 * stored colour of its own — it draws in the page accent — so the
 * accent is what represents it here.
 *
 * This is deliberately not screen sampling: arbitrary pixels would
 * need the MediaProjection screen-capture permission, which Blife
 * does not request. The picker labels that limit instead of faking it.
 */
object DocumentColors {

    /**
     * Distinct normalized #RRGGBB colours in first-seen order: text ink
     * first (what the writer actually coloured), then table colours,
     * then page choices, then [extra] (defaults/toolbars/themes).
     */
    fun collect(
        pageTexts: List<String>,
        tableColors: List<Tables.TableColors> = emptyList(),
        pageOverrides: List<PageOverrides> = emptyList(),
        extra: List<String?> = emptyList()
    ): List<String> {
        val out = linkedSetOf<String>()
        fun add(hex: String?) {
            BlifeColor.normalize(hex)?.let { out += it }
        }
        pageTexts.forEach { text ->
            NoteInkMarkup.runs(text).forEach { run ->
                add(run.hex ?: BlifeColor.hex(run.argb))
            }
        }
        tableColors.forEach { colors ->
            listOf(
                colors.background, colors.header, colors.border, colors.text,
                colors.headerText, colors.cellBackground, colors.alternateRow,
                colors.selectedCell
            ).forEach { add(it) }
        }
        pageOverrides.forEach { page ->
            add(page.background)
            add(page.marginColor)
            add(page.accentColor)
            add(page.ink)
        }
        extra.forEach { add(it) }
        return out.toList()
    }

    /** Every colour a saved theme would bring with it. */
    fun ofThemes(themes: List<NotesTheme>): List<String> =
        themes.flatMap { theme ->
            listOfNotNull(
                theme.look.background, theme.look.marginColor,
                theme.look.accentColor, BlifeColor.normalize(theme.look.ink),
                theme.externalColor, theme.topToolbarColor, theme.toolbarColor
            )
        }
}
