package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.IdeaKind
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.core.model.Priority

/**
 * Ideas workflow rules as pure logic (Phase 3): capture parsing, promotion, filtering,
 * board grouping, reminder decisions and conversion semantics. The UI and the database
 * both ask here, so a rule is tested once and behaves the same on every surface.
 * Nothing in this file touches Android, Room or Compose.
 */

/** The slice of an idea row the workflow rules need. */
data class IdeaLike(
    val id: Long,
    val title: String,
    val body: String = "",
    val status: IdeaStatus = IdeaStatus.IDEA,
    val priority: Priority = Priority.NORMAL,
    val kind: IdeaKind = IdeaKind.FULL,
    val tags: String = "",
    val groupId: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val reminderAt: Long? = null,
    val reminderFired: Boolean = false,
    /** When the idea was moved to Done; null while it is active. */
    val completedAt: Long? = null,
    /** The status it held before Done, so restoring returns it there. */
    val statusBeforeDone: String = ""
)

object IdeaWorkflows {

    /** What a capture becomes: a title, and the rest of the words as its body. */
    data class Capture(val title: String, val body: String, val kind: IdeaKind)

    /**
     * Quick capture parsing. One typed line is a one-line idea, exactly as typed (trimmed).
     * Extra lines (pasted text, a quick note being converted) make it a full idea whose
     * first line is the title and the rest is the body — nothing typed is dropped.
     * Blank input captures nothing.
     */
    fun parseCapture(text: String): Capture? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val lines = trimmed.lines()
        val title = lines.first().trim()
        if (title.isEmpty()) return null
        val rest = lines.drop(1).joinToString("\n").trim()
        return if (rest.isEmpty()) {
            Capture(title = title, body = "", kind = IdeaKind.ONE_LINE)
        } else {
            Capture(title = title, body = rest, kind = IdeaKind.FULL)
        }
    }

    /**
     * Promotion changes the kind and nothing else: same id, same title/body, same status,
     * priority, tags, group, dates and reminder. Identity is the row, so relationships
     * (Phase 7) keyed by the idea survive untouched, and no second row is created.
     */
    fun promote(idea: IdeaLike): IdeaLike =
        if (idea.kind == IdeaKind.FULL) idea else idea.copy(kind = IdeaKind.FULL)

    /** The next status when the chip is tapped: forward through the work, then parked, then back. */
    fun nextStatus(status: IdeaStatus): IdeaStatus = when (status) {
        IdeaStatus.IDEA -> IdeaStatus.PLANNED
        IdeaStatus.PLANNED -> IdeaStatus.STARTED
        IdeaStatus.STARTED -> IdeaStatus.DONE
        IdeaStatus.DONE -> IdeaStatus.PARKED
        IdeaStatus.PARKED -> IdeaStatus.IDEA
    }

    fun isComplete(status: IdeaStatus): Boolean = status == IdeaStatus.DONE

    // ---------- Done archive (settings spec §4) ----------

    /**
     * Done is an archive, not a deletion and not just another shelf status:
     * a completed idea leaves the active list, board and search, and lives
     * in the one Done archive (reached from Ideas settings and from the
     * Ideas interface — same data, two doors). Content, attachments,
     * metadata and creation date are untouched; the completion date and the
     * status it came from are recorded so restoring returns it exactly.
     */
    fun isArchived(idea: IdeaLike): Boolean = isComplete(idea.status)

    fun active(ideas: List<IdeaLike>): List<IdeaLike> = ideas.filterNot { isArchived(it) }

    /** The archive, most recently completed first; undated completions last. */
    fun archived(ideas: List<IdeaLike>): List<IdeaLike> =
        ideas.filter { isArchived(it) }
            .sortedWith(
                compareByDescending<IdeaLike> { it.completedAt ?: Long.MIN_VALUE }
                    .thenByDescending { it.updatedAt }
            )

    /** Search inside the archive: title, body and tags, as on the shelf. */
    fun searchArchive(
        ideas: List<IdeaLike>,
        query: String,
        mentionLabel: (EntityRef) -> String? = { null }
    ): List<IdeaLike> {
        val all = archived(ideas)
        if (query.isBlank()) return all
        return all.filter { matches(it, Filter(query = query), mentionLabel) }
    }

    /**
     * The idea as it is stored after moving to Done at [nowMillis]. Moving
     * an already-archived idea keeps its original completion date.
     */
    fun movedToDone(idea: IdeaLike, nowMillis: Long): IdeaLike =
        if (isArchived(idea)) {
            idea
        } else {
            idea.copy(
                status = IdeaStatus.DONE,
                completedAt = nowMillis,
                statusBeforeDone = idea.status.name,
                updatedAt = nowMillis
            )
        }

    /** The idea restored to active life, back at the status it left from. */
    fun restored(idea: IdeaLike, nowMillis: Long): IdeaLike {
        if (!isArchived(idea)) return idea
        val back = IdeaStatus.entries.firstOrNull {
            it.name == idea.statusBeforeDone && it != IdeaStatus.DONE
        } ?: IdeaStatus.IDEA
        return idea.copy(
            status = back,
            completedAt = null,
            statusBeforeDone = "",
            updatedAt = nowMillis
        )
    }

    // ---------- search & filtering ----------

    /**
     * One filter shape for the shelf, search and board. Empty sets mean "no restriction".
     * [groupScope] null means every group; otherwise the idea's group must be in the set
     * (the caller expands a group to itself + subgroups via DocumentGroups.scopeIds).
     * [tag] matches one whole tag, case-insensitively, never a substring of another tag.
     */
    data class Filter(
        val query: String = "",
        val statuses: Set<IdeaStatus> = emptySet(),
        val priorities: Set<Priority> = emptySet(),
        val kinds: Set<IdeaKind> = emptySet(),
        val tag: String = "",
        val groupScope: Set<Long>? = null
    ) {
        val isActive: Boolean
            get() = query.isNotBlank() || statuses.isNotEmpty() || priorities.isNotEmpty() ||
                kinds.isNotEmpty() || tag.isNotBlank()
    }

    fun matches(
        idea: IdeaLike,
        filter: Filter,
        mentionLabel: (EntityRef) -> String? = { null }
    ): Boolean {
        if (filter.groupScope != null && idea.groupId !in filter.groupScope) return false
        if (filter.statuses.isNotEmpty() && idea.status !in filter.statuses) return false
        if (filter.priorities.isNotEmpty() && idea.priority !in filter.priorities) return false
        if (filter.kinds.isNotEmpty() && idea.kind !in filter.kinds) return false
        if (filter.tag.isNotBlank()) {
            val wanted = filter.tag.trim().removePrefix("#")
            val has = Tags.parse(idea.tags).any { it.equals(wanted, ignoreCase = true) }
            if (!has) return false
        }
        val query = filter.query.trim()
        if (query.isNotEmpty()) {
            val inTitle = idea.title.contains(query, ignoreCase = true)
            // Mentions search as their live @Title text, never the raw
            // [[ref:…]] token (which would match stable ids, not words).
            val inBody = Mentions.plainText(idea.body, mentionLabel)
                .contains(query, ignoreCase = true)
            val inTags = Tags.parse(idea.tags).any { it.contains(query, ignoreCase = true) }
            if (!inTitle && !inBody && !inTags) return false
        }
        return true
    }

    fun applyFilter(
        ideas: List<IdeaLike>,
        filter: Filter,
        mentionLabel: (EntityRef) -> String? = { null }
    ): List<IdeaLike> = ideas.filter { matches(it, filter, mentionLabel) }

    /** Every tag in use, most-used first then alphabetical — the filter chips' source. */
    fun tagCounts(ideas: List<IdeaLike>): List<Pair<String, Int>> {
        val counts = linkedMapOf<String, Int>()
        val display = linkedMapOf<String, String>()
        ideas.forEach { idea ->
            Tags.parse(idea.tags).forEach { tag ->
                val key = tag.lowercase()
                counts[key] = (counts[key] ?: 0) + 1
                if (key !in display) display[key] = tag
            }
        }
        return counts.entries
            .map { (key, count) -> display.getValue(key) to count }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase() })
    }

    /**
     * Board columns in workflow order for the active statuses; every one is
     * a column even when empty. DONE has no column: completed ideas live in
     * the Done archive (spec §4), not on the active board.
     */
    fun board(ideas: List<IdeaLike>): List<Pair<IdeaStatus, List<IdeaLike>>> =
        IdeaStatus.entries
            .filter { it != IdeaStatus.DONE }
            .map { status -> status to ideas.filter { it.status == status } }

    // ---------- reminders ----------

    /** What the scheduler should do with an idea's reminder right now. */
    sealed interface ReminderDecision {
        /** Enqueue (or replace) the one-shot work for this moment. */
        data class Schedule(val atMillis: Long) : ReminderDecision

        /** No work should exist for this idea: cancel any pending one-shot. */
        data object Cancel : ReminderDecision
    }

    /**
     * The one reminder rule, shared by edit, complete, delete, restore and the sweep:
     * a reminder exists only while it is set, not yet fired, and the idea is not done.
     * A past-but-unfired reminder still schedules (delay clamps to now) so a phone that
     * was off delivers late instead of never.
     */
    fun reminderDecision(idea: IdeaLike): ReminderDecision {
        val at = idea.reminderAt ?: return ReminderDecision.Cancel
        if (idea.reminderFired) return ReminderDecision.Cancel
        if (isComplete(idea.status)) return ReminderDecision.Cancel
        return ReminderDecision.Schedule(at)
    }

    /** Ideas whose reminder is due in [fromMillis, toMillis] — the sweep's candidate set. */
    fun dueReminders(ideas: List<IdeaLike>, fromMillis: Long, toMillis: Long): List<IdeaLike> =
        ideas.filter { idea ->
            val at = idea.reminderAt
            at != null && !idea.reminderFired && !isComplete(idea.status) &&
                at in fromMillis..toMillis
        }

    /**
     * Setting a reminder always re-arms it (fired resets), even to the same moment;
     * clearing it cancels. Returns the new (reminderAt, reminderFired) pair to store.
     */
    fun reminderAfterEdit(atMillis: Long?): Pair<Long?, Boolean> = atMillis to false

    // ---------- conversion ----------

    /** How an idea becomes a note: an explicit copy, or a move that removes the idea. */
    enum class ConvertMode { COPY, MOVE }

    /**
     * The note an idea converts into. Copy keeps the idea exactly as it is; move deletes
     * the idea (and cancels its reminder) only after the note exists. Either way the
     * caller creates the note first, so a failure mid-way loses nothing.
     */
    data class NoteConversion(
        val title: String,
        val tags: String,
        val deleteIdeaAfter: Boolean,
        val cancelReminderAfter: Boolean
    )

    fun conversionFor(idea: IdeaLike, mode: ConvertMode): NoteConversion = NoteConversion(
        title = idea.title,
        tags = idea.tags,
        deleteIdeaAfter = mode == ConvertMode.MOVE,
        cancelReminderAfter = mode == ConvertMode.MOVE
    )

    /**
     * Quick-note conversion is idempotent: a quick note already converted to an idea
     * returns that idea's id instead of making a duplicate. [convertedTo] is the stored
     * marker (`idea:<id>`, `task:<id>`, `project:<id>` or null).
     */
    fun convertedIdeaId(convertedTo: String?): Long? =
        convertedTo?.takeIf { it.startsWith("idea:") }
            ?.removePrefix("idea:")?.toLongOrNull()?.takeIf { it > 0L }
}

