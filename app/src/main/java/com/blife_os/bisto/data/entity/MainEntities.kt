package com.blife_os.bisto.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Main Workspace tables (G5, schema 39). UUID string primary keys:
 * a page, group or slot keeps its identity across export/import,
 * backup restore and duplication checks. No foreign keys on
 * purpose — backup restore replaces tables row for row in any
 * order, and a placement whose source vanished must degrade
 * gracefully, never fail a restore. Referential care (deleting a
 * page removes its groups/placements/history) lives in
 * MainRepository transactions. Backup v2 is generic over
 * sqlite_master, so these tables ride along automatically; an
 * older backup without them restores with Main left as it is and
 * named in the restore warnings.
 */
@Entity(tableName = "main_workspaces", indices = [Index("position")])
data class MainWorkspaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** MainLayoutMode name; unknown values read back as DASHBOARD. */
    @ColumnInfo(defaultValue = "'DASHBOARD'") val mode: String = "DASHBOARD",
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    @ColumnInfo(defaultValue = "0") val isPreset: Boolean = false,
    /** MainTimeRule.encode() form. */
    @ColumnInfo(defaultValue = "''") val timeRule: String = "",
    /** MainConfigCodec form: per-page settings + preset id. */
    @ColumnInfo(defaultValue = "''") val config: String = "",
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0L,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0L
)

@Entity(
    tableName = "main_groups",
    indices = [Index("workspaceId"), Index(value = ["workspaceId", "position"])]
)
data class MainGroupEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val name: String,
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    @ColumnInfo(defaultValue = "0") val collapsed: Boolean = false,
    @ColumnInfo(defaultValue = "''") val config: String = ""
)

@Entity(
    tableName = "main_placements",
    indices = [
        Index("workspaceId"), Index("groupId"),
        Index(value = ["workspaceId", "position"])
    ]
)
data class MainPlacementEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    /** Null = directly on the page; for GROUP slots the target is in config. */
    val groupId: String? = null,
    /** SlotKind name; unknown values read back as EMPTY. */
    @ColumnInfo(defaultValue = "'EMPTY'") val kind: String = "EMPTY",
    @ColumnInfo(defaultValue = "''") val sectionId: String = "",
    @ColumnInfo(defaultValue = "''") val itemKind: String = "",
    @ColumnInfo(defaultValue = "0") val itemId: Long = 0L,
    @ColumnInfo(defaultValue = "''") val itemStableId: String = "",
    @ColumnInfo(defaultValue = "''") val titleOverride: String = "",
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    /** SlotSize name (S/M/L). */
    @ColumnInfo(defaultValue = "'M'") val size: String = "M",
    /** MainConfigCodec form: per-slot settings + kind payload. */
    @ColumnInfo(defaultValue = "''") val config: String = ""
)

@Entity(
    tableName = "main_layout_history",
    indices = [Index(value = ["workspaceId", "createdAt"])]
)
data class MainLayoutHistoryEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "''") val label: String = "",
    /** MainLayoutCodec JSON snapshot of the page before a change. */
    val snapshotJson: String
)
