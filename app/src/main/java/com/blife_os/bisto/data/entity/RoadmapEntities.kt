package com.blife_os.bisto.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A map the user builds: a name, a cover, a tag, and a stack of steps. */
@Entity(
    tableName = "roadmaps",
    indices = [Index(value = ["stableId"], unique = true)]
)
data class RoadmapEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    /**
     * Stable identity for @-mentions and relations (schema v37), beside
     * the Long row id like every other linkable entity: renaming the
     * roadmap never breaks a reference to it.
     */
    @ColumnInfo(defaultValue = "''")
    val stableId: String = com.blife_os.bisto.core.StableIds.newId(),
    val tag: String = "",
    val coverUri: String? = null,
    val note: String = "",
    /** Work mode: nothing is added or changed, only the interactive things answer. */
    val workMode: Boolean = false,
    /**
     * The roadmap's own background, kept apart from the Blife theme on purpose: the colour around
     * the map, the colour of the area the steps sit on, and a picture for that inner area only.
     * Null means "the app's own background".
     */
    val outerColor: Long? = null,
    val innerColor: Long? = null,
    val innerImage: String = "",
    /**
     * Imported as Restricted: the design, the levels, their sizes and places, the arrows and the
     * conditions are not editable. Working the roadmap is: ticking, counters, results, progress.
     */
    val restricted: Boolean = false,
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
    /** Where a pinned note or picture sits, as a share of the map; -1 means "not pinned". */
    val xPercent: Double = -1.0,
    val yPercent: Double = -1.0,
    /** Who did it. Empty means he did it himself. */
    val byPersonId: Long? = null,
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
    /** TEXT, TODO, COUNTER, PERCENT, SHEET or PHOTO. */
    val kind: String = "TODO",
    val done: Boolean = false,
    val weight: Double = 1.0,
    val numberValue: Double? = null,
    /** The percentage he typed into a PERCENT line, 0..100, which need not reach 100. */
    val percent: Double? = null,
    /** Required: what he set out to do, how far he has got, and whether he has confirmed it. */
    val target: Double = 0.0,
    val current: Double = 0.0,
    val confirmed: Boolean = false,
    /** Required with result: the result he recorded, null when none is recorded. */
    val resultValue: Double? = null,
    /** The container this line sits inside, when it sits in one. */
    val parentItemId: Long? = null,
    /** The sheet a SHEET line shows, and the picture a PHOTO line shows. */
    val sheetId: Long? = null,
    /** A NOTE line's own words. The roadmap's note, not a page of the Notes tab. */
    val body: String = "",
    /** Where a sheet or note line hangs on the map; -1 means it is not hung. */
    val xPercent: Double = -1.0,
    val yPercent: Double = -1.0,
    val imageUri: String? = null,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val doneAt: Long? = null
)
