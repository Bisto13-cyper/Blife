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
    /**
     * Stable identity for @-mentions, stored with the theme in
     * preferences (themes have no table). Blank on a theme that has not
     * been saved yet or came from an old file; [NotesThemes.ensureIds]
     * mints one when the saved list is written, and renaming a theme
     * never changes it, so a mention survives the rename.
     */
    val stableId: String = "",
    /** User category organising the global saved themes; organisational only. */
    val category: String = NotesThemes.UNCATEGORIZED,
    val look: PageLook = PageLook(),
    val externalColor: String? = null,
    val topToolbarColor: String? = null,
    val toolbarColor: String? = null,
    val lineSpacing: Float = NotesSettings.DEFAULT_LINE_SPACING
)

object NotesThemes {

    const val SECTION = "notes"

    /** The default category every theme starts in, and old files decode to. */
    const val UNCATEGORIZED = "Uncategorized"

    fun cleanCategory(category: String?): String =
        category?.trim()?.takeIf { it.isNotEmpty() } ?: UNCATEGORIZED

    /** Every category in use or created, Uncategorized first, then A–Z. */
    fun categories(saved: List<NotesTheme>, created: List<String>): List<String> {
        val all = (created + saved.map { cleanCategory(it.category) })
            .map { cleanCategory(it) }
            .distinctBy { it.lowercase() }
        return listOf(UNCATEGORIZED) +
            all.filterNot { it.equals(UNCATEGORIZED, ignoreCase = true) }
                .sortedBy { it.lowercase() }
    }

    /** Creates a category (no-op for blank/duplicate/Uncategorized). */
    fun withCategory(created: List<String>, name: String): List<String> {
        val clean = name.trim()
        if (clean.isEmpty() || clean.equals(UNCATEGORIZED, ignoreCase = true)) {
            return created
        }
        if (created.any { it.equals(clean, ignoreCase = true) }) return created
        return created + clean
    }

    /**
     * Deletes a category: its themes move to Uncategorized, never deleted.
     * Returns the created list and the themes, both updated.
     */
    fun withoutCategory(
        saved: List<NotesTheme>,
        created: List<String>,
        name: String
    ): Pair<List<NotesTheme>, List<String>> {
        if (name.equals(UNCATEGORIZED, ignoreCase = true)) return saved to created
        val themes = saved.map {
            if (cleanCategory(it.category).equals(name, ignoreCase = true)) {
                it.copy(category = UNCATEGORIZED)
            } else {
                it
            }
        }
        return themes to created.filterNot { it.equals(name, ignoreCase = true) }
    }

    /** Renames a category everywhere it is used; Uncategorized is fixed. */
    fun renamedCategory(
        saved: List<NotesTheme>,
        created: List<String>,
        name: String,
        newName: String
    ): Pair<List<NotesTheme>, List<String>> {
        val clean = newName.trim()
        if (clean.isEmpty() || name.equals(UNCATEGORIZED, ignoreCase = true)) {
            return saved to created
        }
        val themes = saved.map {
            if (cleanCategory(it.category).equals(name, ignoreCase = true)) {
                it.copy(category = clean)
            } else {
                it
            }
        }
        val nextCreated = withCategory(
            created.filterNot { it.equals(name, ignoreCase = true) }, clean
        )
        return themes to nextCreated
    }

    /** Moves one theme to a category (created on the way if new). */
    fun moved(
        saved: List<NotesTheme>,
        name: String,
        category: String
    ): List<NotesTheme> = saved.map {
        if (it.name.equals(name, ignoreCase = true)) {
            it.copy(category = cleanCategory(category))
        } else {
            it
        }
    }

    /** Themes in one category; null category means all of them. */
    fun inCategory(saved: List<NotesTheme>, category: String?): List<NotesTheme> =
        if (category == null) {
            saved
        } else {
            saved.filter {
                cleanCategory(it.category).equals(category, ignoreCase = true)
            }
        }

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

    /**
     * Every theme carrying a distinct, well-formed [NotesTheme.stableId]:
     * blank, malformed or duplicated ids are minted fresh (the first
     * holder of a valid id keeps it, so existing mentions keep pointing
     * at the theme they meant). Applied whenever the saved list is read
     * or written, which is also the migration for pre-identity themes.
     */
    fun ensureIds(
        saved: List<NotesTheme>,
        mint: () -> String = { StableIds.newId() }
    ): List<NotesTheme> {
        val kept = mutableSetOf<String>()
        return saved.map { theme ->
            val id = theme.stableId.trim()
            if (StableIds.isValid(id) && kept.add(id)) {
                if (id == theme.stableId) theme else theme.copy(stableId = id)
            } else {
                var fresh = mint()
                while (!kept.add(fresh)) fresh = mint()
                theme.copy(stableId = fresh)
            }
        }
    }

