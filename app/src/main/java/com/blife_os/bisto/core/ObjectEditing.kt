package com.blife_os.bisto.core

/**
 * Contextual editing of page objects (Advanced Editor Upgrade Phase 4):
 * tables and images carry no persistent editing toolbar. A long-press
 * (or the accessible alternative) selects one object by its stable block
 * id and shows only that object's toolbar; a normal tap never opens it —
 * tapping a table cell still edits the cell, tapping an image does
 * nothing. Everything here is pure so the selection rules are testable
 * without a phone; the Compose layer only feeds events in.
 */

/** The block kinds that are edited as objects. */
enum class ObjectKind { TABLE, IMAGE }

/** One selected object, by stable block id (never by position). */
data class ObjectSelection(val blockId: String, val kind: ObjectKind)

/**
 * Which object, if any, shows its contextual toolbar. Transitions are
 * the whole contract:
 *  - long-press selects, and long-pressing another object transfers;
 *  - a normal tap never selects, and tapping outside the selected
 *    object (text, a gap, another object) dismisses;
 *  - scrolling / text editing dismiss only when the writer's settings
 *    say so;
 *  - the accessible alternative (TalkBack custom action, or the menu
 *    button shown when long-press is off) selects exactly like a
 *    long-press, so turning long-press off never removes editing.
 */
data class ObjectSelectionState(val selected: ObjectSelection? = null) {

    fun isSelected(blockId: String): Boolean = selected?.blockId == blockId

    /** Long-press on an object; a no-op when the writer turned it off. */
    fun onLongPress(
        blockId: String,
        kind: ObjectKind,
        settings: InteractionSettings
    ): ObjectSelectionState =
        if (!settings.longPressEnabled) this
        else copy(selected = ObjectSelection(blockId, kind))

    /** TalkBack custom action / menu button: always available. */
    fun onAccessibleSelect(
        blockId: String,
        kind: ObjectKind
    ): ObjectSelectionState = copy(selected = ObjectSelection(blockId, kind))

    /**
     * A normal tap. On the selected object itself it changes nothing
     * (cell editing, toolbar buttons); anywhere else it dismisses.
     * It never selects: [tappedBlockId] being an unselected object
     * still only dismisses the current selection.
     */
    fun onTap(tappedBlockId: String?): ObjectSelectionState =
        if (selected == null || tappedBlockId == selected.blockId) this
        else copy(selected = null)

    fun onScroll(settings: InteractionSettings): ObjectSelectionState =
        if (settings.dismissOnScroll) copy(selected = null) else this

    /** Text editing started (a cell, or another block's words). */
    fun onTextEdit(settings: InteractionSettings): ObjectSelectionState =
        if (settings.dismissOnEdit) copy(selected = null) else this

    fun dismiss(): ObjectSelectionState =
        if (selected == null) this else copy(selected = null)

    /** The selected block left the page (deleted, page turned): clear. */
    fun retainOnly(blockIds: Set<String>): ObjectSelectionState =
        if (selected == null || selected.blockId in blockIds) this
        else copy(selected = null)
}

/**
 * Interactions settings (Phase 4), one encoded value per section like
 * [EditorAssistSettings].
 *
 * The long-press duration is the writer's choice: [SYSTEM_DURATION]
 * (the default) follows the system long-press timeout exactly as
 * before, and a custom value is honoured by the object long-press
 * detector's own press timer — it already observes the press itself
 * and only fires after a stationary hold, so timing that hold
 * ourselves is reliable, not a fake. The one honest limit: text
 * selection inside a table cell still starts on the system timeout,
 * so a custom duration longer than the system's can let cell
 * selection begin before the object toolbar opens (the toolbar then
 * takes over the gesture). The accessible alternative (TalkBack
 * custom action, menu button when long-press is off) is unaffected
 * by the duration.
 */
