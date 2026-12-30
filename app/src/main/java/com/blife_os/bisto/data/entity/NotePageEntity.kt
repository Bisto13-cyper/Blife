package com.blife_os.bisto.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One page of a note or an idea.
 *
 * A page is a real thing with its own identity and order, not a position inside one long string:
 * that is what lets a page carry its own appearance, be reordered, duplicated or removed without
 * touching its neighbours. Every appearance field is nullable, and null means "inherit the
 * document's default", so a page only stores what he actually changed.
 */
@Entity(tableName = "note_pages", indices = [Index("ownerId"), Index(value = ["ownerId", "position"]), Index(value = ["stableId"], unique = true)])
data class NotePageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** The note or idea this page belongs to. */
    val ownerId: Long,
    /** [OWNER_NOTE] or [OWNER_IDEA], so one table serves both tabs. */
    val ownerKind: String = OWNER_NOTE,
    val position: Int = 0,
    val text: String = "",
    /** Null means inherit. */
    val paper: String? = null,
    /** #RRGGBB, or null to inherit. */
    val background: String? = null,
    val ink: String? = null,
    val fontSp: Float? = null,
    val font: String? = null,
    /** Stable UUID identity (Phase 7): survives rename/export/import; Long id stays internal. */
    @ColumnInfo(defaultValue = "''") val stableId: String = com.blife_os.bisto.core.StableIds.newId(),
    /**
     * The page's own title, shown in the page selector. Blank means untitled (new pages
     * start that way); renaming writes only this column, so identity and relations hold.
     */
    @ColumnInfo(defaultValue = "''") val title: String = "",
    /** Margin-area colour override (#RRGGBB); null inherits. Independent of [background]. */
    val marginColor: String? = null,
    /**
     * Page background image override (an `images/…` app file); null inherits.
     * The solid [background] colour stays stored under it, so removing the
     * image restores the colour.
     */
    val backgroundImage: String? = null,
    /** Default paragraph alignment override (BlockAlign name); null inherits. */
    val alignment: String? = null,
    /** Line-spacing override (a NotesSettings choice); null inherits the section default. */
    val lineSpacing: Float? = null,
    /** Heading-size scale override (a NotesSettings choice); null inherits. */
    val headingScale: Float? = null,
    /** Accent colour override (#RRGGBB) for links/mentions/highlights; null inherits. */
    val accentColor: String? = null
) {
    companion object {
        const val OWNER_NOTE = "note"
        const val OWNER_IDEA = "idea"
    }
}
