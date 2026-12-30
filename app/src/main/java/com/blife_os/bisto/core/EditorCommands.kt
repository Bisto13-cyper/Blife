package com.blife_os.bisto.core

/**
 * Slash commands and @-mentions for the document editor (Advanced Editor
 * Upgrade, Phase 2): the pure decisions behind the menus.
 *
 * A command is only a definition here — id, names, aliases, category, icon
 * key, help-doc id and when it may run. Executing one is the editor's job,
 * and every definition below maps to an action the editor already had
 * (toolbar formatting, panels, table sheet, image picker, undo/redo);
 * nothing in the registry is a placeholder for a feature that does not
 * exist yet. Search is a linear scan over ~two dozen definitions, which is
 * why this stays plain Kotlin: no native code, no index, no measurable
 * cost at typing speed.
 */

enum class EditorCommandCategory { FORMAT, BLOCK, INSERT, EDIT, HELP }

/** When a command may run, judged against the editor's current state. */
enum class EditorCommandAvailability {
    /** Any caret in a text block. */
    ALWAYS,

    /** Needs a text caret (not a table/image block). */
    TEXT_CARET,

    /** Needs undo history. */
    CAN_UNDO,

    /** Needs redo history. */
    CAN_REDO
}

data class EditorCommandDef(
    /** Stable id; also the canonical slash name (`/bold`). */
    val id: String,
    /** English display name; the UI localises through strings by id. */
    val name: String,
    /** Extra search names, English and Arabic where a natural word exists. */
    val aliases: List<String> = emptyList(),
    /** English description for the /help doc; UI localises by id. */
    val description: String,
    val category: EditorCommandCategory,
    /** Glyph key the UI draws (text glyphs only, like the toolbar). */
    val iconKey: String,
    /** Help-document id (`/help` lists one entry per command). */
    val docId: String = "cmd-$id",
    val availability: EditorCommandAvailability = EditorCommandAvailability.TEXT_CARET,
    /** Keyboard shortcut that also runs it, when one is assigned. */
    val shortcut: String? = null
)

/** What the editor knows when it asks which commands may run. */
data class EditorCommandContext(
    /** BlockSplit.Kind name of the focused block, or null when unknown. */
    val blockKind: String? = null,
    val hasSelection: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)

object EditorCommands {

