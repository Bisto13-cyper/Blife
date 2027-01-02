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
 * Roadmaps resolve by their stableId column (schema v37); saved themes
 * by the stable id stored with the theme in preferences, read through
 * [themes] fresh on every call so a rename or delete is seen at once.
 */
class MentionRepository(
    private val db: BlifeDatabase,
    /** Saved themes live in preferences, not a table; read fresh per call. */
    private val themes: () -> List<com.blife_os.bisto.core.NotesTheme> = { emptyList() }
) : MentionResolver {

    /**
     * Live titles for every mention in [texts], keyed by `kind:stableId`
     * (null = known unavailable). Export, PDF, share and search resolve
     * through this so a raw `[[ref:…]]` token never reaches a file, a
     * snippet or a query match.
     */
    suspend fun labelsFor(texts: List<String>): Map<String, String?> {
        val refs = texts.flatMap { Mentions.findAll(it).map { token -> token.ref } }
            .distinct()
        if (refs.isEmpty()) return emptyMap()
        return refs.associate { ref -> ref.toString() to titleOf(ref) }
    }

    /**
     * The target's current title only, or null when it cannot be found.
     * Kept apart from [resolve] so preview bodies can label nested
     * mentions without recursing into their previews (A mentions B
     * mentions A must terminate).
     */
    suspend fun titleOf(ref: EntityRef): String? = when (ref.kind) {
        EntityKind.NOTE -> db.noteDao().byStableId(ref.stableId)
            ?.title?.ifBlank { UNTITLED }
        EntityKind.IDEA -> db.ideaDao().byStableId(ref.stableId)
            ?.title?.ifBlank { UNTITLED }
        EntityKind.SHEET -> db.sheetDao().byStableId(ref.stableId)
            ?.title?.ifBlank { UNTITLED }
        EntityKind.PERSON -> db.personDao().byStableId(ref.stableId)
            ?.name?.ifBlank { UNTITLED }
        EntityKind.PROJECT -> db.projectDao().byStableId(ref.stableId)
            ?.name?.ifBlank { UNTITLED }
        EntityKind.ROADMAP -> db.roadmapDao().byStableId(ref.stableId)
            ?.name?.ifBlank { UNTITLED }
        EntityKind.THEME -> themeOf(ref.stableId)?.name
        else -> null
    }

    private fun themeOf(stableId: String) =
        themes().firstOrNull { it.stableId == stableId && stableId.isNotBlank() }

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
            EntityKind.ROADMAP -> db.roadmapDao().listAll()
                .filter { it.stableId.isNotBlank() }
                .map {
                    MentionCandidate(
                        EntityRef(kind, it.stableId),
                        it.name.ifBlank { UNTITLED },
                        subtitle = it.tag,
                        imageUri = it.coverUri.orEmpty()
                    )
                }
            EntityKind.THEME -> themes()
                .filter { it.stableId.isNotBlank() }
                .map {
                    MentionCandidate(
                        EntityRef(kind, it.stableId), it.name,
                        subtitle = it.category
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
                body = plainBody(it.bodyMarkdown),
                imageUri = it.coverUri.orEmpty()
            )
        }
        EntityKind.IDEA -> db.ideaDao().byStableId(ref.stableId)?.let {
            MentionPreview(
                ref = ref,
                title = it.title.ifBlank { UNTITLED },
                body = plainBody(it.notes),
                imageUri = it.coverUri.orEmpty()
            )
        }
        EntityKind.SHEET -> db.sheetDao().byStableId(ref.stableId)?.let {
            MentionPreview(
                ref = ref,
                title = it.title.ifBlank { UNTITLED },
                body = plainBody(it.note),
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
        EntityKind.ROADMAP -> db.roadmapDao().byStableId(ref.stableId)?.let {
            MentionPreview(
                ref = ref,
                title = it.name.ifBlank { UNTITLED },
                subtitle = it.tag,
                body = plainBody(it.note),
                imageUri = it.coverUri.orEmpty()
            )
        }
        EntityKind.THEME -> themeOf(ref.stableId)?.let { theme ->
            MentionPreview(
                ref = ref,
                title = theme.name,
                subtitle = theme.category,
                // The colours themselves, in paint order; the preview
                // draws them as swatches with their hex values.
                colors = listOfNotNull(
                    theme.look.background,
                    theme.look.marginColor,
                    theme.externalColor,
                    theme.topToolbarColor,
                    theme.toolbarColor,
                    com.blife_os.bisto.core.BlifeColor
                        .normalize(theme.look.ink)
                ).distinct()
            )
        }
        else -> null
    } ?: MentionPreview.unavailable(ref)

    /** A preview body with nested mentions as @Title, resolved one level. */
    private suspend fun plainBody(text: String): String {
        if (Mentions.findAll(text).isEmpty()) return text
        val labels = labelsFor(listOf(text))
        return Mentions.plainText(text) { ref -> labels[ref.toString()] }
    }

    private companion object {
        const val UNTITLED = "Untitled"
    }
}
