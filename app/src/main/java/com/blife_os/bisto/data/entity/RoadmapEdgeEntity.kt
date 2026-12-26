package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One arrow on the map: from a level to another, with its shape and what it means. Arrows are rows
 * now, not an implication of the order blocks happen to sit in, so one level can point at several
 * and several can point at one.
 */
@Entity(tableName = "roadmap_edges", indices = [Index("roadmapId"), Index("fromId"), Index("toId")])
data class RoadmapEdgeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val roadmapId: Long,
    val fromId: Long,
    val toId: Long,
    val shape: String = "STRAIGHT",
    /** NONE, AND or OR. */
    val dependency: String = "NONE",
    val createdAt: Long = System.currentTimeMillis()
)
