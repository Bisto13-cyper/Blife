package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A map the user builds: a name, a cover, a tag, and a stack of steps. */
@Entity(tableName = "roadmaps")
data class RoadmapEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val tag: String = "",
    val coverUri: String? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** One step on the map: a big block, a small block, a sheet or a note. */
@Entity(tableName = "roadmap_blocks", indices = [Index("roadmapId")])
data class RoadmapBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val roadmapId: Long,
    val kind: String = "BLOCK",
    val title: String,
    val description: String = "",
    val colorArgb: Long = 0xFF7AA2FF,
    val placement: String = "CENTER",
    val size: String = "BIG",
    val fillStyle: String = "PLAIN",
    val arrowShape: String = "STRAIGHT",
    val medal: String = "NONE",
    /** Height of a big block as a share of the screen height; he asked for 40 and can move it. */
    val heightPercent: Double = 40.0,
    val imageUri: String? = null,
    val position: Int = 0,
    val lastDoneAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** One line inside a block: a task, with a weight so percentages mean something. */
@Entity(tableName = "roadmap_items", indices = [Index("blockId")])
data class RoadmapItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val blockId: Long,
    val title: String,
    val done: Boolean = false,
    val weight: Double = 1.0,
    val numberValue: Double? = null,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val doneAt: Long? = null
)