    val all: List<EditorCommandDef> = listOf(
        EditorCommandDef(
            "bold", "Bold", listOf("b", "strong", "عريض", "غامق"),
            "Make the selected words bold, or start bold text.",
            EditorCommandCategory.FORMAT, "B", shortcut = "Ctrl+B"
        ),
        EditorCommandDef(
            "italic", "Italic", listOf("i", "emphasis", "مائل"),
            "Make the selected words italic, or start italic text.",
            EditorCommandCategory.FORMAT, "I", shortcut = "Ctrl+I"
        ),
        EditorCommandDef(
            "underline", "Underline", listOf("u", "تحته خط", "تسطير"),
            "Underline the selected words, or start underlined text.",
            EditorCommandCategory.FORMAT, "U", shortcut = "Ctrl+U"
        ),
        EditorCommandDef(
            "strike", "Strikethrough", listOf("strikethrough", "s", "يتوسطه خط", "شطب"),
            "Strike through the selected words.",
            EditorCommandCategory.FORMAT, "S"
        ),
        EditorCommandDef(
            "highlight", "Highlight", listOf("mark", "marker", "تمييز", "تظليل"),
            "Highlight the selected words.",
            EditorCommandCategory.FORMAT, "▨"
        ),
        EditorCommandDef(
            "color", "Text colour", listOf("colour", "ink", "لون", "لون النص"),
            "Open the text colour panel.",
            EditorCommandCategory.FORMAT, "Aa"
        ),
        EditorCommandDef(
            "heading1", "Heading 1", listOf("h1", "title", "عنوان", "عنوان رئيسي"),
            "Make this line a large heading.",
            EditorCommandCategory.BLOCK, "H1"
        ),
        EditorCommandDef(
            "heading2", "Heading 2", listOf("h2", "عنوان فرعي"),
            "Make this line a medium heading.",
            EditorCommandCategory.BLOCK, "H2"
        ),
        EditorCommandDef(
            "heading3", "Heading 3", listOf("h3"),
            "Make this line a small heading.",
            EditorCommandCategory.BLOCK, "H3"
        ),
        EditorCommandDef(
            "text", "Normal text", listOf("paragraph", "body", "نص", "فقرة"),
            "Turn this line back into normal text.",
            EditorCommandCategory.BLOCK, "¶"
        ),
        EditorCommandDef(
            "bullet", "Bullet list", listOf("list", "ul", "dots", "قائمة", "نقاط"),
            "Start a bullet list on this line.",
            EditorCommandCategory.BLOCK, "•"
        ),
        EditorCommandDef(
            "number", "Numbered list", listOf("ordered", "ol", "numbers", "ترقيم", "قائمة مرقمة"),
            "Open the numbered-list styles.",
            EditorCommandCategory.BLOCK, "1."
        ),
        EditorCommandDef(
            "todo", "Checklist", listOf("check", "task", "checkbox", "مهام", "قائمة مهام"),
            "Turn this line into a checklist item.",
            EditorCommandCategory.BLOCK, "☐"
        ),
        EditorCommandDef(
            "quote", "Quote", listOf("blockquote", "اقتباس"),
            "Quote this line.",
            EditorCommandCategory.BLOCK, "“"
        ),
        EditorCommandDef(
            "align", "Alignment", listOf("alignment", "center", "محاذاة", "توسيط"),
            "Open the alignment panel for this block.",
            EditorCommandCategory.BLOCK, "≡"
        ),
        EditorCommandDef(
            "toggle", "Toggle", listOf("collapse", "fold", "طي", "قابل للطي"),
            "Insert a collapsible toggle (nested, inside a toggle body), " +
                "or fold/unfold the one whose header is here.",
            EditorCommandCategory.BLOCK, "▸"
        ),
        EditorCommandDef(
            "indent", "Indent toggle", listOf("nest", "deeper", "إزاحة للداخل", "تعشيش"),
            "Move the toggle here one level deeper, with everything inside it.",
            EditorCommandCategory.BLOCK, "⇥"
        ),
        EditorCommandDef(
            "outdent", "Outdent toggle", listOf("unnest", "shallower", "إزاحة للخارج"),
            "Move the toggle here one level shallower, with everything inside it.",
            EditorCommandCategory.BLOCK, "⇤"
        ),
        EditorCommandDef(
            "divider", "Divider", listOf("line", "rule", "separator", "فاصل", "خط"),
            "Insert a divider line.",
            EditorCommandCategory.INSERT, "—"
        ),
        EditorCommandDef(
            "table", "Table", listOf("grid", "جدول"),
            "Insert or edit a table.",
            EditorCommandCategory.INSERT, "▦"
        ),
        EditorCommandDef(
            "image", "Image", listOf("picture", "photo", "صورة"),
            "Insert a picture from the device.",
            EditorCommandCategory.INSERT, "▣"
        ),
        EditorCommandDef(
            "block", "New block", listOf("paragraph block", "كتلة", "كتلة جديدة"),
            "Insert a new empty block here.",
            EditorCommandCategory.INSERT, "⊕"
        ),
        EditorCommandDef(
            "mention", "Mention", listOf("reference", "ref", "link item", "إشارة", "مرجع"),
            "Reference a person, note, idea, sheet or project.",
            EditorCommandCategory.INSERT, "@"
        ),
        EditorCommandDef(
            "undo", "Undo", listOf("تراجع"),
            "Undo the last edit.",
            EditorCommandCategory.EDIT, "↶",
            availability = EditorCommandAvailability.CAN_UNDO,
            shortcut = "Ctrl+Z"
        ),
        EditorCommandDef(
            "redo", "Redo", listOf("إعادة"),
            "Redo the edit that was undone.",
            EditorCommandCategory.EDIT, "↷",
            availability = EditorCommandAvailability.CAN_REDO,
            shortcut = "Ctrl+Y"
        ),
        EditorCommandDef(
            "help", "Help", listOf("commands", "docs", "مساعدة", "الأوامر"),
            "List every slash command and what it does.",
            EditorCommandCategory.HELP, "?",
            availability = EditorCommandAvailability.ALWAYS
        )
    )

