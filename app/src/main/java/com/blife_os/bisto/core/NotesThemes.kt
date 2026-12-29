package com.blife_os.bisto.core

/**
 * Saved Notes appearance themes (settings spec §2.1I/J, §7.3/§7.4).
 *
 * Two theme scopes exist in Blife and stay separate: **global themes** are
 * the app-wide [Look]s (Settings → Appearance), and **section themes** are
 * these — a named Notes appearance (page look plus the Notes-wide external
 * and toolbar colours) that applies to Notes only. Applying a section theme
 * writes the Notes defaults/external/toolbar values; it never rewrites a
 * page that chose its own overrides, and never touches another section.
 * Applying a global theme to Notes maps its colours onto those same Notes
 * values for that target only (see [fromLook]); the app-wide look itself
 * changes only through the explicit app-wide action in Appearance.
 */
data class NotesTheme(
    val name: String,
    val look: PageLook = PageLook(),
    val externalColor: String? = null,
    val topToolbarColor: String? = null,
    val toolbarColor: String? = null,
    val lineSpacing: Float = NotesSettings.DEFAULT_LINE_SPACING
)

object NotesThemes {

    const val SECTION = "notes"

    /** The theme a global [Look] becomes when applied to Notes only. */
    fun fromLook(look: Look): NotesTheme = NotesTheme(
        name = look.name,
        look = PageLook(
            background = BlifeColor.normalize(look.surface),
            ink = BlifeColor.normalize(look.ink) ?: "auto",
            marginColor = BlifeColor.normalize(look.background)
        ),
        externalColor = BlifeColor.normalize(look.background),
        toolbarColor = BlifeColor.normalize(look.surface)
    )

    fun nameProblem(name: String, existing: List<NotesTheme>): LookNameProblem? {
        val clean = name.trim()
        if (clean.isEmpty()) return LookNameProblem.EMPTY
        if (existing.any { it.name.equals(clean, ignoreCase = true) }) {
            return LookNameProblem.TAKEN
        }
        return null
    }

    /** A free name for a copy: "Sand", then "Sand 2", then "Sand 3". */
    fun freeName(base: String, existing: List<NotesTheme>): String {
        val clean = base.trim().ifEmpty { "Theme" }
        if (existing.none { it.name.equals(clean, ignoreCase = true) }) return clean
        var index = 2
        while (existing.any { it.name.equals("$clean $index", ignoreCase = true) }) index += 1
        return "$clean $index"
    }

    /** Replaces a theme with the same name, or adds it at the end. */
    fun withSaved(saved: List<NotesTheme>, theme: NotesTheme): List<NotesTheme> {
        val index = saved.indexOfFirst { it.name.equals(theme.name, ignoreCase = true) }
        return if (index >= 0) {
            saved.toMutableList().also { it[index] = theme }
        } else {
            saved + theme
        }
    }

    fun without(saved: List<NotesTheme>, name: String): List<NotesTheme> =
        saved.filterNot { it.name.equals(name, ignoreCase = true) }

    fun renamed(saved: List<NotesTheme>, name: String, newName: String): List<NotesTheme> {
        val clean = newName.trim()
        if (clean.isEmpty()) return saved
        val index = saved.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (index < 0) return saved
        val others = saved.filterIndexed { i, _ -> i != index }
        val next = saved.toMutableList()
        next[index] = saved[index].copy(name = freeName(clean, others))
        return next
    }

    fun duplicated(saved: List<NotesTheme>, name: String): List<NotesTheme> {
        val theme = saved.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: return saved
        return saved + theme.copy(name = freeName(theme.name, saved))
    }

    // ---------- the file ----------

    private fun themeObj(theme: NotesTheme): JsonValue = MiniJson.obj(
        "name" to MiniJson.str(theme.name),
        "paper" to MiniJson.str(theme.look.paper),
        "background" to MiniJson.str(theme.look.background),
        "ink" to MiniJson.str(theme.look.ink),
        "fontSp" to MiniJson.num(theme.look.fontSp),
        "font" to MiniJson.str(theme.look.font),
        "marginColor" to MiniJson.str(theme.look.marginColor),
        "backgroundImage" to MiniJson.str(theme.look.backgroundImage),
        "alignment" to MiniJson.str(theme.look.alignment),
        "externalColor" to MiniJson.str(theme.externalColor),
        "topToolbarColor" to MiniJson.str(theme.topToolbarColor),
        "toolbarColor" to MiniJson.str(theme.toolbarColor),
        "lineSpacing" to MiniJson.num(theme.lineSpacing)
    )

