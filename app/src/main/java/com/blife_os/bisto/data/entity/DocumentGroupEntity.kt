package com.blife_os.bisto.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A group (or subgroup) that documents live in: notes in note groups, ideas in idea groups.
 *
 * One table serves both tabs, told apart by [ownerKind] (`note` or `idea`, the same words
 * [NotePageEntity] uses). A group sits inside another group of the same kind through [parentId],
 * or on the shelf itself when [parentId] is 0. Documents point at their group with their own
 * `groupId` column, 0 meaning ungrouped. Deleting a group never deletes documents: they move up
 * to the deleted group's parent (see DocumentGroupRepository).
 */
@Entity(
    tableName = "document_groups",
    indices = [Index("ownerKind"), Index("parentId")]
)
data class DocumentGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** [OWNER_NOTE] or [OWNER_IDEA]; a group only ever holds documents of its own kind. */
    val ownerKind: String,
    /** The group this one sits inside, or 0 for a group on the shelf itself. */
    @ColumnInfo(defaultValue = "0") val parentId: Long = 0L,
    val name: String,
    /** A short visual identifier (an emoji, usually), empty when he has not picked one. */
    @ColumnInfo(defaultValue = "''") val icon: String = "",
    /** A colour key/hex for the group, empty when he has not picked one. */
    @ColumnInfo(defaultValue = "''") val colour: String = "",
    /** Order among its siblings under the same parent. */
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val OWNER_NOTE = "note"
        const val OWNER_IDEA = "idea"
    }
}