    fun byId(id: String): EditorCommandDef? = all.firstOrNull { it.id == id }

    fun isAvailable(def: EditorCommandDef, context: EditorCommandContext): Boolean =
        when (def.availability) {
            EditorCommandAvailability.ALWAYS -> true
            EditorCommandAvailability.TEXT_CARET ->
                context.blockKind != BlockSplit.Kind.TABLE.name &&
                    context.blockKind != BlockSplit.Kind.IMAGE.name
            EditorCommandAvailability.CAN_UNDO -> context.canUndo
            EditorCommandAvailability.CAN_REDO -> context.canRedo
        }

    /**
     * Ranked search over [candidates]: exact id/alias first, then id/name/
     * alias prefix, then keyword (word-start) matches in name, aliases and
     * description, then plain substring. Ties keep registry order, so the
     * menu never reshuffles under the writer's finger between keystrokes
     * that do not change the ranking. A blank query lists everything.
     */
    fun search(
        query: String,
        candidates: List<EditorCommandDef> = all
    ): List<EditorCommandDef> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return candidates
        fun score(def: EditorCommandDef): Int? {
            val id = def.id.lowercase()
            val name = def.name.lowercase()
            val aliases = def.aliases.map { it.lowercase() }
            return when {
                id == needle || needle in aliases -> 0
                id.startsWith(needle) || name.startsWith(needle) ||
                    aliases.any { it.startsWith(needle) } -> 1
                name.split(' ').any { it.startsWith(needle) } ||
                    aliases.any { alias -> alias.split(' ').any { it.startsWith(needle) } } -> 2
                needle in id || needle in name || aliases.any { needle in it } ||
                    needle in def.description.lowercase() -> 3
                else -> null
            }
        }
        return candidates
            .mapNotNull { def -> score(def)?.let { def to it } }
            .sortedBy { it.second }
            .map { it.first }
    }

    /** One /help entry: derived from the registry, never hand-maintained. */
    data class HelpEntry(
        val docId: String,
        val commandId: String,
        val usage: String,
        val name: String,
        val aliases: List<String>,
        val description: String,
        val category: EditorCommandCategory
    )

    fun helpEntries(candidates: List<EditorCommandDef> = all): List<HelpEntry> =
        candidates.map { def ->
            HelpEntry(
                docId = def.docId,
                commandId = def.id,
                usage = "/" + def.id,
                name = def.name,
                aliases = def.aliases,
                description = def.description,
                category = def.category
            )
        }

    // ---- shortcut conflicts ----

    /** Canonical shortcut spelling: `ctrl + b`, `Ctrl+B` and `CTRL+B` agree. */
    fun normalizeShortcut(shortcut: String): String =
        shortcut.split('+').map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .joinToString("+")

    /**
     * Shortcuts claimed by more than one command, after applying per-command
     * [overrides] (command id to shortcut; a blank override unassigns).
     * Returns normalized shortcut to the command ids fighting over it.
     */
    fun shortcutConflicts(
        candidates: List<EditorCommandDef> = all,
        overrides: Map<String, String> = emptyMap()
    ): Map<String, List<String>> {
        val byShortcut = mutableMapOf<String, MutableList<String>>()
        for (def in candidates) {
            val raw = if (def.id in overrides) overrides[def.id] else def.shortcut
            val normalized = raw?.let { normalizeShortcut(it) }.orEmpty()
            if (normalized.isNotEmpty()) {
                byShortcut.getOrPut(normalized) { mutableListOf() } += def.id
            }
        }
        return byShortcut.filterValues { it.size > 1 }
    }
}

