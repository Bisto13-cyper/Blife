package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.JsonValue
import com.blife_os.bisto.core.MiniJson
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.AchievementEntity
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.data.entity.QuickNoteEntity
import com.blife_os.bisto.data.entity.TaskEntity
import com.blife_os.bisto.data.entity.TimeEntryEntity
import java.time.LocalDate

/**
 * Export and import. JSON is the format that survives a round trip; the Markdown export is for
 * reading and keeping, and is deliberately not importable (it would lose ids and times).
 */
class BackupRepository(private val db: BlifeDatabase) {

    suspend fun exportJson(): String = db.withTransaction {
        val tasks = db.taskDao().listAll()
        val projects = db.projectDao().listAll()
        val notes = db.noteDao().listAll()
        val quickNotes = db.quickNoteDao().listAll()
        val achievements = db.achievementDao().listAll()
        val timeEntries = db.timeEntryDao().listAll()

        MiniJson.write(
            MiniJson.obj(
                "app" to MiniJson.str("Blife"),
                "version" to MiniJson.num(1),
                "tasks" to MiniJson.arr(tasks.map { task ->
                    MiniJson.obj(
                        "title" to MiniJson.str(task.title),
                        "notes" to MiniJson.str(task.notes),
                        "date" to MiniJson.str(task.date.toString()),
                        "priority" to MiniJson.str(task.priority.name),
                        "status" to MiniJson.str(task.status.name),
                        "kind" to MiniJson.str(task.kind.name),
                        "rolloverCount" to MiniJson.num(task.rolloverCount),
                        "pinned" to MiniJson.bool(task.pinned)
                    )
                }),
                "projects" to MiniJson.arr(projects.map { project ->
                    MiniJson.obj(
                        "name" to MiniJson.str(project.name),
                        "description" to MiniJson.str(project.description),
                        "status" to MiniJson.str(project.status.name)
                    )
                }),
                "notes" to MiniJson.arr(notes.map { note ->
                    MiniJson.obj(
                        "title" to MiniJson.str(note.title),
                        "body" to MiniJson.str(note.bodyMarkdown)
                    )
                }),
                "quickNotes" to MiniJson.arr(quickNotes.map { note ->
                    MiniJson.obj("text" to MiniJson.str(note.text), "createdAt" to MiniJson.num(note.createdAt))
                }),
                "achievements" to MiniJson.arr(achievements.map { achievement ->
                    MiniJson.obj(
                        "title" to MiniJson.str(achievement.title),
                        "note" to MiniJson.str(achievement.note),
                        "date" to MiniJson.str(achievement.date.toString())
                    )
                }),
                "timeEntries" to MiniJson.arr(timeEntries.map { entry ->
                    MiniJson.obj(
                        "label" to MiniJson.str(entry.label),
                        "startedAt" to MiniJson.num(entry.startedAt),
                        "endedAt" to MiniJson.num(entry.endedAt ?: entry.startedAt),
                        "date" to MiniJson.str(entry.date.toString())
                    )
                })
            )
        )
    }

    suspend fun exportMarkdown(): String = db.withTransaction {
        val builder = StringBuilder()
        builder.append("# Blife backup\n\n")
        builder.append("Tasks\n\n")
        db.taskDao().listAll().forEach { task ->
            builder.append("- [${if (task.status == TaskStatus.DONE) "x" else " "}] ")
                .append(task.title)
                .append(" · ").append(task.date)
                .append(" · ").append(task.priority.name.lowercase())
                .append('\n')
            if (task.notes.isNotBlank()) builder.append("  > ").append(task.notes.replace("\n", " ")).append('\n')
        }
        builder.append("\nProjects\n\n")
        val notes = db.noteDao().listAll()
        db.projectDao().listAll().forEach { project ->
            builder.append("## ").append(project.name).append('\n')
            if (project.description.isNotBlank()) builder.append(project.description).append('\n')
            builder.append("Status: ").append(project.status.name.lowercase()).append("\n\n")
            notes.filter { it.projectId == project.id }.forEach { note ->
                builder.append("### ").append(note.title).append('\n')
                builder.append(note.bodyMarkdown).append("\n\n")
            }
        }
        builder.append("\nAchievements\n\n")
        db.achievementDao().listAll().forEach { achievement ->
            builder.append("- ").append(achievement.date).append(" · ").append(achievement.title)
            if (achievement.note.isNotBlank()) builder.append(" — ").append(achievement.note.replace("\n", " "))
            builder.append('\n')
        }
        builder.toString()
    }

