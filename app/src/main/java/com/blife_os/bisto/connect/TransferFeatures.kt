package com.blife_os.bisto.connect

import android.content.Context
import com.blife_os.bisto.core.Blr
import com.blife_os.bisto.core.ConflictPolicy
import com.blife_os.bisto.core.ImportOutcome
import com.blife_os.bisto.core.TransferCatalog
import com.blife_os.bisto.core.TransferCheck
import com.blife_os.bisto.core.TransferEstimate
import com.blife_os.bisto.core.TransferFeature
import com.blife_os.bisto.core.TransferPackage
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.repository.RoadmapRepository
import com.blife_os.bisto.ui.notes.NoteImages
import java.util.zip.CRC32

/**
 * The four things this version can actually send: notes, ideas, persons and roadmaps.
 *
 * Each one registers with the engine and knows only its own data. Nothing is merged silently: an
 * item that already exists here is skipped and counted, and anything that would overwrite goes
 * through the policy the user chose.
 */
class TransferFeatures(
    private val context: Context,
    private val db: BlifeDatabase
) {
    private val roadmaps = RoadmapRepository(db)

    fun registerAll() {
        TransferEngineHolder.register(NotesFeature())
        TransferEngineHolder.register(IdeasFeature())
        TransferEngineHolder.register(PersonsFeature())
        TransferEngineHolder.register(RoadmapFeature())
    }

    // ---------------------------------------------------------------- notes

    inner class NotesFeature : TransferFeature {
        override val categoryId = TransferCatalog.NOTES
        override val schemaVersion = 1

        override suspend fun estimate(selected: Set<String>): TransferEstimate {
            val notes = db.noteDao().listAll()
            return TransferEstimate(notes.size, notes.sumOf { (it.title.length + it.bodyMarkdown.length + 32).toLong() })
        }

        override suspend fun build(selected: Set<String>): TransferPackage {
            val notes = db.noteDao().listAll()
            val writer = Blr.Writer().int(notes.size)
            notes.forEach { note ->
                writer.string(note.title)
                writer.string(note.bodyMarkdown)
                writer.string(note.tags)
                writer.bool(note.pinned)
                writer.string(note.ink)
                writer.double(note.fontSp.toDouble())
                writer.long(note.createdAt)
            }
            val bytes = writer.bytes()
            return TransferPackage(categoryId, schemaVersion, bytes, crc(bytes), notes.size)
        }

        override suspend fun verify(pkg: TransferPackage): TransferCheck =
            if (crc(pkg.bytes) != pkg.checksum) TransferCheck.Refused("the notes arrived damaged")
            else TransferCheck.Ok

        override suspend fun import(pkg: TransferPackage, policy: ConflictPolicy): ImportOutcome = runCatching {
            val reader = Blr.Reader(pkg.bytes)
            val count = reader.int()
            val existing = db.noteDao().listAll().map { it.title to it.createdAt }.toSet()
            var imported = 0
            var skipped = 0
            repeat(count) {
                val title = reader.string()
                val body = reader.string()
                val tags = reader.string()
                val pinned = reader.bool()
                val ink = reader.string()
                val fontSp = reader.double().toFloat()
                val createdAt = reader.long()
                if ((title to createdAt) in existing && policy != ConflictPolicy.REPLACE) {
                    skipped++
                } else {
                    db.noteDao().insert(
                        NoteEntity(
                            title = title, bodyMarkdown = body, tags = tags, pinned = pinned,
                            ink = ink, fontSp = fontSp, createdAt = createdAt
                        )
                    )
                    imported++
                }
            }
            ImportOutcome.Imported(imported, skipped) as ImportOutcome
        }.getOrElse { ImportOutcome.Failed(it.message ?: "the notes could not be read") }
    }

    // ---------------------------------------------------------------- ideas

    inner class IdeasFeature : TransferFeature {
        override val categoryId = TransferCatalog.IDEAS
        override val schemaVersion = 1

        override suspend fun estimate(selected: Set<String>): TransferEstimate {
            val ideas = db.ideaDao().listAll()
            return TransferEstimate(ideas.size, ideas.sumOf { (it.title.length + it.notes.length + 32).toLong() })
        }

        override suspend fun build(selected: Set<String>): TransferPackage {
            val ideas = db.ideaDao().listAll()
            val writer = Blr.Writer().int(ideas.size)
            ideas.forEach { idea ->
                writer.string(idea.title)
                writer.string(idea.notes)
                writer.string(idea.status.name)
                writer.string(idea.tags)
                writer.string(idea.ink)
                writer.double(idea.fontSp.toDouble())
                writer.long(idea.createdAt)
            }
            val bytes = writer.bytes()
            return TransferPackage(categoryId, schemaVersion, bytes, crc(bytes), ideas.size)
        }

        override suspend fun verify(pkg: TransferPackage): TransferCheck =
            if (crc(pkg.bytes) != pkg.checksum) TransferCheck.Refused("the ideas arrived damaged")
            else TransferCheck.Ok

        override suspend fun import(pkg: TransferPackage, policy: ConflictPolicy): ImportOutcome = runCatching {
            val reader = Blr.Reader(pkg.bytes)
            val count = reader.int()
            val existing = db.ideaDao().listAll().map { it.title to it.createdAt }.toSet()
            var imported = 0
            var skipped = 0
            repeat(count) {
                val title = reader.string()
                val notes = reader.string()
                val status = reader.string()
                val tags = reader.string()
                val ink = reader.string()
                val fontSp = reader.double().toFloat()
                val createdAt = reader.long()
                if ((title to createdAt) in existing && policy != ConflictPolicy.REPLACE) {
                    skipped++
                } else {
                    val entity = IdeaEntity(
                        title = title, notes = notes, tags = tags, ink = ink,
                        fontSp = fontSp, createdAt = createdAt
                    )
                    db.ideaDao().insert(
                        entity.copy(
                            status = com.blife_os.bisto.core.model.IdeaStatus.entries
                                .firstOrNull { it.name == status } ?: entity.status
                        )
                    )
                    imported++
                }
            }
            ImportOutcome.Imported(imported, skipped) as ImportOutcome
        }.getOrElse { ImportOutcome.Failed(it.message ?: "the ideas could not be read") }
    }

    // ---------------------------------------------------------------- persons

    inner class PersonsFeature : TransferFeature {
        override val categoryId = TransferCatalog.PERSONS
        override val schemaVersion = 1

        override suspend fun estimate(selected: Set<String>): TransferEstimate {
            val people = db.personDao().listAll()
            return TransferEstimate(people.size, people.sumOf { (it.name.length + it.note.length + 48).toLong() })
        }

        override suspend fun build(selected: Set<String>): TransferPackage {
            val people = db.personDao().listAll()
            val writer = Blr.Writer().int(people.size)
            people.forEach { person ->
                writer.string(person.name)
                writer.string(person.description)
                writer.string(person.nickname)
                writer.string(person.phone)
                writer.string(person.note)
                writer.string(person.tag)
                writer.long(person.createdAt)
            }
            val bytes = writer.bytes()
            return TransferPackage(categoryId, schemaVersion, bytes, crc(bytes), people.size)
        }

        override suspend fun verify(pkg: TransferPackage): TransferCheck =
            if (crc(pkg.bytes) != pkg.checksum) TransferCheck.Refused("the people arrived damaged")
            else TransferCheck.Ok

        override suspend fun import(pkg: TransferPackage, policy: ConflictPolicy): ImportOutcome = runCatching {
            val reader = Blr.Reader(pkg.bytes)
            val count = reader.int()
            val existing = db.personDao().listAll().map { it.name to it.createdAt }.toSet()
            var imported = 0
            var skipped = 0
            repeat(count) {
                val name = reader.string()
                val description = reader.string()
                val nickname = reader.string()
                val phone = reader.string()
                val note = reader.string()
                val tag = reader.string()
                val createdAt = reader.long()
                if ((name to createdAt) in existing && policy != ConflictPolicy.REPLACE) {
                    skipped++
                } else {
                    db.personDao().insert(
                        PersonEntity(
                            name = name, description = description, nickname = nickname,
                            phone = phone, note = note, tag = tag, createdAt = createdAt
                        )
                    )
                    imported++
                }
            }
            ImportOutcome.Imported(imported, skipped) as ImportOutcome
        }.getOrElse { ImportOutcome.Failed(it.message ?: "the people could not be read") }
    }

    // ---------------------------------------------------------------- roadmaps

    inner class RoadmapFeature : TransferFeature {
        override val categoryId = TransferCatalog.ROADMAPS
        override val schemaVersion = 1

        override suspend fun estimate(selected: Set<String>): TransferEstimate =
            TransferEstimate(db.roadmapDao().listAll().size, 0)

        override suspend fun build(selected: Set<String>): TransferPackage {
            val withProgress = "roadmaps.progress" in selected
            val all = db.roadmapDao().listAll()
            val writer = Blr.Writer().int(all.size)
            all.forEach { roadmap ->
                val (file, _) = roadmaps.exportBlueprint(roadmap, withProgress) { stored ->
                    NoteImages.read(context, stored)
                }
                val bytes = Blr.encode(file)
                writer.int(bytes.size)
                writer.bytes(bytes)
            }
            val bytes = writer.bytes()
            return TransferPackage(categoryId, schemaVersion, bytes, crc(bytes), all.size)
        }

        override suspend fun verify(pkg: TransferPackage): TransferCheck =
            if (crc(pkg.bytes) != pkg.checksum) TransferCheck.Refused("the roadmaps arrived damaged")
            else TransferCheck.Ok

        override suspend fun import(pkg: TransferPackage, policy: ConflictPolicy): ImportOutcome = runCatching {
            val reader = Blr.Reader(pkg.bytes)
            val count = reader.int()
            var imported = 0
            repeat(count) {
                val size = reader.int()
                val bytes = reader.take(size)
                val decoded = Blr.decode(bytes).file
                    ?: return@repeat
                // A roadmap always comes in as its own copy: nothing is merged into an existing one.
                roadmaps.importBlueprint(decoded, restricted = false) { name, data ->
                    NoteImages.store(context, name, data)
                }
                imported++
            }
            ImportOutcome.Imported(imported, 0) as ImportOutcome
        }.getOrElse { ImportOutcome.Failed(it.message ?: "the roadmaps could not be read") }
    }

    private fun crc(bytes: ByteArray): Long = CRC32().apply { update(bytes) }.value
}

/** Where the app keeps the registered features, so the page and the session read the same ones. */
object TransferEngineHolder {

    private val engine = com.blife_os.bisto.core.TransferEngine

    fun register(feature: TransferFeature) = engine.register(feature)

    fun ready(): Boolean = engine.registered().containsAll(
        listOf(TransferCatalog.NOTES, TransferCatalog.IDEAS, TransferCatalog.PERSONS, TransferCatalog.ROADMAPS)
    )

    fun engine() = engine
}
