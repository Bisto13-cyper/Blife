package com.blife_os.bisto.core

/**
 * Block writes waiting for the next autosave flush, one slot per block.
 *
 * The old single-slot pending write meant a keystroke in one block could cancel the unsaved
 * keystroke in another. Here every (page, block) keeps its own latest content: typing in block B
 * never drops what is still owed for block A, and typing again in A replaces only A's entry.
 * [drain] hands the whole queue to whoever writes it out, in the order blocks first became
 * pending. All operations are synchronized; the editor thread puts, a flush thread drains.
 */
class AutosaveQueue {

    /** One block's unsaved content, owed to [pageId]'s block [blockId]. */
    data class Pending(val pageId: Long, val blockId: String, val content: String)

    private val lock = Any()
    private val pending = LinkedHashMap<Pair<Long, String>, Pending>()

    /** Queues [content] for the block, replacing any older unsaved content for that same block. */
    fun put(pageId: Long, blockId: String, content: String) {
        synchronized(lock) {
            pending[pageId to blockId] = Pending(pageId, blockId, content)
        }
    }

    /** Returns everything pending, in first-queued order, and clears the queue. */
    fun drain(): List<Pending> = synchronized(lock) {
        val all = pending.values.toList()
        pending.clear()
        all
    }

    /** Everything pending, in first-queued order, without clearing the queue. */
    fun snapshot(): List<Pending> = synchronized(lock) { pending.values.toList() }

    /**
     * Removes [pending] only if it is still the block's current entry. False when a newer
     * keystroke has superseded it — that newer content is still owed and stays queued. A flush
     * uses this after writing, so it never clears content typed while it was writing.
     */
    fun removeIfMatches(pending: Pending): Boolean = synchronized(lock) {
        val key = pending.pageId to pending.blockId
        if (this.pending[key] == pending) {
            this.pending.remove(key)
            true
        } else {
            false
        }
    }

    val isEmpty: Boolean
        get() = synchronized(lock) { pending.isEmpty() }

    val size: Int
        get() = synchronized(lock) { pending.size }
}
