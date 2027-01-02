package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index

/**
 * A person linked to a roadmap. Linking is what makes an achievement ask "was it him or someone
 * else", and what makes a person's profile list the roadmaps they are part of.
 */
@Entity(tableName = "roadmap_people", primaryKeys = ["roadmapId", "personId"], indices = [Index("personId")])
data class RoadmapPersonEntity(
    val roadmapId: Long,
    val personId: Long,
    val addedAt: Long = System.currentTimeMillis()
)