    /** Import restores the rows a JSON export describes. Ids are new; nothing is overwritten. */
    suspend fun importJson(text: String): Int = db.withTransaction {
        val root = MiniJson.parse(text) as? JsonValue.Obj ?: error("not a Blife backup")
        var imported = 0

        fun objects(key: String): List<JsonValue.Obj> =
            (root.values[key] as? JsonValue.Arr)?.values?.filterIsInstance<JsonValue.Obj>() ?: emptyList()

        fun stringOf(obj: JsonValue.Obj, key: String): String =
            (obj.values[key] as? JsonValue.Str)?.value ?: ""

        fun longOf(obj: JsonValue.Obj, key: String): Long =
            (obj.values[key] as? JsonValue.Num)?.value?.toLong() ?: 0L

        objects("tasks").forEach { obj ->
            val title = stringOf(obj, "title")
            if (title.isNotBlank()) {
                db.taskDao().insert(
                    TaskEntity(
                        title = title,
                        notes = stringOf(obj, "notes"),
                        date = runCatching { LocalDate.parse(stringOf(obj, "date")) }.getOrDefault(LocalDate.now()),
                        priority = runCatching { Priority.valueOf(stringOf(obj, "priority")) }.getOrDefault(Priority.NORMAL),
                        status = runCatching { TaskStatus.valueOf(stringOf(obj, "status")) }.getOrDefault(TaskStatus.TODO),
                        kind = runCatching { TaskKind.valueOf(stringOf(obj, "kind")) }.getOrDefault(TaskKind.TASK),
                        rolloverCount = longOf(obj, "rolloverCount").toInt(),
                        pinned = (obj.values["pinned"] as? JsonValue.Bool)?.value ?: false
                    )
                )
                imported++
            }
        }

        objects("projects").forEach { obj ->
            val name = stringOf(obj, "name")
            if (name.isNotBlank()) {
                db.projectDao().insert(
                    ProjectEntity(name = name, description = stringOf(obj, "description"))
                )
                imported++
            }
        }

        objects("notes").forEach { obj ->
            val title = stringOf(obj, "title")
            if (title.isNotBlank()) {
                db.noteDao().insert(NoteEntity(title = title, bodyMarkdown = stringOf(obj, "body")))
                imported++
            }
        }

        objects("quickNotes").forEach { obj ->
            val textValue = stringOf(obj, "text")
            if (textValue.isNotBlank()) {
                db.quickNoteDao().insert(
                    QuickNoteEntity(text = textValue, createdAt = longOf(obj, "createdAt"))
                )
                imported++
            }
        }

        objects("achievements").forEach { obj ->
            val title = stringOf(obj, "title")
            if (title.isNotBlank()) {
                db.achievementDao().insert(
                    AchievementEntity(
                        title = title,
                        note = stringOf(obj, "note"),
                        date = runCatching { LocalDate.parse(stringOf(obj, "date")) }.getOrDefault(LocalDate.now())
                    )
                )
                imported++
            }
        }

        objects("timeEntries").forEach { obj ->
            val startedAt = longOf(obj, "startedAt")
            if (startedAt > 0) {
                db.timeEntryDao().insert(
                    TimeEntryEntity(
                        label = stringOf(obj, "label"),
                        startedAt = startedAt,
                        endedAt = longOf(obj, "endedAt").takeIf { it > 0 },
                        date = runCatching { LocalDate.parse(stringOf(obj, "date")) }.getOrDefault(LocalDate.now())
                    )
                )
                imported++
            }
        }

        imported
    }
}
