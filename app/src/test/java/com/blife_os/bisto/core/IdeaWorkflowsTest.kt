package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.IdeaKind
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.core.model.Priority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 3 idea workflow rules: capture, promotion, filtering, reminders, conversion. */
class IdeaWorkflowsTest {

    private fun idea(
        id: Long = 1L,
        title: String = "Idea",
        body: String = "",
        status: IdeaStatus = IdeaStatus.IDEA,
        priority: Priority = Priority.NORMAL,
        kind: IdeaKind = IdeaKind.ONE_LINE,
        tags: String = "",
        groupId: Long = 0L,
        reminderAt: Long? = null,
        reminderFired: Boolean = false
    ) = IdeaLike(
        id = id, title = title, body = body, status = status, priority = priority,
        kind = kind, tags = tags, groupId = groupId,
        createdAt = 100L, updatedAt = 200L,
        reminderAt = reminderAt, reminderFired = reminderFired
    )

    // ---------- capture ----------

    @Test
    fun `one typed line captures as a one-line idea`() {
        val capture = IdeaWorkflows.parseCapture("  Build a treehouse  ")!!
        assertEquals("Build a treehouse", capture.title)
        assertEquals("", capture.body)
        assertEquals(IdeaKind.ONE_LINE, capture.kind)
    }

    @Test
    fun `extra lines become a full idea and nothing is dropped`() {
        val capture = IdeaWorkflows.parseCapture("Title\nfirst detail\nsecond detail")!!
        assertEquals("Title", capture.title)
        assertEquals("first detail\nsecond detail", capture.body)
        assertEquals(IdeaKind.FULL, capture.kind)
    }

    @Test
    fun `blank capture is nothing`() {
        assertNull(IdeaWorkflows.parseCapture(""))
        assertNull(IdeaWorkflows.parseCapture("   \n  "))
    }

    // ---------- promotion ----------

    @Test
    fun `promotion preserves identity and every field but kind`() {
        val before = idea(
            id = 42L, title = "Keep me", body = "words", status = IdeaStatus.PLANNED,
            priority = Priority.HIGH, tags = "home, fun", groupId = 7L,
            reminderAt = 999L
        )
        val after = IdeaWorkflows.promote(before)
        assertEquals(IdeaKind.FULL, after.kind)
        assertEquals(before.copy(kind = IdeaKind.FULL), after)
        assertEquals(42L, after.id)
    }

    @Test
    fun `promoting a full idea changes nothing`() {
        val full = idea(kind = IdeaKind.FULL)
        assertEquals(full, IdeaWorkflows.promote(full))
    }

    // ---------- status ----------

    @Test
    fun `status cycles through done and parked and back`() {
        assertEquals(IdeaStatus.PLANNED, IdeaWorkflows.nextStatus(IdeaStatus.IDEA))
        assertEquals(IdeaStatus.STARTED, IdeaWorkflows.nextStatus(IdeaStatus.PLANNED))
        assertEquals(IdeaStatus.DONE, IdeaWorkflows.nextStatus(IdeaStatus.STARTED))
        assertEquals(IdeaStatus.PARKED, IdeaWorkflows.nextStatus(IdeaStatus.DONE))
        assertEquals(IdeaStatus.IDEA, IdeaWorkflows.nextStatus(IdeaStatus.PARKED))
        assertTrue(IdeaWorkflows.isComplete(IdeaStatus.DONE))
        assertFalse(IdeaWorkflows.isComplete(IdeaStatus.PARKED))
    }

    // ---------- filtering & search ----------

    private val shelf = listOf(
        idea(1L, "Treehouse", status = IdeaStatus.IDEA, priority = Priority.HIGH,
            tags = "home, fun", groupId = 5L),
        idea(2L, "Learn piano", body = "practice scales", status = IdeaStatus.STARTED,
            priority = Priority.NORMAL, kind = IdeaKind.FULL, tags = "music", groupId = 6L),
        idea(3L, "Home gym", status = IdeaStatus.DONE, priority = Priority.HIGH,
            tags = "homework", groupId = 5L)
    )

    @Test
    fun `empty filter matches everything`() {
        assertEquals(3, IdeaWorkflows.applyFilter(shelf, IdeaWorkflows.Filter()).size)
        assertFalse(IdeaWorkflows.Filter().isActive)
    }

    @Test
    fun `status and priority filters combine`() {
        val filter = IdeaWorkflows.Filter(
            statuses = setOf(IdeaStatus.IDEA, IdeaStatus.DONE),
            priorities = setOf(Priority.HIGH)
        )
        assertEquals(listOf(1L, 3L), IdeaWorkflows.applyFilter(shelf, filter).map { it.id })
    }

    @Test
    fun `kind filter separates one-line from full`() {
        val filter = IdeaWorkflows.Filter(kinds = setOf(IdeaKind.ONE_LINE))
        assertEquals(listOf(1L, 3L), IdeaWorkflows.applyFilter(shelf, filter).map { it.id })
    }

    @Test
    fun `tag filter is whole-tag, not substring`() {
        val filter = IdeaWorkflows.Filter(tag = "home")
        assertEquals(listOf(1L), IdeaWorkflows.applyFilter(shelf, filter).map { it.id })
        val hashed = IdeaWorkflows.Filter(tag = "#HOME")
        assertEquals(listOf(1L), IdeaWorkflows.applyFilter(shelf, hashed).map { it.id })
    }

