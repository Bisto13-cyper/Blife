package com.blife_os.bisto.data.relation

import androidx.room.withTransaction
import com.blife_os.bisto.core.EntityKind
import com.blife_os.bisto.core.EntityRef
import com.blife_os.bisto.core.RelatedItem
import com.blife_os.bisto.core.RelatedItemsSource
import com.blife_os.bisto.core.RelationCandidate
import com.blife_os.bisto.core.RelationRecord
import com.blife_os.bisto.core.Relations
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.RelationEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * The Phase 7 backing for Related Items: one relations table, read from both
 * directions, resolved against each module's own table by stable id.
 *
 * Dynamic updates without full scans: the relations Flow is two indexed
 * lookups, and each linked target is observed by its stable id
 * (`observeByStableId`), so renaming a person re-renders exactly the sections
 * linked to that person. References are read-only projections — nothing here
 * writes back into a target module, so there is no update loop to break.
 * A target that cannot be found (not imported yet, module unused) resolves
 * as an explicit unresolved item; it never crashes and is never repointed.
 */
class RelationRepository(private val db: BlifeDatabase) : RelatedItemsSource {

    override val linksSupported: Boolean = true

    private fun RelationEntity.toRecord(): RelationRecord = RelationRecord(
        source = EntityRef(
            EntityKind.fromWire(sourceKind) ?: EntityKind.NOTE, sourceStableId
        ),
        target = EntityRef(
            EntityKind.fromWire(targetKind) ?: EntityKind.NOTE, targetStableId
        ),
        type = relationType,
        createdAt = createdAt
    )

