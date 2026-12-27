package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.blife_os.bisto.data.entity.HistoryBlobEntity
import com.blife_os.bisto.data.entity.HistoryVersionEntity
import kotlinx.coroutines.flow.Flow

/** History blobs + version manifests (Phase 8). All writes go through
 *  HistoryRepository transactions; cleanup deletes manifests first, then
 *  blobs no surviving manifest references. */
@Dao
interface HistoryDao {

    // ---- Blobs ----

    /** IGNORE: content-addressed, an existing hash is the same content. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBlobs(blobs: List<HistoryBlobEntity>)

    @Query("SELECT * FROM history_blobs WHERE hash IN (:hashes)")
    suspend fun blobs(hashes: List<String>): List<HistoryBlobEntity>

    @Query("SELECT hash FROM history_blobs")
    suspend fun allBlobHashes(): List<String>

    @Query("SELECT hash, size FROM history_blobs")
    suspend fun blobSizes(): List<BlobSize>

    @Query("SELECT COALESCE(SUM(size), 0) FROM history_blobs")
    suspend fun totalBlobBytes(): Long

    @Query("SELECT COUNT(*) FROM history_blobs")
    suspend fun blobCount(): Int

    @Query("DELETE FROM history_blobs WHERE hash IN (:hashes)")
    suspend fun deleteBlobs(hashes: List<String>)

    @Query("SELECT * FROM history_blobs ORDER BY hash ASC")
    suspend fun listAllBlobs(): List<HistoryBlobEntity>

    @Query("DELETE FROM history_blobs")
    suspend fun deleteAllBlobs()

    // ---- Versions ----

    @Insert
    suspend fun insertVersion(version: HistoryVersionEntity): Long

    @Query(
        "SELECT * FROM history_versions WHERE ownerKind = :kind " +
            "AND ownerStableId = :stableId ORDER BY createdAt DESC, id DESC"
    )
    fun observeFor(kind: String, stableId: String): Flow<List<HistoryVersionEntity>>

    @Query(
        "SELECT * FROM history_versions WHERE ownerKind = :kind " +
            "AND ownerStableId = :stableId ORDER BY createdAt DESC, id DESC"
    )
    suspend fun forDocument(kind: String, stableId: String): List<HistoryVersionEntity>

    @Query(
        "SELECT * FROM history_versions WHERE ownerKind = :kind " +
            "AND ownerStableId = :stableId ORDER BY createdAt DESC, id DESC LIMIT 1"
    )
    suspend fun latest(kind: String, stableId: String): HistoryVersionEntity?

    @Query("SELECT * FROM history_versions WHERE id = :id")
    suspend fun version(id: Long): HistoryVersionEntity?

    @Query("SELECT * FROM history_versions ORDER BY createdAt ASC, id ASC")
    suspend fun allVersions(): List<HistoryVersionEntity>

    @Query("SELECT COUNT(*) FROM history_versions")
    suspend fun versionCount(): Int

    @Query("SELECT COALESCE(SUM(LENGTH(manifestJson)), 0) FROM history_versions")
    suspend fun totalManifestBytes(): Long

    @Query("UPDATE history_versions SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE history_versions SET label = :label WHERE id = :id")
    suspend fun setLabel(id: Long, label: String)

    @Query("DELETE FROM history_versions WHERE id IN (:ids)")
    suspend fun deleteVersions(ids: List<Long>)

    @Query(
        "DELETE FROM history_versions WHERE ownerKind = :kind AND ownerStableId = :stableId"
    )
    suspend fun deleteForDocument(kind: String, stableId: String)

    /** Idea -> note move: history follows the document to its new identity. */
    @Query(
        "UPDATE history_versions SET ownerKind = :toKind, ownerStableId = :toStableId " +
            "WHERE ownerKind = :fromKind AND ownerStableId = :fromStableId"
    )
    suspend fun rekey(fromKind: String, fromStableId: String, toKind: String, toStableId: String)

    @Query("SELECT * FROM history_versions ORDER BY id ASC")
    suspend fun listAllVersions(): List<HistoryVersionEntity>

    @Query("DELETE FROM history_versions")
    suspend fun deleteAllVersions()

}

/** Blob accounting row: hash + stored size, without loading content. */
data class BlobSize(val hash: String, val size: Long)