    /** One theme as a portable file; the section is named in it, always. */
    fun encode(theme: NotesTheme): String = MiniJson.write(
        MiniJson.obj(
            "kind" to MiniJson.str("blife.notesTheme"),
            "version" to MiniJson.num(1),
            "section" to MiniJson.str(SECTION),
            "theme" to themeObj(theme)
        )
    )

    fun encodeSaved(saved: List<NotesTheme>): String = MiniJson.write(
        MiniJson.obj(
            "kind" to MiniJson.str("blife.notesThemes"),
            "version" to MiniJson.num(1),
            "section" to MiniJson.str(SECTION),
            "themes" to MiniJson.arr(saved.map { themeObj(it) })
        )
    )

    /** True when the text is one of our Notes-theme files (single or saved list). */
    fun isThemeFile(text: String): Boolean {
        val root = runCatching { MiniJson.parse(text) }.getOrNull() as? JsonValue.Obj
            ?: return false
        val kind = (root.values["kind"] as? JsonValue.Str)?.value
        return kind == "blife.notesTheme" || kind == "blife.notesThemes"
    }

    /**
     * Themes read from a file: a single-theme file gives one, a saved-list
     * file gives all of them. Anything unreadable gives an empty list, so an
     * import can say "that is not a theme" instead of applying a default.
     * Colours are re-validated; a background image path is kept only when it
     * is an app-relative image copy (it may not exist on this phone — the
     * page then falls back to its solid colour, never a crash).
     */
    fun decodeFile(text: String?): List<NotesTheme> {
        if (text.isNullOrBlank()) return emptyList()
        val root = runCatching { MiniJson.parse(text) }.getOrNull() as? JsonValue.Obj
            ?: return emptyList()
        return when ((root.values["kind"] as? JsonValue.Str)?.value) {
            "blife.notesTheme" ->
                listOfNotNull((root.values["theme"] as? JsonValue.Obj)?.let { read(it) })
            "blife.notesThemes" ->
                ((root.values["themes"] as? JsonValue.Arr)?.values.orEmpty())
                    .mapNotNull { (it as? JsonValue.Obj)?.let { obj -> read(obj) } }
            else -> emptyList()
        }
    }

    fun decodeSaved(stored: String?): List<NotesTheme> = decodeFile(stored)

    private fun read(value: JsonValue.Obj): NotesTheme? {
        fun str(key: String): String? = (value.values[key] as? JsonValue.Str)?.value
        fun num(key: String): Double? =
            (value.values[key] as? JsonValue.Num)?.value?.takeIf { it.isFinite() }
        val name = str("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val image = str("backgroundImage")?.takeIf {
            it.startsWith("images/") && ".." !in it
        }
        return NotesTheme(
            name = name,
            look = PageLook(
                paper = PaperStyle.fromKey(str("paper").orEmpty()).key,
                background = BlifeColor.normalize(str("background")),
                ink = BlifeColor.normalize(str("ink"))
                    ?: str("ink")?.takeIf { it == "auto" || TextInk.entries.any { e -> e.key == it } }
                    ?: "auto",
                fontSp = (num("fontSp") ?: 16.0).toFloat().takeIf { it > 0f } ?: 16f,
                font = str("font")?.takeIf { it in listOf("sans", "serif", "mono") } ?: "sans",
                marginColor = BlifeColor.normalize(str("marginColor")),
                backgroundImage = image,
                alignment = str("alignment")
                    ?.takeIf { a -> BlockAlign.entries.any { it.name == a } }
                    ?: BlockAlign.START.name
            ),
            externalColor = BlifeColor.normalize(str("externalColor")),
            topToolbarColor = BlifeColor.normalize(str("topToolbarColor")),
            toolbarColor = BlifeColor.normalize(str("toolbarColor")),
            lineSpacing = NotesSettings.clampLineSpacing(
                (num("lineSpacing") ?: NotesSettings.DEFAULT_LINE_SPACING.toDouble()).toFloat()
            )
        )
    }
}