/** Which commands the slash menu shows (settings: Commands group). */
enum class CommandVisibility { ALL, SELECTED, HIDDEN }

/**
 * Slash/mention settings for one section (Notes or Ideas), stored as one
 * encoded preference per section so backup, settings-backup, reset and
 * refresh all carry it as a single key. Decoding never throws: an unknown
 * or damaged value reads as the defaults, exactly like the toolbar model.
 */
data class EditorAssistSettings(
    val slashEnabled: Boolean = true,
    val visibility: CommandVisibility = CommandVisibility.ALL,
    /** Commands shown when [visibility] is SELECTED. */
    val selectedIds: Set<String> = emptySet(),
    /** Commands hidden when [visibility] is HIDDEN. */
    val hiddenIds: Set<String> = emptySet(),
    val mentionsEnabled: Boolean = true,
    /** Tap a mention card to preview it; off opens the original directly. */
    val mentionPreview: Boolean = true,
    /** Preview sheet height as a fraction of the screen (0.35..0.8). */
    val mentionPreviewFraction: Float = 0.5f
) {
    /** The commands the menu may show under the current visibility mode. */
    fun visibleCommands(
        candidates: List<EditorCommandDef> = EditorCommands.all
    ): List<EditorCommandDef> = when (visibility) {
        CommandVisibility.ALL -> candidates
        // An empty selection would leave a dead menu; it reads as "all"
        // until the writer actually picks something.
        CommandVisibility.SELECTED ->
            if (selectedIds.isEmpty()) candidates
            else candidates.filter { it.id in selectedIds }
        CommandVisibility.HIDDEN -> candidates.filter { it.id !in hiddenIds }
    }

    fun isCommandShown(id: String): Boolean = when (visibility) {
        CommandVisibility.ALL -> true
        CommandVisibility.SELECTED -> selectedIds.isEmpty() || id in selectedIds
        CommandVisibility.HIDDEN -> id !in hiddenIds
    }

    /**
     * Toggles one command in the list the current mode edits. In ALL mode
     * there is nothing to toggle, so the settings stay untouched.
     */
    fun toggleCommand(id: String): EditorAssistSettings = when (visibility) {
        CommandVisibility.ALL -> this
        CommandVisibility.SELECTED -> copy(
            selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        )
        CommandVisibility.HIDDEN -> copy(
            hiddenIds = if (id in hiddenIds) hiddenIds - id else hiddenIds + id
        )
    }

    /** Back to defaults, keeping nothing: the settings "Restore" action. */
    fun restored(): EditorAssistSettings = EditorAssistSettings()

    fun encode(): String = listOf(
        if (slashEnabled) "1" else "0",
        visibility.name,
        selectedIds.sorted().joinToString(","),
        hiddenIds.sorted().joinToString(","),
        if (mentionsEnabled) "1" else "0",
        if (mentionPreview) "1" else "0",
        mentionPreviewFraction.toString()
    ).joinToString("|")

    companion object {
        val previewFractionChoices: List<Float> = listOf(0.4f, 0.5f, 0.65f)

        fun clampPreviewFraction(value: Float): Float =
            if (!value.isFinite()) 0.5f else value.coerceIn(0.35f, 0.8f)

        fun decode(stored: String?): EditorAssistSettings {
            if (stored.isNullOrBlank()) return EditorAssistSettings()
            val parts = stored.split("|")
            fun boolAt(index: Int, fallback: Boolean): Boolean =
                when (parts.getOrNull(index)) {
                    "1" -> true
                    "0" -> false
                    else -> fallback
                }
            fun idsAt(index: Int): Set<String> =
                parts.getOrNull(index).orEmpty()
                    .split(",").map { it.trim() }
                    .filter { EditorCommands.byId(it) != null }
                    .toSet()
            return EditorAssistSettings(
                slashEnabled = boolAt(0, true),
                visibility = CommandVisibility.entries
                    .firstOrNull { it.name == parts.getOrNull(1) }
                    ?: CommandVisibility.ALL,
                selectedIds = idsAt(2),
                hiddenIds = idsAt(3),
                mentionsEnabled = boolAt(4, true),
                mentionPreview = boolAt(5, true),
                mentionPreviewFraction = clampPreviewFraction(
                    parts.getOrNull(6)?.toFloatOrNull() ?: 0.5f
                )
            )
        }
    }
}

