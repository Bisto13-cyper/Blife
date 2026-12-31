package com.blife_os.bisto.core

/**
 * One thing the strip under the page can do. The glyph is what the button shows, so the same list
 * can be drawn in the editor and listed in the settings that let him choose what appears there.
 */
enum class EditorAction(val key: String, val glyph: String) {
    COLOUR("colour", "Aa"),
    HEADING("heading", "H"),
    BULLET("bullet", "\u2022"),
    NUMBER("number", "1."),
    CHECK("check", "\u2610"),
    QUOTE("quote", "\u201C"),
    ALIGN("align", "\u2261"),
    HIGHLIGHT("highlight", "\u25A8"),
    BOLD("bold", "B"),
    ITALIC("italic", "I"),
    UNDERLINE("underline", "U"),
    STRIKE("strike", "S"),
    LINK("link", "\u21B5\u2197"),
    DIVIDER("divider", "\u2014"),
    TABLE("table", "\u25A6"),
    TOGGLE("toggle", "\u25B8"),
    INDENT("indent", "\u21E5"),
    OUTDENT("outdent", "\u21E4"),
    BLOCK("block", "\u2295"),
    IMAGE("image", "\u25A3"),
    PREV("prev", "\u2039"),
    NEXT("next", "\u203A"),
    ADD("add", "+\u25AD"),
    UNDO("undo", "\u21B6"),
    REDO("redo", "\u21B7"),
    STYLE("style", "\u2699")
}

/**
 * Which buttons the strip shows, per tab, kept as an ordered list he chooses himself.
 * The order is his too (settings spec §2.4A reorderable list): a stored selection
 * draws in the order it was saved in, and reordering in settings rewrites that order.
 *
 * Reading never throws and never returns an empty strip: an unknown or missing selection falls
 * back to the full set, and taking the last button away is refused, because a strip with nothing
 * in it would leave the page with no tools at all.
 */
object EditorToolbarModel {

    val notesDefault: List<EditorAction> = listOf(
        EditorAction.COLOUR, EditorAction.HEADING, EditorAction.BULLET, EditorAction.NUMBER,
        EditorAction.CHECK, EditorAction.QUOTE, EditorAction.ALIGN, EditorAction.HIGHLIGHT,
        EditorAction.BOLD, EditorAction.ITALIC, EditorAction.UNDERLINE, EditorAction.STRIKE, EditorAction.DIVIDER,
        EditorAction.TABLE, EditorAction.TOGGLE, EditorAction.INDENT, EditorAction.OUTDENT,
        EditorAction.BLOCK, EditorAction.IMAGE,
        EditorAction.UNDO, EditorAction.REDO
    )

    val ideasDefault: List<EditorAction> = notesDefault

    /**
     * Page navigation and the settings gear are top-bar controls now, never bottom-toolbar
     * buttons. There is no code formatting at all (owner decision 2026-12-31): the
     * </> tool, inline-code styling and fenced blocks were removed entirely; backticks
     * already in a note are ordinary literal characters, preserved as typed. The
     * manual link tool is gone the same way (Advanced
     * Editor Upgrade): bare URLs, emails and phone numbers are recognised as they are
     * typed and stay tappable, and existing markdown links still render, open and edit —
     * only the button that inserted `[](https://)` furniture was removed. LINK's key
     * stays in the enum so old stored selections still decode; CODE's key is gone and
     * [decode] simply drops it from any stored selection/backup. [editingOnly] is
     * what the bottom strip draws.
     */
    val notInBottomToolbar: List<EditorAction> = listOf(
        EditorAction.PREV, EditorAction.NEXT, EditorAction.ADD, EditorAction.STYLE,
        EditorAction.LINK
    )

    /**
     * Alignment and the toggle indent/outdent pair arrived after stored toolbar
     * selections already existed, so they are locked into the strip: a selection
     * saved before they existed must not leave them unreachable.
     */
    val alwaysOn: List<EditorAction> = listOf(
        EditorAction.ALIGN, EditorAction.INDENT, EditorAction.OUTDENT
    )

    /**
     * The editing actions of a stored selection, in the order he arranged
     * them. Alignment is always drawn: a selection saved before it existed
     * gains it at its default-strip place, never at a random end.
     */
    fun editingOnly(actions: Collection<EditorAction>): List<EditorAction> {
        val chosen = ordered(actions).filter { it !in notInBottomToolbar }
        val missing = alwaysOn.filter { it !in chosen }
        if (missing.isEmpty()) return chosen
        val result = chosen.toMutableList()
        missing.forEach { action ->
            val defaultIndex = notesDefault.indexOf(action)
            val at = result.indexOfFirst { notesDefault.indexOf(it) > defaultIndex }
            result.add(if (at < 0) result.size else at, action)
        }
        return result
    }

    fun byKey(key: String): EditorAction? = EditorAction.values().firstOrNull { it.key == key }

    /** The selection as arranged: duplicates collapse, order is kept. */
    fun ordered(actions: Collection<EditorAction>): List<EditorAction> = actions.distinct()

    fun encode(actions: Collection<EditorAction>): String =
        ordered(actions).joinToString(",") { it.key }

    fun decode(stored: String?, fallback: List<EditorAction>): List<EditorAction> {
        if (stored.isNullOrBlank()) return ordered(fallback)
        val parsed = stored.split(",").mapNotNull { byKey(it.trim()) }
        return if (parsed.isEmpty()) ordered(fallback) else ordered(parsed)
    }

    /** [actions] with the tool at [from] moved to [to]; out-of-range moves change nothing. */
    fun move(actions: List<EditorAction>, from: Int, to: Int): List<EditorAction> {
        if (from !in actions.indices || to !in actions.indices || from == to) return actions
        val next = actions.toMutableList()
        next.add(to, next.removeAt(from))
        return next
    }

    /**
     * Adds or removes one button. The last remaining button stays, so the strip can never end
     * up with no tools at all. Page movement no longer depends on this strip.
     */
    fun toggle(selected: List<EditorAction>, action: EditorAction): List<EditorAction> {
        val current = ordered(selected)
        return when {
            action in current -> {
                if (action in alwaysOn || current.size <= 1) current
                else current - action
            }
            // A tool switched back on joins the end, where he can drag it
            // wherever it belongs; his existing order is never reshuffled.
            else -> current + action
        }
    }

    /** What the settings list shows next to each action: the button itself, or what it types. */
    fun shortcutText(action: EditorAction): String = when (action) {
        EditorAction.BOLD -> "B"
        EditorAction.ITALIC -> "I"
        else -> action.glyph
    }
}