    /**
     * Replaces a theme with the same name, or adds it at the end.
     * Replacing keeps the replaced theme's identity when the incoming
     * one has none (save-current over an existing name), so mentions of
     * that theme keep resolving; an incoming id held by a *different*
     * theme is minted fresh by [ensureIds] at write time.
     */
    fun withSaved(saved: List<NotesTheme>, theme: NotesTheme): List<NotesTheme> {
        val index = saved.indexOfFirst { it.name.equals(theme.name, ignoreCase = true) }
        return if (index >= 0) {
            val landed = if (theme.stableId.isBlank()) {
                theme.copy(stableId = saved[index].stableId)
            } else {
                theme
            }
            saved.toMutableList().also { it[index] = landed }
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
        // A duplicate is a new theme: fresh identity, never the original's.
        return saved + theme.copy(
            name = freeName(theme.name, saved),
            stableId = StableIds.newId()
        )
    }

    // ---------- the file ----------

    private fun themeObj(theme: NotesTheme): JsonValue = MiniJson.obj(
        "name" to MiniJson.str(theme.name),
        "stableId" to MiniJson.str(theme.stableId),
        "category" to MiniJson.str(cleanCategory(theme.category)),
        "paper" to MiniJson.str(theme.look.paper),
        "background" to MiniJson.str(theme.look.background),
        "ink" to MiniJson.str(theme.look.ink),
        "fontSp" to MiniJson.num(theme.look.fontSp),
        "font" to MiniJson.str(theme.look.font),
        "marginColor" to MiniJson.str(theme.look.marginColor),
        "backgroundImage" to MiniJson.str(theme.look.backgroundImage),
        "alignment" to MiniJson.str(theme.look.alignment),
        "headingScale" to MiniJson.num(theme.look.headingScale),
        "accentColor" to MiniJson.str(theme.look.accentColor),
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

    fun encodeSaved(
        saved: List<NotesTheme>,
        createdCategories: List<String> = emptyList()
    ): String = MiniJson.write(
        MiniJson.obj(
            "kind" to MiniJson.str("blife.notesThemes"),
            "version" to MiniJson.num(2),
            "section" to MiniJson.str(SECTION),
            "categories" to MiniJson.arr(
                categories(saved, createdCategories)
                    .filterNot { it.equals(UNCATEGORIZED, ignoreCase = true) }
                    .map { MiniJson.str(it) }
            ),
            "themes" to MiniJson.arr(saved.map { themeObj(it) })
        )
    )

    /** Categories named by a saved-list file; old (v1) files give none. */
    fun decodeCategories(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        val root = runCatching { MiniJson.parse(text) }.getOrNull() as? JsonValue.Obj
            ?: return emptyList()
        if ((root.values["kind"] as? JsonValue.Str)?.value != "blife.notesThemes") {
            return emptyList()
        }
        return ((root.values["categories"] as? JsonValue.Arr)?.values.orEmpty())
            .mapNotNull { (it as? JsonValue.Str)?.value }
            .fold(emptyList()) { acc, name -> withCategory(acc, name) }
    }

    /** The created-category list as stored in preferences (JSON array). */
    fun encodeCategories(created: List<String>): String = MiniJson.write(
        MiniJson.arr(
            created.map { cleanCategory(it) }
                .filterNot { it.equals(UNCATEGORIZED, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .map { MiniJson.str(it) }
        )
    )

    fun decodeStoredCategories(stored: String?): List<String> {
        if (stored.isNullOrBlank()) return emptyList()
        val root = runCatching { MiniJson.parse(stored) }.getOrNull()
            as? JsonValue.Arr ?: return emptyList()
        return root.values
            .mapNotNull { (it as? JsonValue.Str)?.value }
            .fold(emptyList()) { acc, name -> withCategory(acc, name) }
    }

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
            // Old files carry no identity; ensureIds mints one on save.
            stableId = str("stableId")?.trim()
                ?.takeIf { StableIds.isValid(it) }.orEmpty(),
            category = cleanCategory(str("category")),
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
                    ?: BlockAlign.START.name,
                // Absent in themes written before heading/accent settings.
                headingScale = NotesSettings.clampHeadingScale(
                    (num("headingScale")
                        ?: NotesSettings.DEFAULT_HEADING_SCALE.toDouble())
                        .toFloat()
                ),
                accentColor = BlifeColor.normalize(str("accentColor"))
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