data class InteractionSettings(
    /** Long-press a table/image to select it and show its toolbar. */
    val longPressEnabled: Boolean = true,
    /** Scrolling the page dismisses the contextual toolbar. */
    val dismissOnScroll: Boolean = true,
    /** Starting to edit text (a cell or other words) dismisses it. */
    val dismissOnEdit: Boolean = true,
    /**
     * How long the press must hold, in milliseconds, or
     * [SYSTEM_DURATION] for the system timeout.
     */
    val longPressDurationMs: Int = SYSTEM_DURATION
) {
    fun restored(): InteractionSettings = InteractionSettings()

    /** The custom hold time, or null to use the system timeout. */
    val customLongPressMs: Long?
        get() = longPressDurationMs.takeIf { it != SYSTEM_DURATION }?.toLong()

    fun encode(): String = listOf(
        if (longPressEnabled) "1" else "0",
        if (dismissOnScroll) "1" else "0",
        if (dismissOnEdit) "1" else "0",
        longPressDurationMs.toString()
    ).joinToString("|")

    companion object {
        /** Follow the system long-press timeout. */
        const val SYSTEM_DURATION = 0

        /** The durations Settings offers, system first. */
        val DURATION_CHOICES = listOf(SYSTEM_DURATION, 250, 400, 600, 900)

        const val MIN_DURATION_MS = 150
        const val MAX_DURATION_MS = 2000

        /** Anything unrecognised reads as the default for that field.
         *  A stored value from before the duration existed (three
         *  fields) reads as the system duration. */
        fun decode(raw: String?): InteractionSettings {
            val parts = raw?.split("|").orEmpty()
            fun flag(index: Int, default: Boolean): Boolean =
                when (parts.getOrNull(index)) {
                    "1" -> true
                    "0" -> false
                    else -> default
                }
            val defaults = InteractionSettings()
            val duration = parts.getOrNull(3)?.toIntOrNull()
                ?.takeIf { it == SYSTEM_DURATION || it in MIN_DURATION_MS..MAX_DURATION_MS }
                ?: defaults.longPressDurationMs
            return InteractionSettings(
                longPressEnabled = flag(0, defaults.longPressEnabled),
                dismissOnScroll = flag(1, defaults.dismissOnScroll),
                dismissOnEdit = flag(2, defaults.dismissOnEdit),
                longPressDurationMs = duration
            )
        }
    }
}

/** Actions a contextual toolbar may offer. Only supported ones exist. */
enum class ObjectAction {
    // Table
    ADD_ROW, ADD_COLUMN, REMOVE_ROW, REMOVE_COLUMN,
    ALIGN_COLUMN, TABLE_COLORS,
    MERGE_RIGHT, MERGE_DOWN, UNMERGE,
    // Image
    REPLACE_IMAGE, RESIZE_NARROWER, RESIZE_WIDER,
    ALIGN_START, ALIGN_CENTER, ALIGN_END, EDIT_DESCRIPTION,
    CROP_IMAGE,
    // Both
    MOVE_UP, MOVE_DOWN, DELETE
}

object ObjectActions {
    /**
     * The table toolbar: row/column structure, column alignment and
     * colours (the floated list), cell merge/unmerge for the focused
     * cell (spans live in the block data, see TableMerge), move and
     * delete.
     */
    val table: List<ObjectAction> = listOf(
        ObjectAction.ADD_ROW, ObjectAction.ADD_COLUMN,
        ObjectAction.REMOVE_ROW, ObjectAction.REMOVE_COLUMN,
        ObjectAction.ALIGN_COLUMN, ObjectAction.TABLE_COLORS,
        ObjectAction.MERGE_RIGHT, ObjectAction.MERGE_DOWN,
        ObjectAction.UNMERGE,
        ObjectAction.MOVE_UP, ObjectAction.MOVE_DOWN,
        ObjectAction.DELETE
    )