    @Test
    fun `search covers title body and tags`() {
        assertEquals(
            listOf(2L),
            IdeaWorkflows.applyFilter(shelf, IdeaWorkflows.Filter(query = "scales")).map { it.id }
        )
        assertEquals(
            listOf(2L),
            IdeaWorkflows.applyFilter(shelf, IdeaWorkflows.Filter(query = "music")).map { it.id }
        )
        assertEquals(
            listOf(1L),
            IdeaWorkflows.applyFilter(shelf, IdeaWorkflows.Filter(query = "TREE")).map { it.id }
        )
    }

    @Test
    fun `group scope isolates groups including subgroups`() {
        val groups = listOf(
            DocGroupRef(id = 5L, parentId = 0L, name = "Home"),
            DocGroupRef(id = 6L, parentId = 5L, name = "Music"),
            DocGroupRef(id = 9L, parentId = 0L, name = "Other")
        )
        val scope = DocumentGroups.scopeIds(groups, 5L)
        val filter = IdeaWorkflows.Filter(groupScope = scope)
        assertEquals(listOf(1L, 2L, 3L), IdeaWorkflows.applyFilter(shelf, filter).map { it.id })

        val otherScope = DocumentGroups.scopeIds(groups, 9L)
        assertTrue(
            IdeaWorkflows.applyFilter(shelf, IdeaWorkflows.Filter(groupScope = otherScope))
                .isEmpty()
        )
    }

    @Test
    fun `tag counts are most-used first and case-insensitive`() {
        val ideas = listOf(
            idea(1L, tags = "Home, fun"),
            idea(2L, tags = "home"),
            idea(3L, tags = "music, home")
        )
        val counts = IdeaWorkflows.tagCounts(ideas)
        assertEquals("Home" to 3, counts.first())
        assertEquals(3, counts.size)
    }

    @Test
    fun `board has every active status column in workflow order, done archived apart`() {
        val board = IdeaWorkflows.board(shelf)
        assertEquals(
            IdeaStatus.entries.filter { it != IdeaStatus.DONE },
            board.map { it.first }
        )
        assertEquals(listOf(1L), board.first { it.first == IdeaStatus.IDEA }.second.map { it.id })
        assertTrue(board.first { it.first == IdeaStatus.PARKED }.second.isEmpty())
    }

    // ---------- reminders ----------

    @Test
    fun `reminder schedules only while set unfired and not done`() {
        assertEquals(
            IdeaWorkflows.ReminderDecision.Schedule(500L),
            IdeaWorkflows.reminderDecision(idea(reminderAt = 500L))
        )
        assertEquals(
            IdeaWorkflows.ReminderDecision.Cancel,
            IdeaWorkflows.reminderDecision(idea(reminderAt = null))
        )
        assertEquals(
            IdeaWorkflows.ReminderDecision.Cancel,
            IdeaWorkflows.reminderDecision(idea(reminderAt = 500L, reminderFired = true))
        )
        assertEquals(
            IdeaWorkflows.ReminderDecision.Cancel,
            IdeaWorkflows.reminderDecision(
                idea(status = IdeaStatus.DONE, reminderAt = 500L)
            )
        )
        // Parked ideas may still remind: parking is "later", not "finished".
        assertEquals(
            IdeaWorkflows.ReminderDecision.Schedule(500L),
            IdeaWorkflows.reminderDecision(
                idea(status = IdeaStatus.PARKED, reminderAt = 500L)
            )
        )
    }

    @Test
    fun `editing a reminder re-arms it and clearing cancels`() {
        assertEquals(700L to false, IdeaWorkflows.reminderAfterEdit(700L))
        assertEquals(null to false, IdeaWorkflows.reminderAfterEdit(null))
    }

    @Test
    fun `due reminders respect window fired and done`() {
        val ideas = listOf(
            idea(1L, reminderAt = 100L),
            idea(2L, reminderAt = 200L, reminderFired = true),
            idea(3L, status = IdeaStatus.DONE, reminderAt = 150L),
            idea(4L, reminderAt = 900L),
            idea(5L, reminderAt = null)
        )
        assertEquals(
            listOf(1L),
            IdeaWorkflows.dueReminders(ideas, fromMillis = 0L, toMillis = 300L).map { it.id }
        )
    }

    // ---------- conversion ----------

    @Test
    fun `copy conversion keeps the idea, move deletes it after`() {
        val source = idea(title = "T", tags = "a, b", reminderAt = 500L)
        val copy = IdeaWorkflows.conversionFor(source, IdeaWorkflows.ConvertMode.COPY)
        assertEquals("T", copy.title)
        assertEquals("a, b", copy.tags)
        assertFalse(copy.deleteIdeaAfter)
        assertFalse(copy.cancelReminderAfter)

        val move = IdeaWorkflows.conversionFor(source, IdeaWorkflows.ConvertMode.MOVE)
        assertTrue(move.deleteIdeaAfter)
        assertTrue(move.cancelReminderAfter)
    }

    @Test
    fun `quick note conversion marker is idempotent`() {
        assertEquals(12L, IdeaWorkflows.convertedIdeaId("idea:12"))
        assertNull(IdeaWorkflows.convertedIdeaId("task:12"))
        assertNull(IdeaWorkflows.convertedIdeaId("project:12"))
        assertNull(IdeaWorkflows.convertedIdeaId(null))
        assertNull(IdeaWorkflows.convertedIdeaId("idea:0"))
        assertNull(IdeaWorkflows.convertedIdeaId("idea:abc"))
    }
}
