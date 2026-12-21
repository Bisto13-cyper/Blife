package com.blife_os.bisto.core

/**
 * A bounded history of what was typed, so a wrong move can always be taken back.
 *
 * It stores the state *before* each change. Keystrokes that follow each other inside
 * [coalesceMs] fold into one step: undoing a burst of typing should not walk back one letter at a
 * time. Structural edits (a new line, a colour, a list marker) pass force = true and always get
 * their own step.
 */
class UndoStack(
    private val limit: Int = 200,
    private val coalesceMs: Long = 450L
) {
    data class Snapshot(val text: String, val start: Int, val end: Int)

    private val past = ArrayDeque<Snapshot>()
    private val future = ArrayDeque<Snapshot>()
    private var lastRecordedAt = 0L

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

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
