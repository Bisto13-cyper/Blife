package com.blife_os.bisto.data.repository

import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.RoadmapBlockEntity
import com.blife_os.bisto.data.entity.RoadmapEntity
import com.blife_os.bisto.data.entity.RoadmapItemEntity
import kotlinx.coroutines.flow.Flow

/** The maps, the blocks on them and the lines inside a block. */
class RoadmapRepository(private val db: BlifeDatabase) {

    fun observeRoadmaps(): Flow<List<RoadmapEntity>> = db.roadmapDao().observeAll()
    fun observeBlocks(): Flow<List<RoadmapBlockEntity>> = db.roadmapBlockDao().observeAll()
    fun observeItems(): Flow<List<RoadmapItemEntity>> = db.roadmapItemDao().observeAll()

    suspend fun roadmap(id: Long): RoadmapEntity? = db.roadmapDao().byId(id)

    suspend fun addRoadmap(name: String): Long {
        if (name.isBlank()) return 0L
        return db.roadmapDao().insert(RoadmapEntity(name = name.trim()))
    }

    suspend fun updateRoadmap(roadmap: RoadmapEntity) =
        db.roadmapDao().update(roadmap.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteRoadmap(roadmap: RoadmapEntity) {
        db.roadmapBlockDao().forRoadmap(roadmap.id).forEach { block ->
            db.roadmapItemDao().deleteForBlock(block.id)
        }
        db.roadmapBlockDao().deleteForRoadmap(roadmap.id)
        db.roadmapDao().delete(roadmap)
    }

    suspend fun addBlock(
        roadmapId: Long,
        title: String,
        placement: String = "CENTER",
        size: String = "BIG",
        colorArgb: Long = 0xFF7AA2FF,
        kind: String = "BLOCK"
    ): Long {
        val position = db.roadmapBlockDao().forRoadmap(roadmapId).size
        return db.roadmapBlockDao().insert(
            RoadmapBlockEntity(
                roadmapId = roadmapId,
                kind = kind,
                title = title.ifBlank {
                    if (kind == "CHECKPOINT") "Checkpoint" else "Step ${position + 1}"
                },
                placement = placement,
                size = size,
                colorArgb = colorArgb,
                position = position
            )
        )
    }

    suspend fun updateBlock(block: RoadmapBlockEntity) =
        db.roadmapBlockDao().update(block.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteBlock(block: RoadmapBlockEntity) {
        db.roadmapItemDao().deleteForBlock(block.id)
        db.roadmapBlockDao().delete(block)
    }

    suspend fun moveBlock(roadmapId: Long, from: Int, to: Int) {
        val blocks = db.roadmapBlockDao().forRoadmap(roadmapId).toMutableList()
        if (from !in blocks.indices || to !in blocks.indices || from == to) return
        val moved = blocks.removeAt(from)
        blocks.add(to, moved)
        blocks.forEachIndexed { index, block -> db.roadmapBlockDao().update(block.copy(position = index)) }
    }

    suspend fun addItem(blockId: Long, title: String, weight: Double, number: Double?): Long {
        if (title.isBlank()) return 0L
        val position = db.roadmapItemDao().forBlock(blockId).size
        return db.roadmapItemDao().insert(
            RoadmapItemEntity(blockId = blockId, title = title.trim(), weight = weight, numberValue = number, position = position)
        )
    }

    suspend fun updateItem(item: RoadmapItemEntity) = db.roadmapItemDao().update(item)

    /** Ticking a line records the day it happened and stamps the block's last-done date. */
    suspend fun toggleItem(item: RoadmapItemEntity, block: RoadmapBlockEntity?) {
        val now = System.currentTimeMillis()
        val done = !item.done
        db.roadmapItemDao().update(item.copy(done = done, doneAt = if (done) now else null))
        if (done && block != null) {
            db.roadmapBlockDao().update(block.copy(lastDoneAt = now, updatedAt = now))
        }
    }

    suspend fun deleteItem(item: RoadmapItemEntity) = db.roadmapItemDao().delete(item)
}
