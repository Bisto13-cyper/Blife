package com.blife_os.bisto.core

import java.util.UUID

/**
 * Shared identity and relationships (Phase 7, spec §7, PLAN §4).
 *
 * Every linkable entity carries a stable UUID ([StableIds]) beside its internal
 * Long primary key. The Long id stays the database's own business; the stable
 * id is the identity that survives renaming, export, import, backup and
 * transfer, and it is the only thing a relation or a reference cell stores.
 *
 * Relations live in one table and are read from both directions through this
 * file's pure logic. Modules stay independent: a relation is an optional row,
 * never a foreign key, and a target that is missing (deleted elsewhere, not
 * yet imported, module unused) resolves as explicitly unresolved — never a
 * crash and never a guessed replacement.
 */

/** The kinds of thing that can be linked. [wire] is what storage carries. */
enum class EntityKind(val wire: String) {
    NOTE("note"),
    IDEA("idea"),
    SHEET("sheet"),
    SHEET_MODEL("sheet_model"),
    SHEET_ROW("sheet_row"),
    NOTE_PAGE("note_page"),
    PERSON("person"),
    PROJECT("project"),

    /** Reserved for the deferred modules: they join without a schema change. */
    TASK("task"),
    ROADMAP("roadmap"),

    /** A saved Notes theme; its stable id lives in preferences with it. */
    THEME("theme");

    companion object {
        fun fromWire(wire: String): EntityKind? =
            entries.firstOrNull { it.wire == wire || it.name == wire }

        /** Kinds the Related Items picker offers today. */
        val linkable: List<EntityKind> = listOf(NOTE, IDEA, SHEET, PERSON, PROJECT)
    }
}

/** A reference to one entity: kind + stable identity. Never a display name. */
data class EntityRef(val kind: EntityKind, val stableId: String) {
    val valid: Boolean get() = stableId.isNotBlank()
    override fun toString(): String = "${kind.wire}:$stableId"

    companion object {
        fun parse(text: String): EntityRef? {
            val kind = EntityKind.fromWire(text.substringBefore(':', "")) ?: return null
            val id = text.substringAfter(':', "")
            return if (id.isBlank()) null else EntityRef(kind, id)
        }
    }
}

object StableIds {

    fun newId(): String = UUID.randomUUID().toString()

    /** A well-formed UUID, the only shape a stable id is ever minted in. */
    fun isValid(id: String): Boolean =
        runCatching { UUID.fromString(id.trim()) }.isSuccess &&
            id.trim().length == 36

    /**
     * What importing an entity with [incomingId] means here, decided before any
     * write so no import path invents its own rule:
     *
     * - blank/invalid incoming id → [ImportDecision.MintNew]: the row is new
     *   here and gets a fresh identity (nothing was preserved because the file
     *   carried none).
     * - valid id nobody here holds → [ImportDecision.Preserve]: identity is
     *   kept exactly, so relations and references pointing at it resolve.
     * - valid id already held → [ImportDecision.Collision]: the caller must
     *   apply its explicit conflict choice (merge/replace the holder, skip, or
     *   duplicate under a minted id). Silently keeping both rows under one id
     *   is never an outcome — the unique index forbids it and this decision
     *   exists so the user-facing choice happens first.
     */
    enum class ImportDecision { MintNew, Preserve, Collision }

    fun importDecision(incomingId: String, existingIds: Set<String>): ImportDecision = when {
        !isValid(incomingId) -> ImportDecision.MintNew
        incomingId.trim() in existingIds -> ImportDecision.Collision
        else -> ImportDecision.Preserve
    }

    /**
     * The id an imported row actually lands with under each conflict choice.
     * [duplicate] is the explicit "keep both" choice: a fresh id, so the copy
     * is a new entity and old relations keep pointing at the original.
     */
    fun landedId(
        incomingId: String,
        existingIds: Set<String>,
        duplicate: Boolean,
        mint: () -> String = { newId() }
    ): String = when (importDecision(incomingId, existingIds)) {
        ImportDecision.MintNew -> mint()
        ImportDecision.Preserve -> incomingId.trim()
        ImportDecision.Collision -> if (duplicate) mint() else incomingId.trim()
    }

    /** Blank ids in a batch (legacy rows, old backups) each get their own. */
    fun backfill(ids: List<String>, mint: () -> String = { newId() }): List<String> {
        val kept = mutableSetOf<String>()
        return ids.map { id ->
            if (id.isNotBlank() && kept.add(id)) {
                id
            } else {
                // Blank, or a duplicate of an id already kept: mint a distinct one.
                var fresh = mint()
                while (!kept.add(fresh)) fresh = mint()
                fresh
            }
        }
    }
}

