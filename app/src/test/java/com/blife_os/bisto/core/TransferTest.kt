package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** The nested lists, the two approvals, and one category failing without hiding the others. */
class TransferTest {

    private val notes = TransferCatalog.categories.first { it.id == TransferCatalog.NOTES }
    private val roadmaps = TransferCatalog.categories.first { it.id == TransferCatalog.ROADMAPS }

    @Test
    fun `a section means all of its children or none`() {
        val all = TransferCatalog.toggleCategory(emptySet(), notes)
        assertTrue(all.contains("notes.all"))
        assertTrue(all.contains("notes.attachments"))
        assertEquals(TransferCatalog.Tri.ALL, TransferCatalog.state(all, notes))
        val none = TransferCatalog.toggleCategory(all, notes)
        assertEquals(TransferCatalog.Tri.NONE, TransferCatalog.state(none, notes))
    }

    @Test
    fun `one child picked makes its section partial`() {
        val one = TransferCatalog.toggleChild(emptySet(), "notes.folders")
        assertEquals(TransferCatalog.Tri.SOME, TransferCatalog.state(one, notes))
    }

    @Test
    fun `select all never picks a secret`() {
        val all = TransferCatalog.selectAll()
        assertFalse("notes.vault" in all)
        assertTrue("notes.all" in all)
        // It can still be picked by name, and only then does it travel.
        val named = TransferCatalog.toggleChild(emptySet(), "notes.vault")
        assertTrue(TransferCatalog.sensitiveSelected(named).contains("notes.vault"))
    }

    @Test
    fun `a section with no working import cannot be sent`() {
        val themes = TransferCatalog.categories.first { it.id == TransferCatalog.THEMES }
        val picked = TransferCatalog.toggleCategory(emptySet(), themes)
        assertTrue(TransferCatalog.effective(picked).isEmpty())
    }

    @Test
    fun `nothing travels until both sides approved`() {
        val session = TransferSession("Moslato's phone", "482913")
        // Choosing before anyone approved leaves the session where it was: the preview is not
        // reachable until both sides have said yes.
        session.choose(setOf("notes.all"), setOf("notes.all"))
        assertFalse(session.begin())
        assertEquals(SessionStage.IDENTIFIED, session.stage)
        session.approveOneSide()
        assertFalse("one side alone must not start a transfer", session.begin())
        session.approveOtherSide()
        assertTrue(session.bothApproved)
        session.choose(setOf("notes.all"), setOf("notes.all"))
        assertEquals(SessionStage.PREVIEW, session.stage)
        assertTrue(session.begin())
        assertEquals(SessionStage.TRANSFERRING, session.stage)
    }

    @Test
    fun `only what both sides picked travels`() {
        val session = TransferSession("peer", "111111")
        session.approve()
        session.choose(
            send = setOf("notes.all", "ideas.all"),
            accept = setOf("notes.all", "persons.contacts")
        )
        assertEquals(setOf("notes.all"), session.agreed)
    }

    @Test
    fun `a failed category can be retried on its own`() {
        val session = TransferSession("peer", "222222")
        session.approve()
        session.choose(setOf("notes.all", "ideas.all"), setOf("notes.all", "ideas.all"))
        assertTrue(session.begin())
        session.update(TransferCatalog.NOTES, CategoryOutcome.Status.DONE, items = 12)
        session.update(TransferCatalog.IDEAS, CategoryOutcome.Status.FAILED, message = "the link dropped")
        assertEquals(listOf(TransferCatalog.IDEAS), session.retryable())
        // The finished one stays finished.
        assertTrue(session.outcomes.first { it.categoryId == TransferCatalog.NOTES }.status == CategoryOutcome.Status.DONE)
        session.retry(TransferCatalog.IDEAS)
        assertEquals(SessionStage.TRANSFERRING, session.stage)
    }

    @Test
    fun `the session ends when the work finishes or he disconnects`() {
        val session = TransferSession("peer", "333333")
        session.approve()
        session.choose(setOf("roadmaps.blueprint"), setOf("roadmaps.blueprint"))
        session.begin()
        session.update(TransferCatalog.ROADMAPS, CategoryOutcome.Status.DONE, items = 3)
        assertEquals(SessionStage.RESULTS, session.stage)
        session.end()
        assertTrue(session.ended)
    }

    @Test
    fun `a package from a newer schema is refused before it is imported`() {
        TransferEngine.clear()
        TransferEngine.register(object : TransferFeature {
            override val categoryId = TransferCatalog.NOTES
            override val schemaVersion = 1
            override suspend fun estimate(selected: Set<String>) = TransferEstimate(0, 0)
            override suspend fun build(selected: Set<String>) =
                TransferPackage(categoryId, 1, ByteArray(0), 0, 0)
            override suspend fun verify(packageRef: TransferPackage) = TransferCheck.Ok
            override suspend fun import(packageRef: TransferPackage, policy: ConflictPolicy) =
                ImportOutcome.Imported(0, 0)
        })
        val newer = TransferPackage(TransferCatalog.NOTES, 2, ByteArray(0), 0, 0)
        assertTrue(runBlocking { TransferEngine.verify(newer) } is TransferCheck.Refused)
        val unknown = TransferPackage("unknown.category", 1, ByteArray(0), 0, 0)
        assertTrue(runBlocking { TransferEngine.verify(unknown) } is TransferCheck.Refused)
        val fine = TransferPackage(TransferCatalog.NOTES, 1, ByteArray(0), 0, 0)
        assertTrue(runBlocking { TransferEngine.verify(fine) } is TransferCheck.Ok)
    }

    @Test
    fun `the estimate counts only what was picked`() {
        TransferEngine.clear()
        TransferEngine.register(object : TransferFeature {
            override val categoryId = TransferCatalog.ROADMAPS
            override val schemaVersion = 1
            override suspend fun estimate(selected: Set<String>) = TransferEstimate(selected.size, 100L * selected.size)
            override suspend fun build(selected: Set<String>) = TransferPackage(categoryId, 1, ByteArray(0), 0, 0)
            override suspend fun verify(packageRef: TransferPackage) = TransferCheck.Ok
            override suspend fun import(packageRef: TransferPackage, policy: ConflictPolicy) =
                ImportOutcome.Imported(0, 0)
        })
        val estimate = runBlocking { TransferEngine.estimate(setOf("roadmaps.blueprint", "roadmaps.assets")) }
        assertEquals(2, estimate[TransferCatalog.ROADMAPS]?.items)
        assertTrue(estimate[TransferCatalog.NOTES] == null)
    }
}
