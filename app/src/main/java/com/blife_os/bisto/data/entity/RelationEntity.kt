package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One optional cross-module link (Phase 7): source and target are kind +
 * stable UUID, never Long ids or names, so a link survives renaming and
 * travels through backup/transfer. There are deliberately no foreign keys:
 * a relation must not make either module depend on the other, and a target
 * that has not arrived yet (transfer order, partial import) stays stored and
 * renders unresolved until it does. Deleting an entity deletes its relation
 * rows in the same transaction (owner default); snapshot cells are copies and
 * are untouched by that.
 */
@Entity(
    tableName = "relations",
    indices = [
        Index(
            value = [
                "sourceKind", "sourceStableId", "targetKind", "targetStableId",
                "relationType"
            ],
            unique = true
        ),
        Index(value = ["sourceKind", "sourceStableId"]),
        Index(value = ["targetKind", "targetStableId"])
    ]
)
data class RelationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceKind: String,
    val sourceStableId: String,
    val targetKind: String,
    val targetStableId: String,
    val relationType: String = "related",
    val createdAt: Long = System.currentTimeMillis()
)
