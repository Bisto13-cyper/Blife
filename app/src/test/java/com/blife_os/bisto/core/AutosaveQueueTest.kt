package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pending block writes are per-block: a newer keystroke in one block never drops the unsaved
 * content of another, which the old single-slot pending write could do.
 */
class AutosaveQueueTest {

    @Test
    fun a_keystroke_in_one_block_never_drops_another_blocks_pending_write() {
        val queue = AutosaveQueue()
        queue.put(pageId = 1, blockId = "a", content = "first")
        queue.put(pageId = 1, blockId = "b", content = "second")
        queue.put(pageId = 1, blockId = "b", content = "second, edited")
        val drained = queue.drain()
        assertEquals(
            listOf(
                AutosaveQueue.Pending(1, "a", "first"),
                AutosaveQueue.Pending(1, "b", "second, edited")
            ),
            drained
        )
        assertTrue(queue.isEmpty)
        assertEquals(0, queue.size)
    }

    @Test
    fun putting_the_same_block_again_replaces_only_that_block() {
        val queue = AutosaveQueue()
        queue.put(1, "a", "old")
        queue.put(2, "a", "other page, same block id")
        queue.put(1, "a", "new")
        assertEquals(2, queue.size)
        assertEquals(
            listOf(
                AutosaveQueue.Pending(1, "a", "new"),
                AutosaveQueue.Pending(2, "a", "other page, same block id")
            ),
            queue.snapshot()
        )
    }

    @Test
    fun drain_returns_first_queued_order_and_clears() {
        val queue = AutosaveQueue()
        queue.put(1, "c", "3")
        queue.put(1, "a", "1")
        queue.put(1, "b", "2")
        // Replacing an entry does not move it: order is when the block first became pending.
        queue.put(1, "a", "1, edited")
        assertEquals(listOf("c", "a", "b"), queue.drain().map { it.blockId })
        assertTrue(queue.isEmpty)
        assertEquals(emptyList<AutosaveQueue.Pending>(), queue.drain())
    }

    @Test
    fun snapshot_does_not_clear_the_queue() {
        val queue = AutosaveQueue()
        queue.put(1, "a", "text")
        assertEquals(1, queue.snapshot().size)
        assertFalse(queue.isEmpty)
        assertEquals(1, queue.size)
    }

    @Test
    fun remove_if_matches_refuses_a_superseded_entry() {
        val queue = AutosaveQueue()
        queue.put(1, "a", "written by the flush")
        val flushing = queue.snapshot().single()
        // A keystroke lands while the flush is writing; its content is still owed.
        queue.put(1, "a", "typed during flush")
        assertFalse(queue.removeIfMatches(flushing))
        assertEquals(
            listOf(AutosaveQueue.Pending(1, "a", "typed during flush")),
            queue.snapshot()
        )
        assertTrue(queue.removeIfMatches(AutosaveQueue.Pending(1, "a", "typed during flush")))
        assertTrue(queue.isEmpty)
        assertFalse(queue.removeIfMatches(flushing))
    }
}
