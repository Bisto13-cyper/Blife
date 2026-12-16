package com.blife_os.bisto.data.repository

import com.blife_os.bisto.data.BlifeDatabase
import java.time.LocalDate

enum class SearchKind { TASK, NOTE, QUICK_NOTE, IDEA, PROJECT, ACHIEVEMENT }

data class SearchHit(
    val kind: SearchKind,
    val id: Long,
    val title: String,
    val snippet: String,
    val date: LocalDate? = null
)

/** One search box across every block that already has rows. */
class SearchRepository(private val db: BlifeDatabase) {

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
        db.noteDao().search(query).forEach { note ->
            hits += SearchHit(SearchKind.NOTE, note.id, note.title, note.bodyMarkdown.take(140))
        }
        db.quickNoteDao().search(query).forEach { note ->
            hits += SearchHit(
                kind = SearchKind.QUICK_NOTE,
                id = note.id,
                title = note.text.take(60),
                snippet = note.text.take(140)
            )
        }
        db.ideaDao().search(query).forEach { idea ->
            hits += SearchHit(SearchKind.IDEA, idea.id, idea.title, idea.notes.take(140))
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

        return hits
            .sortedWith(compareByDescending<SearchHit> { it.date ?: LocalDate.MIN })
            .take(limit)
    }
}
