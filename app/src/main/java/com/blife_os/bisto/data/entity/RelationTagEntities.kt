package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A relationship tag: what this person is to him. He adds them in settings, gives each one a
 * colour, and can take one away; every person who carried it simply loses it.
 */
@Entity(tableName = "relation_tags", indices = [Index(value = ["name"], unique = true)])
data class RelationTagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    /** `#RRGGBB`, always one of the tag colours the app offers. */
    val colour: String = "#7AA2FF",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Which people carry which tag. A row per pair, so a person can carry any number of tags and a tag
 * can be on any number of people. No foreign keys: deleting either side is handled by the app, and
 * a leftover row would only mean a tag that no longer exists is not drawn.
 */
@Entity(tableName = "person_tags", primaryKeys = ["personId", "tagId"], indices = [Index("tagId")])
data class PersonTagEntity(
    val personId: Long,
    val tagId: Long
)

/** One tag on one person, with the tag's own name and colour, ready for a card. */
data class PersonTagRow(
    val personId: Long,
    val tagId: Long,
    val name: String,
    val colour: String,
    val sortOrder: Int
)
