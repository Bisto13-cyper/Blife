package com.blife_os.bisto.data.repository

import com.blife_os.bisto.core.Mentions
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.relation.MentionRepository
import java.time.LocalDate

enum class SearchKind { TASK, NOTE, QUICK_NOTE, IDEA, PROJECT, ACHIEVEMENT, SHEET, PERSON, ROADMAP, GROUP, SECTION }

data class SearchHit(
    val kind: SearchKind,
    val id: Long,
    val title: String,
    val snippet: String,
    val date: LocalDate? = null,
    /** Owning section (Section Registry id); drives open + slot highlight. */
    val sectionId: String = "",
    /** Direct route for section hits; empty means open by kind + id. */
    val route: String = ""
)

/**
 * One search box across every block that already has rows.
 *
 * Notes and ideas are searched as they read: a mention token
 * (`[[ref:…]]`) matches and snippets as its live `@Title` text, never
 * as the raw token — so searching a referenced item's name finds the
 * documents that mention it, and no snippet ever shows a stable id.
 * The SQL search still runs first (title/body as stored); the mention
 * pass only adds documents whose plain-text form matches.
 */
class SearchRepository(
    private val db: BlifeDatabase,
    themes: () -> List<com.blife_os.bisto.core.NotesTheme> = { emptyList() }
) {

    private val mentions = MentionRepository(db, themes)

    suspend fun search(rawQuery: String, limit: Int = 60): List<SearchHit> {
        val query = rawQuery.trim()
        if (query.length < 2) return emptyList()
        val hits = mutableListOf<SearchHit>()

        db.taskDao().search(query).forEach { task ->
            hits += SearchHit(
                kind = SearchKind.TASK,
                id = task.id,
                title = task.title,
                snippet = task.notes.take(140),
                date = task.date
            )
        }

        // Notes: stored-text hits plus mention-title hits, one row each.
        val noteHits = db.noteDao().search(query).associateBy { it.id }.toMutableMap()
        val allNotes = db.noteDao().listAll()
        val noteLabels = mentions.labelsFor(allNotes.map { it.bodyMarkdown })
        allNotes.forEach { note ->
            if (note.id !in noteHits &&
                Mentions.findAll(note.bodyMarkdown).isNotEmpty() &&
                Mentions.plainText(note.bodyMarkdown) { noteLabels[it.toString()] }
                    .contains(query, ignoreCase = true)
            ) {
                noteHits[note.id] = note
            }
        }
        noteHits.values.forEach { note ->
            hits += SearchHit(
                SearchKind.NOTE, note.id, note.title,
                Mentions.plainText(note.bodyMarkdown) { noteLabels[it.toString()] }
                    .take(140)
            )
        }

        db.quickNoteDao().search(query).forEach { note ->
            hits += SearchHit(
                kind = SearchKind.QUICK_NOTE,
                id = note.id,
                title = note.text.take(60),
                snippet = note.text.take(140)
            )
        }

        val ideaHits = db.ideaDao().search(query).associateBy { it.id }.toMutableMap()
        val allIdeas = db.ideaDao().listAll()
        val ideaLabels = mentions.labelsFor(allIdeas.map { it.notes })
        allIdeas.forEach { idea ->
            if (idea.id !in ideaHits &&
                Mentions.findAll(idea.notes).isNotEmpty() &&
                Mentions.plainText(idea.notes) { ideaLabels[it.toString()] }
                    .contains(query, ignoreCase = true)
            ) {
                ideaHits[idea.id] = idea
            }
        }
        ideaHits.values.forEach { idea ->
            hits += SearchHit(
                SearchKind.IDEA, idea.id, idea.title,
                Mentions.plainText(idea.notes) { ideaLabels[it.toString()] }
                    .take(140)
            )
        }

        db.projectDao().search(query).forEach { project ->
            hits += SearchHit(SearchKind.PROJECT, project.id, project.name, project.description.take(140))
        }
        db.achievementDao().search(query).forEach { achievement ->
            hits += SearchHit(
                kind = SearchKind.ACHIEVEMENT,
                id = achievement.id,
                title = achievement.title,
                snippet = achievement.note.take(140),
                date = achievement.date
            )
        }

        // Sheets, people, roadmaps and groups join global search (G3).
        db.sheetDao().listAll()
            .filter { it.title.contains(query, ignoreCase = true) }
            .forEach { sheet ->
                hits += SearchHit(SearchKind.SHEET, sheet.id, sheet.title, "")
            }
        db.personDao().search(query).forEach { person ->
            hits += SearchHit(
                SearchKind.PERSON, person.id, person.name,
                person.description.take(140)
            )
        }
        db.roadmapDao().listAll()
            .filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.tag.contains(query, ignoreCase = true)
            }
            .forEach { roadmap ->
                hits += SearchHit(SearchKind.ROADMAP, roadmap.id, roadmap.name, roadmap.tag)
            }
        db.documentGroupDao().listAll()
            .filter { it.name.contains(query, ignoreCase = true) }
            .forEach { group ->
                hits += SearchHit(
                    SearchKind.GROUP, group.id, group.name, group.ownerKind
                )
            }

        return hits
            .map { hit ->
                if (hit.sectionId.isNotEmpty()) hit else hit.copy(
                    sectionId = when (hit.kind) {
                        SearchKind.TASK -> "tasks"
                        SearchKind.NOTE, SearchKind.QUICK_NOTE -> "notes"
                        SearchKind.IDEA -> "ideas"
                        SearchKind.PROJECT -> "works"
                        SearchKind.ACHIEVEMENT -> "achievements"
                        SearchKind.SHEET -> "sheets"
                        SearchKind.PERSON -> "people"
                        SearchKind.ROADMAP -> "roadmap"
                        SearchKind.GROUP -> if (hit.snippet == "idea") "ideas" else "notes"
                        SearchKind.SECTION -> ""
                    }
                )
            }
            .sortedWith(compareByDescending<SearchHit> { it.date ?: LocalDate.MIN })
            .take(limit)
    }
}
