package com.blife_os.bisto.data.relation

import com.blife_os.bisto.core.EntityKind
import com.blife_os.bisto.core.EntityRef
import com.blife_os.bisto.core.MentionCandidate
import com.blife_os.bisto.core.MentionPreview
import com.blife_os.bisto.core.MentionResolver
import com.blife_os.bisto.core.Mentions
import com.blife_os.bisto.data.BlifeDatabase

/**
 * The data side of @-mentions: search and preview over the same tables and
 * stable ids Related Items uses. Read-only projections — a mention never
 * writes into the target module, and a missing target resolves as an
 * explicit unavailable preview, never a crash or a guessed replacement.
 *
 * Roadmaps and saved themes are not offered: neither has a stable identity
 * to reference (see core/Mentions.kt), so the menu omits them honestly
 * instead of storing a name a rename would break.
 */
class MentionRepository(private val db: BlifeDatabase) : MentionResolver {

    override suspend fun search(kind: EntityKind, query: String): List<MentionCandidate> {
        if (!Mentions.isMentionable(kind)) return emptyList()
        val needle = query.trim()
        fun matches(title: String): Boolean =
            needle.isEmpty() || title.contains(needle, ignoreCase = true)
        val all: List<MentionCandidate> = when (kind) {
            EntityKind.NOTE -> db.noteDao().listAll().map {
                MentionCandidate(
                    EntityRef(kind, it.stableId), it.title.ifBlank { UNTITLED },
                    imageUri = it.coverUri.orEmpty()
                )
            }
            EntityKind.IDEA -> db.ideaDao().listAll().map {
                MentionCandidate(
                    EntityRef(kind, it.stableId), it.title.ifBlank { UNTITLED },
                    imageUri = it.coverUri.orEmpty()
                )
            }
            EntityKind.SHEET -> db.sheetDao().listAll().map {
                MentionCandidate(
                    EntityRef(kind, it.stableId), it.title.ifBlank { UNTITLED },
                    imageUri = it.coverUri.orEmpty()
                )
            }
            EntityKind.PERSON -> db.personDao().listAll().map {
                MentionCandidate(
                    EntityRef(kind, it.stableId), it.name.ifBlank { UNTITLED },
                    subtitle = it.tag, imageUri = it.photoUri.orEmpty()
                )
            }
            EntityKind.PROJECT -> db.projectDao().listAll().map {
                MentionCandidate(
                    EntityRef(kind, it.stableId), it.name.ifBlank { UNTITLED },
                    imageUri = it.coverUri.orEmpty()
                )
            }
            else -> emptyList()
        }
        return all.filter { matches(it.title) }
            .sortedBy { it.title.lowercase() }
    }

    override suspend fun resolve(ref: EntityRef): MentionPreview = when (ref.kind) {
        EntityKind.NOTE -> db.noteDao().byStableId(ref.stableId)?.let {
            MentionPreview(
                ref = ref,
                title = it.title.ifBlank { UNTITLED },
                body = Mentions.plainText(it.bodyMarkdown),
                imageUri = it.coverUri.orEmpty()
            )
        }
        EntityKind.IDEA -> db.ideaDao().byStableId(ref.stableId)?.let {
            MentionPreview(
                ref = ref,
                title = it.title.ifBlank { UNTITLED },
                body = Mentions.plainText(it.notes),
                imageUri = it.coverUri.orEmpty()
            )
        }
        EntityKind.SHEET -> db.sheetDao().byStableId(ref.stableId)?.let {
            MentionPreview(
                ref = ref,
                title = it.title.ifBlank { UNTITLED },
                body = Mentions.plainText(it.note),
                imageUri = it.coverUri.orEmpty()
            )
        }
        EntityKind.PERSON -> db.personDao().byStableId(ref.stableId)?.let {
            MentionPreview(
                ref = ref,
                title = it.name.ifBlank { UNTITLED },
                subtitle = it.tag,
                body = listOf(it.description, it.note)
                    .filter { part -> part.isNotBlank() }
                    .joinToString("\n\n"),
                imageUri = it.photoUri.orEmpty()
            )
        }
        EntityKind.PROJECT -> db.projectDao().byStableId(ref.stableId)?.let {
            MentionPreview(
                ref = ref,
                title = it.name.ifBlank { UNTITLED },
                body = it.description,
                imageUri = it.coverUri.orEmpty()
            )
        }
        else -> null
    } ?: MentionPreview.unavailable(ref)

    private companion object {
        const val UNTITLED = "Untitled"
    }
}