    override suspend fun related(ref: EntityRef): List<RelatedItem> {
        val records = db.relationDao().forEntity(ref.kind.wire, ref.stableId)
            .map { it.toRecord() }
        return Relations.otherEnds(ref, records).map { other -> resolve(other) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeRelated(ref: EntityRef): Flow<List<RelatedItem>> =
        db.relationDao().observeFor(ref.kind.wire, ref.stableId)
            .map { rows -> Relations.otherEnds(ref, rows.map { it.toRecord() }) }
            .flatMapLatest { others ->
                if (others.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(others.map { other -> observeResolved(other) }) { it.toList() }
                }
            }

    /** One target's current label/image, live by stable id. */
    private fun observeResolved(ref: EntityRef): Flow<RelatedItem> = when (ref.kind) {
        EntityKind.NOTE -> db.noteDao().observeByStableId(ref.stableId).map { note ->
            if (note == null) unresolved(ref) else RelatedItem(
                ref, note.title.ifBlank { UNTITLED }, "Note", note.coverUri.orEmpty()
            )
        }
        EntityKind.IDEA -> db.ideaDao().observeByStableId(ref.stableId).map { idea ->
            if (idea == null) unresolved(ref) else RelatedItem(
                ref, idea.title.ifBlank { UNTITLED }, "Idea", idea.coverUri.orEmpty()
            )
        }
        EntityKind.SHEET -> db.sheetDao().observeByStableId(ref.stableId).map { sheet ->
            if (sheet == null) unresolved(ref) else RelatedItem(
                ref, sheet.title.ifBlank { UNTITLED }, "Sheet", sheet.coverUri.orEmpty()
            )
        }
        EntityKind.PERSON -> db.personDao().observeByStableId(ref.stableId).map { person ->
            if (person == null) unresolved(ref) else RelatedItem(
                ref, person.name.ifBlank { UNTITLED },
                person.tag.ifBlank { "Person" }, person.photoUri.orEmpty()
            )
        }
        EntityKind.PROJECT -> db.projectDao().observeByStableId(ref.stableId)
            .map { project ->
                if (project == null) unresolved(ref) else RelatedItem(
                    ref, project.name.ifBlank { UNTITLED }, "Project",
                    project.coverUri.orEmpty()
                )
            }
        EntityKind.SHEET_ROW -> db.sheetRowDao().observeByStableId(ref.stableId).map { row ->
            if (row == null) unresolved(ref) else RelatedItem(
                ref, "Row ${row.position + 1}", "Sheet row"
            )
        }
        EntityKind.NOTE_PAGE -> db.notePageDao().observeByStableId(ref.stableId).map { page ->
            if (page == null) unresolved(ref) else RelatedItem(
                ref, "Page ${page.position + 1}", "Note page"
            )
        }
        EntityKind.SHEET_MODEL -> db.sheetModelDao().observeByStableId(ref.stableId).map { model ->
            if (model == null) unresolved(ref) else RelatedItem(
                ref, model.name.ifBlank { UNTITLED }, "Sheet model"
            )
        }
        EntityKind.ROADMAP -> db.roadmapDao().observeByStableId(ref.stableId)
            .map { roadmap ->
                if (roadmap == null) unresolved(ref) else RelatedItem(
                    ref, roadmap.name.ifBlank { UNTITLED }, "Roadmap",
                    roadmap.coverUri.orEmpty()
                )
            }
        // Themes live in preferences, not relations: a theme ref here
        // (never offered by the picker) resolves honestly unresolved.
        EntityKind.TASK, EntityKind.THEME -> flowOf(unresolved(ref))
    }

    private fun unresolved(ref: EntityRef): RelatedItem = RelatedItem(
        ref = ref,
        title = ref.stableId.take(8) + "…",
        subtitle = ref.kind.wire,
        unresolved = true
    )

    /** Current label/image for one entity, or null when it is not here. */
    suspend fun resolve(ref: EntityRef): RelatedItem = when (ref.kind) {
        EntityKind.NOTE -> db.noteDao().byStableId(ref.stableId)?.let {
            RelatedItem(ref, it.title.ifBlank { UNTITLED }, "Note", it.coverUri.orEmpty())
        }
        EntityKind.IDEA -> db.ideaDao().byStableId(ref.stableId)?.let {
            RelatedItem(ref, it.title.ifBlank { UNTITLED }, "Idea", it.coverUri.orEmpty())
        }
        EntityKind.SHEET -> db.sheetDao().byStableId(ref.stableId)?.let {
            RelatedItem(ref, it.title.ifBlank { UNTITLED }, "Sheet", it.coverUri.orEmpty())
        }
        EntityKind.PERSON -> db.personDao().byStableId(ref.stableId)?.let {
            RelatedItem(
                ref, it.name.ifBlank { UNTITLED }, it.tag.ifBlank { "Person" },
                it.photoUri.orEmpty()
            )
        }
        EntityKind.PROJECT -> db.projectDao().byStableId(ref.stableId)?.let {
            RelatedItem(ref, it.name.ifBlank { UNTITLED }, "Project", it.coverUri.orEmpty())
        }
        EntityKind.SHEET_ROW -> db.sheetRowDao().byStableId(ref.stableId)?.let {
            RelatedItem(ref, "Row ${it.position + 1}", "Sheet row")
        }
        EntityKind.NOTE_PAGE -> db.notePageDao().byStableId(ref.stableId)?.let {
            RelatedItem(ref, "Page ${it.position + 1}", "Note page")
        }
        EntityKind.SHEET_MODEL -> db.sheetModelDao().byStableId(ref.stableId)?.let {
            RelatedItem(ref, it.name.ifBlank { UNTITLED }, "Sheet model")
        }
        EntityKind.ROADMAP -> db.roadmapDao().byStableId(ref.stableId)?.let {
            RelatedItem(
                ref, it.name.ifBlank { UNTITLED }, "Roadmap",
                it.coverUri.orEmpty()
            )
        }
        EntityKind.TASK, EntityKind.THEME -> null
    } ?: unresolved(ref)

    override suspend fun candidates(
        from: EntityRef,
        kind: EntityKind,
        query: String
    ): List<RelationCandidate> {
        val linked = Relations.otherEnds(
            from,
            db.relationDao().forEntity(from.kind.wire, from.stableId).map { it.toRecord() }
        ).toSet()
        val needle = query.trim()
        fun matches(title: String): Boolean =
            needle.isEmpty() || title.contains(needle, ignoreCase = true)
        val all: List<RelationCandidate> = when (kind) {
            EntityKind.NOTE -> db.noteDao().listAll().map {
                RelationCandidate(
                    EntityRef(kind, it.stableId), it.title.ifBlank { UNTITLED },
                    "Note", it.coverUri.orEmpty()
                )
            }
            EntityKind.IDEA -> db.ideaDao().listAll().map {
                RelationCandidate(
                    EntityRef(kind, it.stableId), it.title.ifBlank { UNTITLED },
                    "Idea", it.coverUri.orEmpty()
                )
            }
            EntityKind.SHEET -> db.sheetDao().listAll().map {
                RelationCandidate(
                    EntityRef(kind, it.stableId), it.title.ifBlank { UNTITLED },
                    "Sheet", it.coverUri.orEmpty()
                )
            }
            EntityKind.PERSON -> db.personDao().listAll().map {
                RelationCandidate(
                    EntityRef(kind, it.stableId), it.name.ifBlank { UNTITLED },
                    it.tag.ifBlank { "Person" }, it.photoUri.orEmpty()
                )
            }
            EntityKind.PROJECT -> db.projectDao().listAll().map {
                RelationCandidate(
                    EntityRef(kind, it.stableId), it.name.ifBlank { UNTITLED },
                    "Project", it.coverUri.orEmpty()
                )
            }
            else -> emptyList()
        }
        return all
            .filter { it.ref != from && matches(it.title) }
            .map { it.copy(alreadyLinked = it.ref in linked) }
            .sortedBy { it.title.lowercase() }
    }

    override suspend fun link(from: EntityRef, to: EntityRef): Relations.Refusal? {
        val existing = db.relationDao().forEntity(from.kind.wire, from.stableId)
            .map { it.toRecord() }
        Relations.refusal(from, to, existing)?.let { return it }
        db.relationDao().insert(
            RelationEntity(
                sourceKind = from.kind.wire,
                sourceStableId = from.stableId,
                targetKind = to.kind.wire,
                targetStableId = to.stableId
            )
        )
        return null
    }

    override suspend fun unlink(from: EntityRef, to: EntityRef) {
        db.relationDao().deleteBetween(
            from.kind.wire, from.stableId, to.kind.wire, to.stableId,
            RelationRecord.DEFAULT_TYPE
        )
    }

    /** Import path: store a relation as carried, de-duplicated by the unique index. */
    suspend fun importRelation(record: RelationRecord) {
        if (!record.source.valid || !record.target.valid) return
        if (record.source == record.target) return
        db.withTransaction {
            val existing = db.relationDao()
                .forEntity(record.source.kind.wire, record.source.stableId)
                .map { it.toRecord() }
            if (Relations.refusal(record.source, record.target, existing, record.type) == null) {
                db.relationDao().insert(
                    RelationEntity(
                        sourceKind = record.source.kind.wire,
                        sourceStableId = record.source.stableId,
                        targetKind = record.target.kind.wire,
                        targetStableId = record.target.stableId,
                        relationType = record.type,
                        createdAt = record.createdAt
                            .takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun allRelations(): List<RelationRecord> =
        db.relationDao().listAll().map { it.toRecord() }

    companion object {
        const val UNTITLED = "Untitled"
    }
}
