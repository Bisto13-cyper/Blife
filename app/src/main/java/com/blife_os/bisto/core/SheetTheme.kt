package com.blife_os.bisto.core

/**
 * What a table is painted with, in four colours and nothing else.
 *
 * The four are the ground the table sits on, the ink it is written in, the header row, and the
 * computed area (the column footers and the special rows). Any of them can be left to the app -
 * an empty value means "like the app" - so a theme only stores what he actually chose, and a table
 * with no theme at all keeps following the app's own colours.
 *
 * Themes are separate from the app's themes: they belong to Sheets, they can be saved by name, and
 * the same one can be put on any table.
 */
data class SheetTheme(
    val name: String = "",
    /** #RRGGBB, or empty for "like the app". */
    val ground: String = "",
    val ink: String = "",
    val header: String = "",
    val computed: String = ""
) {
    val blank: Boolean get() = ground.isBlank() && ink.isBlank() && header.isBlank() && computed.isBlank()
    val named: Boolean get() = name.isNotBlank()
}

/** The colours actually drawn, once the app's own colours have filled the gaps. */
data class SheetPalette(
    val ground: Long,
    val ink: Long,
    val header: Long,
    val computed: Long,
    val line: Long,
    /** True when the table paints its own ground instead of the app's. */
    val painted: Boolean
)

object SheetThemes {

    /** A stored theme: four values and a name, one line each, so an old value never breaks it. */
    fun encode(theme: SheetTheme): String = listOf(
        "name=" + theme.name.replace("\n", " "),
        "ground=" + theme.ground,
        "ink=" + theme.ink,
        "header=" + theme.header,
        "computed=" + theme.computed
    ).joinToString("\n")

    fun decode(stored: String?): SheetTheme {
        if (stored.isNullOrBlank()) return SheetTheme()
        val values = stored.split("\n")
            .mapNotNull { line ->
                val at = line.indexOf('=')
                if (at <= 0) null else line.substring(0, at).trim() to line.substring(at + 1).trim()
            }
            .toMap()
        return SheetTheme(
            name = values["name"].orEmpty(),
            ground = values["ground"].orEmpty(),
            ink = values["ink"].orEmpty(),
            header = values["header"].orEmpty(),
            computed = values["computed"].orEmpty()
        )
    }

    /** The saved themes he can put on a table, in the order he saved them. */
    fun savedThemes(stored: String?): List<SheetTheme> =
        stored.orEmpty()
            .split("\u001E")
            .map { decode(it) }
            .filter { it.named }

    fun encodeSaved(themes: List<SheetTheme>): String =
        themes.filter { it.named }.joinToString("\u001E") { encode(it) }

    /** A name is usable when it is not blank, not too long, and not already taken. */
    fun nameProblem(name: String, existing: List<SheetTheme>): GroupNameProblem? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> GroupNameProblem.EMPTY
            trimmed.length > 40 -> GroupNameProblem.TOO_LONG
            existing.any { it.name.equals(trimmed, ignoreCase = true) } -> GroupNameProblem.DUPLICATE
            else -> null
        }
    }

    /** Adds or replaces a saved theme by name, so saving twice does not make two of it. */
    fun withSaved(themes: List<SheetTheme>, theme: SheetTheme): List<SheetTheme> {
        val named = theme.copy(name = theme.name.trim())
        if (!named.named) return themes
        val without = themes.filterNot { it.name.equals(named.name, ignoreCase = true) }
        return without + named
    }

    fun without(themes: List<SheetTheme>, name: String): List<SheetTheme> =
        themes.filterNot { it.name.equals(name, ignoreCase = true) }

    /**
     * The colours to draw with. Every empty slot falls back to the app's own colours, and a ground
     * he chose gets an ink that can actually be read on it.
     */
    fun resolve(theme: SheetTheme, appGround: Long, appInk: Long): SheetPalette {
        val ground = SheetTints.parseHex(theme.ground) ?: appGround
        val painted = theme.ground.isNotBlank() && SheetTints.parseHex(theme.ground) != null
        val ink = SheetTints.parseHex(theme.ink) ?: if (painted) Contrast.readable(ground) else appInk
        val header = SheetTints.parseHex(theme.header)
            ?: if (painted) Contrast.blend(ground, if (Contrast.luminance(ground) > 0.5) Contrast.BLACK else Contrast.WHITE, 0.12f)
            else appGround
        val computed = SheetTints.parseHex(theme.computed)
            ?: Contrast.blend(ground, if (Contrast.luminance(ground) > 0.5) Contrast.BLACK else Contrast.WHITE, 0.08f)
        val line = Contrast.blend(ground, if (Contrast.luminance(ground) > 0.5) Contrast.BLACK else Contrast.WHITE, 0.25f)
        return SheetPalette(ground, ink, header, computed, line, painted)
    }
}