// ---------- related items (Phase 7 backing) ----------

/** Phase 3 name for the shared kind set; storage wires live in [EntityKind]. */
typealias RelationKind = EntityKind

/** A reference to one entity, by kind + stable identity (Phase 7). */
typealias RelationRef = EntityRef

/** One row of a Related Items list, whichever module it came from. */
data class RelatedItem(
    val ref: RelationRef,
    val title: String,
    val subtitle: String = "",
    val imageUri: String = "",
    /** True when the linked entity cannot be found here (not yet imported/deleted). */
    val unresolved: Boolean = false
)

/** One pickable target in the link picker. */
data class RelationCandidate(
    val ref: RelationRef,
    val title: String,
    val subtitle: String = "",
    val imageUri: String = "",
    val alreadyLinked: Boolean = false
)

/**
 * The single related-items mechanism every module reads through. Phase 3 shipped
 * the interface and UI component; Phase 7 backs it with the shared `relations`
 * table (see core/Relations.kt). No module keeps its own link list.
 */
interface RelatedItemsSource {
    /** True once the relations table backs this source. */
    val linksSupported: Boolean

    suspend fun related(ref: RelationRef): List<RelatedItem>

    /** Live related list: renames and link changes arrive without reopening. */
    fun observeRelated(ref: RelationRef): kotlinx.coroutines.flow.Flow<List<RelatedItem>>

    /** Pickable targets of [kind] matching [query], linked ones marked. */
    suspend fun candidates(
        from: RelationRef,
        kind: RelationKind,
        query: String
    ): List<RelationCandidate>

    /** Stores the link unless refused; returns the refusal, or null on success. */
    suspend fun link(from: RelationRef, to: RelationRef): Relations.Refusal?

    suspend fun unlink(from: RelationRef, to: RelationRef)
}