enum class EditorTriggerKind { SLASH, MENTION }

/**
 * A live `/query` or `@query` the caret is sitting in: [start] is the
 * trigger character, [end] is the caret, [query] is what was typed after
 * the trigger. Removing [start]..[end] is exactly removing the query.
 */
data class EditorTrigger(
    val kind: EditorTriggerKind,
    val start: Int,
    val end: Int,
    val query: String
) {
    val length: Int get() = end - start
}

object EditorTriggers {

    /**
     * The trigger at [caret] in [text], or null. The trigger character must
     * stand at the start of the text or right after whitespace, and the
     * query is letters/digits/`-`/`_` up to the caret — so `a/b`, an email
     * `a@b`, a URL path and a date never open a menu, and a space or
     * newline ends the query. Table rows and inline code are left alone:
     * [blockKind] covers whole table/image blocks, and an odd number of
     * backticks before the trigger on its line means code.
     */
    fun detect(
        text: String,
        caret: Int,
        blockKind: String? = null,
        slashEnabled: Boolean = true,
        mentionsEnabled: Boolean = true
    ): EditorTrigger? {
        if (blockKind == BlockSplit.Kind.TABLE.name ||
            blockKind == BlockSplit.Kind.IMAGE.name ||
            blockKind == BlockSplit.Kind.CODE.name
        ) {
            return null
        }
        val at = caret.coerceIn(0, text.length)
        var index = at
        while (index > 0 && isQueryChar(text[index - 1])) index--
        if (index == 0) return null
        val triggerChar = text[index - 1]
        val kind = when (triggerChar) {
            '/' -> if (slashEnabled) EditorTriggerKind.SLASH else return null
            '@' -> if (mentionsEnabled) EditorTriggerKind.MENTION else return null
            else -> return null
        }
        val start = index - 1
        if (start > 0 && !text[start - 1].isWhitespace()) return null
        // Inside a table row or inline code on this line: not a command.
        val lineStart = text.lastIndexOf('\n', (start - 1).coerceAtLeast(0))
            .let { if (it < 0 || start == 0) 0 else it + 1 }
        val beforeOnLine = text.substring(lineStart, start)
        if (beforeOnLine.trimStart().startsWith("|")) return null
        if (beforeOnLine.count { it == '`' } % 2 == 1) return null
        return EditorTrigger(kind, start, at, text.substring(index, at))
    }

    /** Query characters: letters (Arabic included), digits, `-`, `_`. */
    fun isQueryChar(ch: Char): Boolean =
        ch.isLetterOrDigit() || ch == '-' || ch == '_'

    /** [text] with the trigger and its query removed; caret where it stood. */
    fun remove(text: String, trigger: EditorTrigger): TextEdit {
        val start = trigger.start.coerceIn(0, text.length)
        val end = trigger.end.coerceIn(start, text.length)
        return TextEdit(text.removeRange(start, end), start, start)
    }

    /** [text] with the trigger replaced by [replacement]; caret after it. */
    fun replace(text: String, trigger: EditorTrigger, replacement: String): TextEdit {
        val start = trigger.start.coerceIn(0, text.length)
        val end = trigger.end.coerceIn(start, text.length)
        val next = text.substring(0, start) + replacement + text.substring(end)
        val caret = start + replacement.length
        return TextEdit(next, caret, caret)
    }
}