/** One stored relation row, as the pure logic sees it. */
data class RelationRecord(
    val source: EntityRef,
    val target: EntityRef,
    val type: String = DEFAULT_TYPE,
    val createdAt: Long = 0L
) {
    companion object {
        const val DEFAULT_TYPE = "related"
    }
}

object Relations {

    /**
     * Why a link was refused, in a form the UI can localise. A duplicate is not
     * an error to shout about — the link already exists, in one direction or
     * the other — but it is never stored twice.
     */
    enum class Refusal { SELF, DUPLICATE, INVALID }

    /** Null when [source]→[target] may be stored against [existing]. */
    fun refusal(
        source: EntityRef,
        target: EntityRef,
        existing: List<RelationRecord>,
        type: String = RelationRecord.DEFAULT_TYPE
    ): Refusal? = when {
        !source.valid || !target.valid -> Refusal.INVALID
        source == target -> Refusal.SELF
        existing.any {
            it.type == type &&
                ((it.source == source && it.target == target) ||
                    (it.source == target && it.target == source))
        } -> Refusal.DUPLICATE
        else -> null
    }

    /**
     * The other ends of every relation touching [ref], from either direction,
     * de-duplicated. This is the whole bidirectional-discovery rule; the data
     * layer only has to fetch rows where [ref] is source or target (both
     * indexed) and resolve each returned ref to its current label.
     */
    fun otherEnds(ref: EntityRef, relations: List<RelationRecord>): List<EntityRef> =
        relations.flatMap { relation ->
            when (ref) {
                relation.source -> listOf(relation.target)
                relation.target -> listOf(relation.source)
                else -> emptyList()
            }
        }.distinct()

    /** Relations that survive deleting [deleted]: none touching it (owner default). */
    fun afterDelete(
        deleted: EntityRef,
        relations: List<RelationRecord>
    ): List<RelationRecord> = relations.filter {
        it.source != deleted && it.target != deleted
    }
}

/**
 * Live Reference vs Snapshot (spec §7.4) — two explicit modes, never silently
 * converted. A live reference stores only the target identity (plus a cached
 * last-known label for the unresolved case) and displays the source's current
 * fields. A snapshot stores a deliberate point-in-time copy of the label/image
 * with [snapshotAt] provenance and never changes when the source does.
 */
enum class ReferenceMode(val wire: String) {
    LIVE("live"), SNAPSHOT("snapshot");

    companion object {
        /** Anything unrecognised (older files) reads as live: that is what refs were. */
        fun fromWire(wire: String): ReferenceMode =
            entries.firstOrNull { it.wire == wire || it.name == wire } ?: LIVE
    }
}

data class ReferenceValue(
    val target: EntityRef,
    val mode: ReferenceMode = ReferenceMode.LIVE,
    /** Live: last-known label cache. Snapshot: the copied label itself. */
    val label: String = "",
    /** Live: last-known image cache. Snapshot: the copied image reference. */
    val imageUri: String = "",
    /** When a snapshot was taken; 0 for live references. */
    val snapshotAt: Long = 0L
) {
    /** What to show, given the source's current fields (null = missing source). */
    fun resolve(currentLabel: String?, currentImageUri: String? = null): ResolvedReference =
        when (mode) {
            ReferenceMode.SNAPSHOT -> ResolvedReference(
                label = label,
                imageUri = imageUri,
                mode = mode,
                unresolved = false,
                snapshotAt = snapshotAt
            )
            ReferenceMode.LIVE -> if (currentLabel == null) {
                ResolvedReference(
                    label = label.ifBlank { target.stableId },
                    imageUri = imageUri,
                    mode = mode,
                    unresolved = true,
                    snapshotAt = 0L
                )
            } else {
                ResolvedReference(
                    label = currentLabel,
                    imageUri = currentImageUri.orEmpty(),
                    mode = mode,
                    unresolved = false,
                    snapshotAt = 0L
                )
            }
        }

    /** Explicit conversion to a snapshot of the source as it is right now. */
    fun snapshotOf(currentLabel: String, currentImageUri: String, at: Long): ReferenceValue =
        copy(
            mode = ReferenceMode.SNAPSHOT,
            label = currentLabel,
            imageUri = currentImageUri,
            snapshotAt = at
        )

    /** Explicit conversion back to live; the label stays only as the cache. */
    fun asLive(): ReferenceValue = copy(mode = ReferenceMode.LIVE, snapshotAt = 0L)
}

data class ResolvedReference(
    val label: String,
    val imageUri: String,
    val mode: ReferenceMode,
    /** True only for a live reference whose source cannot be found. */
    val unresolved: Boolean,
    val snapshotAt: Long
)
