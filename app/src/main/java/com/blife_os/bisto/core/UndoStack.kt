package com.blife_os.bisto.core

/**
 * A bounded history of what was typed, so a wrong move can always be taken back.
 *
 * It stores the state *before* each change. Keystrokes that follow each other inside
 * [coalesceMs] fold into one step: undoing a burst of typing should not walk back one letter at a
 * time. Structural edits (a new line, a colour, a list marker) pass force = true and always get
 * their own step.
 *
 * A snapshot also carries the page's block data (table colours/widths/merges, image
 * size/alignment/crop, block alignment) keyed by stable block id, so a data-only style
 * change is a history step exactly like a text change and undoing restores the look as
 * well as the words, in the order they happened. An empty [Snapshot.blockData] means
 * "not recorded" (a caller that only knows the text): undoing into it leaves block
 * data untouched rather than clearing it.
 */
class UndoStack(
    private val limit: Int = 200,
    private val coalesceMs: Long = 450L
) {
    data class Snapshot(
        val text: String,
        val start: Int,
        val end: Int,
        val blockData: Map<String, String> = emptyMap()
    )

    private val past = ArrayDeque<Snapshot>()
    private val future = ArrayDeque<Snapshot>()
    private var lastRecordedAt = 0L

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /**
     * Every text (and block-data value) an undo/redo step could bring back.
     * File deletion checks candidates against these: undoing must never
     * restore a reference to a file that was deleted underneath it.
     */
    fun snapshotTexts(): List<String> =
        (past + future).flatMap { snapshot ->
            listOf(snapshot.text) + snapshot.blockData.values
        }

    val undoDepth: Int get() = past.size
    val redoDepth: Int get() = future.size

    /** Forgets everything and starts from [text]: used when a page is first opened. */
    fun reset(text: String) {
        past.clear()
        future.clear()
        lastRecordedAt = 0L
    }

    /** Remembers [before] as the state to come back to. */
    fun record(before: Snapshot, now: Long = System.currentTimeMillis(), force: Boolean = false) {
        future.clear()
        val insideBurst = !force && past.isNotEmpty() && now - lastRecordedAt <= coalesceMs
        if (!insideBurst) {
            past.addLast(before)
            while (past.size > limit) past.removeFirst()
        }
        lastRecordedAt = now
    }

    fun undo(current: Snapshot): Snapshot? {
        val previous = past.removeLastOrNull() ?: return null
        future.addLast(current)
        lastRecordedAt = 0L
        return previous
    }

    fun redo(current: Snapshot): Snapshot? {
        val next = future.removeLastOrNull() ?: return null
        past.addLast(current)
        lastRecordedAt = 0L
        return next
    }
}
