package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.IdeaLike
import com.blife_os.bisto.core.IdeaWorkflows
import com.blife_os.bisto.core.model.IdeaKind
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.NotePageEntity
import com.blife_os.bisto.data.entity.QuickNoteEntity

fun IdeaEntity.toLike(): IdeaLike = IdeaLike(
    id = id,
    title = title,
    body = notes,
    status = status,
    priority = priority,
    kind = kind,
    tags = tags,
    groupId = groupId,
    createdAt = createdAt,
    updatedAt = updatedAt,
    reminderAt = reminderAt,
    reminderFired = reminderFired,
    completedAt = completedAt,
    statusBeforeDone = statusBeforeDone
)

/**
 * Idea workflow writes (Phase 3). Every metadata change is column-scoped and returns the
 * reminder decision the caller must apply to WorkManager, so scheduling can never drift
 * from the stored row: edit re-arms, completing or clearing cancels, delete cancels.
 */
class IdeaRepository(
    private val db: BlifeDatabase,
    /** Settings-held file paths deletion must never take; see [FileDeletionGuard]. */
    protectedPaths: () -> Set<String>
) {

    private val ideas = db.ideaDao()
    private val blocks = NoteBlockRepository(db, protectedPaths)

    suspend fun byId(id: Long): IdeaEntity? = ideas.byId(id)

    /**
     * One-line quick capture: one insert, nothing else. No page/block creation, no
     * scheduling, no file work — the document pages are materialised lazily by
     * ensureDocument when (and if) the idea is promoted and opened. Returns 0 for blank.
     */
    suspend fun captureOneLine(
        text: String, groupId: Long = 0L,
        icon: String = "", coverUri: String? = null
    ): Long {
        val capture = IdeaWorkflows.parseCapture(text) ?: return 0L
        val position = (ideas.maxPositionInGroup(groupId) ?: -1) + 1
        return ideas.insert(
            IdeaEntity(
                title = capture.title,
                notes = capture.body,
                kind = capture.kind,
                groupId = groupId,
                position = position,
                icon = icon,
                coverUri = coverUri
            )
        )
    }

    suspend fun createFull(
        title: String = "", groupId: Long = 0L,
        icon: String = "", coverUri: String? = null
    ): Long {
        val position = (ideas.maxPositionInGroup(groupId) ?: -1) + 1
        return ideas.insert(
            IdeaEntity(
                title = title, kind = IdeaKind.FULL, groupId = groupId,
                position = position, icon = icon, coverUri = coverUri
            )
        )
    }

    /** A to-do idea: kind TODO explicitly, so it never depends on the legacy guess. */
    suspend fun createTodo(
        title: String = "", groupId: Long = 0L,
        icon: String = "", coverUri: String? = null
    ): Long {
        val position = (ideas.maxPositionInGroup(groupId) ?: -1) + 1
        return ideas.insert(
            IdeaEntity(
                title = title, kind = IdeaKind.TODO, groupId = groupId,
                position = position, icon = icon, coverUri = coverUri
            )
        )
    }

    /** Kind only, in place: identity, group, tags, dates and reminder survive. */
    suspend fun setKind(id: Long, kind: IdeaKind) {
        ideas.setKind(id, kind, System.currentTimeMillis())
    }

    /** Promote in place: the same row, so identity/group/tags/reminder all survive. */
    suspend fun promote(id: Long): IdeaEntity? {
        val idea = ideas.byId(id) ?: return null
        if (idea.kind == IdeaKind.FULL) return idea
        val now = System.currentTimeMillis()
        ideas.setKind(id, IdeaKind.FULL, now)
        return idea.copy(kind = IdeaKind.FULL, updatedAt = now)
    }

    /**
     * Status change with Done-archive semantics (spec §4): setting DONE is
     * moving to the archive (completion date + origin status recorded,
     * reminder cancelled by the returned decision); setting any other
     * status on an archived idea restores it and clears the completion.
     * Every surface that changes status goes through here, so no path can
     * complete an idea without archiving it properly.
     */
    suspend fun setStatus(id: Long, status: IdeaStatus): IdeaWorkflows.ReminderDecision {
        val now = System.currentTimeMillis()
        val before = ideas.byId(id) ?: return IdeaWorkflows.ReminderDecision.Cancel
        val like = before.toLike()
        val next = when {
            status == IdeaStatus.DONE -> IdeaWorkflows.movedToDone(like, now)
            IdeaWorkflows.isArchived(like) ->
                IdeaWorkflows.restored(like, now).copy(status = status)
            else -> like.copy(status = status, updatedAt = now)
        }
        ideas.setCompletion(id, next.status, next.completedAt, next.statusBeforeDone, now)
        val idea = ideas.byId(id) ?: return IdeaWorkflows.ReminderDecision.Cancel
        return IdeaWorkflows.reminderDecision(idea.toLike())
    }

    /** Move to the Done archive: retained with everything, never deleted. */
    suspend fun moveToDone(id: Long): IdeaWorkflows.ReminderDecision =
        setStatus(id, IdeaStatus.DONE)

    /** Restore from the Done archive to the status it was completed from. */
    suspend fun restoreFromDone(id: Long): IdeaWorkflows.ReminderDecision {
        val idea = ideas.byId(id) ?: return IdeaWorkflows.ReminderDecision.Cancel
        val restored = IdeaWorkflows.restored(idea.toLike(), System.currentTimeMillis())
        return setStatus(id, restored.status)
    }

    suspend fun cycleStatus(id: Long): IdeaWorkflows.ReminderDecision {
        val idea = ideas.byId(id) ?: return IdeaWorkflows.ReminderDecision.Cancel
        return setStatus(id, IdeaWorkflows.nextStatus(idea.status))
    }

    suspend fun setPriority(id: Long, priority: Priority) {
        ideas.setPriority(id, priority, System.currentTimeMillis())
    }

    /** Setting re-arms (fired resets); clearing cancels. Decision tells the scheduler. */
    suspend fun setReminder(id: Long, atMillis: Long?): IdeaWorkflows.ReminderDecision {
        val (at, fired) = IdeaWorkflows.reminderAfterEdit(atMillis)
        ideas.setReminder(id, at, fired, System.currentTimeMillis())
        val idea = ideas.byId(id) ?: return IdeaWorkflows.ReminderDecision.Cancel
        return IdeaWorkflows.reminderDecision(idea.toLike())
    }

    /** Due, unfired, not-done reminders up to [toMillis] — the sweep's set. */
    suspend fun dueReminders(toMillis: Long): List<IdeaEntity> = ideas.dueReminders(toMillis)

    /** Every reminder that should have work; rescheduled after a backup restore. */
    suspend fun pendingReminders(): List<IdeaEntity> = ideas.pendingReminders()

    suspend fun markReminderFired(id: Long) = ideas.markReminderFired(id)

    /**
     * Idea -> note. COPY leaves the idea untouched; MOVE deletes it (reminder cancelled
     * by the caller via the returned decision) only after the note and its copied pages
     * exist. Returns the new note id and the reminder decision to apply, or null when
     * the idea is gone. Pages/blocks are copied, never shared rows.
     */
    suspend fun convertToNote(
        id: Long,
        mode: IdeaWorkflows.ConvertMode
    ): Pair<Long, IdeaWorkflows.ReminderDecision>? {
        val idea = ideas.byId(id) ?: return null
        val plan = IdeaWorkflows.conversionFor(idea.toLike(), mode)
        val position = (db.noteDao().maxPositionInGroup(0L) ?: -1) + 1
        val noteId = db.withTransaction {
            val newId = db.noteDao().insert(
                NoteEntity(
                    title = plan.title,
                    bodyMarkdown = idea.notes,
                    ink = idea.ink,
                    fontSp = idea.fontSp,
                    tags = plan.tags,
                    coverUri = idea.coverUri,
                    icon = idea.icon,
                    position = position
                )
            )
            blocks.copyDocument(
                fromOwnerKind = NotePageEntity.OWNER_IDEA,
                fromOwnerId = id,
                toOwnerKind = NotePageEntity.OWNER_NOTE,
                toOwnerId = newId,
                legacyBody = idea.notes
            )
            newId
        }
        if (!plan.deleteIdeaAfter) {
            return noteId to IdeaWorkflows.reminderDecision(idea.toLike())
        }
        // Move: the note exists, so the idea can go. Orphaned image files are the
        // caller's to delete (same contract as document delete).
        // History follows the document into its note identity (Phase 8);
        // only a plain delete removes versions, and that warns first.
        val noteStableId = db.noteDao().byId(noteId)?.stableId
        if (!noteStableId.isNullOrBlank()) {
            com.blife_os.bisto.data.history.HistoryRepository(db).transfer(
                NotePageEntity.OWNER_IDEA, idea.stableId,
                NotePageEntity.OWNER_NOTE, noteStableId
            )
        }
        // Relations follow the move too (Phase 9): re-point idea links at the
        // note before deleteDocument removes the idea's rows. A plain COPY
        // above returns earlier and keeps the idea's links untouched.
        if (!noteStableId.isNullOrBlank() && idea.stableId.isNotBlank()) {
            db.withTransaction {
                db.relationDao().repointSource("idea", idea.stableId, "note", noteStableId)
                db.relationDao().repointTarget("idea", idea.stableId, "note", noteStableId)
            }
        }
        val orphaned = blocks.deleteDocument(NotePageEntity.OWNER_IDEA, id)
        lastMoveOrphans = orphaned
        return noteId to IdeaWorkflows.ReminderDecision.Cancel
    }

    /** Image files orphaned by the last MOVE conversion, for the caller to delete. */
    var lastMoveOrphans: Set<String> = emptySet()
        private set

    /**
     * Quick note -> idea, idempotently: converting twice returns the first idea instead
     * of a duplicate. The quick note stays, marked `idea:<id>` like task/project marks.
     */
    suspend fun quickNoteToIdea(note: QuickNoteEntity): Long {
        IdeaWorkflows.convertedIdeaId(note.convertedTo)?.let { existing ->
            if (ideas.byId(existing) != null) return existing
        }
        val capture = IdeaWorkflows.parseCapture(note.text) ?: return 0L
        return db.withTransaction {
            val position = (ideas.maxPositionInGroup(0L) ?: -1) + 1
            val id = ideas.insert(
                IdeaEntity(
                    title = capture.title,
                    notes = capture.body,
                    kind = capture.kind,
                    position = position
                )
            )
            db.quickNoteDao().update(note.copy(convertedTo = "idea:$id"))
            id
        }
    }
}