    /**
     * The image toolbar: replace (choose again), resize, alignment,
     * description (its properties), crop (a window stored in the
     * block data, see ImageCrop), move and delete.
     */
    val image: List<ObjectAction> = listOf(
        ObjectAction.REPLACE_IMAGE,
        ObjectAction.RESIZE_NARROWER, ObjectAction.RESIZE_WIDER,
        ObjectAction.ALIGN_START, ObjectAction.ALIGN_CENTER,
        ObjectAction.ALIGN_END, ObjectAction.EDIT_DESCRIPTION,
        ObjectAction.CROP_IMAGE,
        ObjectAction.MOVE_UP, ObjectAction.MOVE_DOWN,
        ObjectAction.DELETE
    )

    fun forKind(kind: ObjectKind): List<ObjectAction> = when (kind) {
        ObjectKind.TABLE -> table
        ObjectKind.IMAGE -> image
    }
}

/**
 * The divider as one object (Phase 4 completion of the 0.53 behaviour):
 * a tap selects the whole stored line, Delete/Backspace removes the
 * whole object, tapping elsewhere clears the selection, and no caret
 * ever sits inside it. The stored line lives in a block (its own block
 * normally, so the block id is its stable identity; a divider inside a
 * multi-line block is identified by that block plus its line). Deletion
 * itself stays in [MarkdownTyping.deleteRange], the one place that
 * knows the adjacent-newline rules; these helpers only decide what a
 * tap selects and whether the object is wholly selected.
 */
object DividerObject {

    /**
     * The whole-divider selection for a tap whose stored offset is
     * [origOffset], or null when the tap was not on a divider line.
     * The range is exactly the stored divider characters (indent
     * excluded), so copy/delete act on the object and nothing else.
     */
    fun selectionAt(text: String, origOffset: Int): IntRange? {
        val divider = RichText.render(text).dividers.firstOrNull {
            origOffset in it.origStart..it.origEnd
        } ?: return null
        return divider.origStart until divider.origEnd
    }

    /** True when [selectionStart]..[selectionEnd] is exactly one divider. */
    fun isWholeSelected(
        text: String,
        selectionStart: Int,
        selectionEnd: Int
    ): Boolean {
        if (selectionStart >= selectionEnd) return false
        return RichText.render(text).dividers.any {
            it.origStart == selectionStart && it.origEnd == selectionEnd
        }
    }

    /**
     * Delete the divider at [origOffset] whole, adjacent lines
     * untouched apart from closing up one newline. Null when the
     * offset is not on a divider. Undo is the editor history's text
     * snapshot, which restores the line at its position with its exact
     * stored form (a divider has no data-field properties).
     */
    fun deleteAt(text: String, origOffset: Int): TextEdit? {
        val range = selectionAt(text, origOffset) ?: return null
        return MarkdownTyping.deleteRange(text, range.first, range.last + 1)?.edit
    }
}

/**
 * Restoring a deleted object's private data (table colours/widths,
 * image size/alignment) on undo. History snapshots are page text, so
 * undoing a delete recreates the block's content with empty data; the
 * editor remembers what it deleted and this decides which recreated
 * block gets the data back: the block at the deleted position when it
 * matches, else the first recreated block with the same kind and exact
 * content and still-empty data. Null means nothing to restore (the
 * undo did not bring this object back).
 */
object DeletedObjectData {
    data class Remembered(
        val kind: String,
        val content: String,
        val data: String,
        val index: Int
    )

    data class Candidate(
        val id: String,
        val kind: String,
        val content: String,
        val data: String
    )

    fun match(
        remembered: Remembered,
        candidates: List<Candidate>
    ): Candidate? {
        if (remembered.data.isBlank()) return null
        fun fits(candidate: Candidate): Boolean =
            candidate.kind == remembered.kind &&
                candidate.content == remembered.content &&
                candidate.data.isBlank()
        candidates.getOrNull(remembered.index)?.takeIf(::fits)?.let { return it }
        return candidates.firstOrNull(::fits)
    }
}
