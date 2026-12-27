package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Version history storage (Phase 8, PLAN §5): content-addressable block
 * blobs plus complete manifests. No foreign keys, deliberately: history is
 * keyed by the owner's stable UUID, so it survives renames and travels
 * through backup, and deleting a document removes its history explicitly
 * in the same transaction (the delete UI warns first). Blobs are shared
 * across documents and versions; a blob is only deleted when no surviving
 * manifest references it.
 */
@Entity(tableName = "history_blobs")
data class HistoryBlobEntity(
    /** SHA-256 hex of the block's canonical bytes. */
    @PrimaryKey val hash: String,
    /** Deflate-compressed canonical bytes (see HistoryCore.compress). */
    val content: ByteArray,
    /** Stored (compressed) size, for accounting without loading content. */
    val size: Long,
    /** Uncompressed canonical size. */
    val rawSize: Long,
    val createdAt: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean =
        other is HistoryBlobEntity && hash == other.hash

    override fun hashCode(): Int = hash.hashCode()
}

@Entity(
    tableName = "history_versions",
    indices = [
        Index(value = ["ownerKind", "ownerStableId", "createdAt"]),
        Index(value = ["manifestHash"])
    ]
)
data class HistoryVersionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** "note" or "idea" (NotePageEntity owner kinds). */
    val ownerKind: String,
    val ownerStableId: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** Optional user label; empty for automatic captures. */
    val label: String = "",
    val pinned: Boolean = false,
    /** Complete manifest JSON (HistoryCore.Manifest) — a checkpoint. */
    val manifestJson: String,
    /** SHA-256 of [manifestJson]; identical consecutive states dedupe on it. */
    val manifestHash: String,
    /** Incremental bytes this version added: manifest + newly stored blobs. */
    val sizeBytes: Long = 0L
)
