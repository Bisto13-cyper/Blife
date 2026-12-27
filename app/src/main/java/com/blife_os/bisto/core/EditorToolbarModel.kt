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
    CODE("code", "</>"),
    HIGHLIGHT("highlight", "\u25A8"),
    BOLD("bold", "B"),
    ITALIC("italic", "I"),
    UNDERLINE("underline", "U"),
    STRIKE("strike", "S"),
    LINK("link", "\u21B5\u2197"),
    DIVIDER("divider", "\u2014"),
    TABLE("table", "\u25A6"),
    TOGGLE("toggle", "\u25B8"),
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
 *
 * Reading never throws and never returns an empty strip: an unknown or missing selection falls
 * back to the full set, and taking the last button away is refused, because a strip with nothing
 * in it would leave the page with no tools at all.
 */
object EditorToolbarModel {

    val notesDefault: List<EditorAction> = listOf(
        EditorAction.COLOUR, EditorAction.HEADING, EditorAction.BULLET, EditorAction.NUMBER,
        EditorAction.CHECK, EditorAction.QUOTE, EditorAction.ALIGN, EditorAction.HIGHLIGHT,
        EditorAction.BOLD, EditorAction.ITALIC, EditorAction.UNDERLINE, EditorAction.STRIKE, EditorAction.LINK, EditorAction.DIVIDER,
        EditorAction.TABLE, EditorAction.TOGGLE, EditorAction.BLOCK, EditorAction.IMAGE,
        EditorAction.UNDO, EditorAction.REDO
    )

    val ideasDefault: List<EditorAction> = notesDefault

    /**
     * Page navigation and the settings gear are top-bar controls now, never bottom-toolbar
     * buttons, and there is no code-block tool: Notes/Ideas are writing surfaces, not a code
     * editor (inline code already in a note still renders, and typing a backtick still pairs
     * it — nothing new is offered). Their keys stay in the enum (and in any stored selection
     * / backup) so old data still decodes; [editingOnly] is what the bottom strip draws.
     */
    val notInBottomToolbar: List<EditorAction> = listOf(
        EditorAction.PREV, EditorAction.NEXT, EditorAction.ADD, EditorAction.STYLE,
        EditorAction.CODE
    )

    /**
     * Alignment arrived after stored toolbar selections already existed, so it is locked
     * into the strip: a selection saved before it existed must not leave it unreachable.
     */
    val alwaysOn: List<EditorAction> = listOf(EditorAction.ALIGN)

    /** The editing actions of a stored selection, in canonical order. */
    fun editingOnly(actions: Collection<EditorAction>): List<EditorAction> =
        ordered(actions + alwaysOn).filter { it !in notInBottomToolbar }

    fun byKey(key: String): EditorAction? = EditorAction.values().firstOrNull { it.key == key }

    /** The canonical order, so a chosen set always draws the same way. */
    fun ordered(actions: Collection<EditorAction>): List<EditorAction> {
        val chosen = actions.toSet()
        return EditorAction.values().filter { it in chosen }
    }

    fun encode(actions: Collection<EditorAction>): String =
        ordered(actions).joinToString(",") { it.key }

    fun decode(stored: String?, fallback: List<EditorAction>): List<EditorAction> {
        if (stored.isNullOrBlank()) return ordered(fallback)
        val parsed = stored.split(",").mapNotNull { byKey(it.trim()) }
        return if (parsed.isEmpty()) ordered(fallback) else ordered(parsed)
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
            else -> ordered(current + action)
        }
    }

    /** What the settings list shows next to each action: the button itself, or what it types. */
    fun shortcutText(action: EditorAction): String = when (action) {
        EditorAction.BOLD -> "B"
        EditorAction.ITALIC -> "I"
        else -> action.glyph
    }
}
