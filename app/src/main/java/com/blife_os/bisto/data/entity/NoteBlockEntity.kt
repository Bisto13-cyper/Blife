package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One block of a page: the smallest thing the editor moves around.
 *
 * A block has an identity of its own, given once when it is created and never derived from where
 * it happens to sit. That is the whole point: a block can be inserted between two others, moved,
 * duplicated or deleted without anything else changing its name, and a reference to a block still
 * means that block after a page has been edited around it.
 *
 * [content] holds the block's own Markdown, blank lines included, so joining a page's blocks in
 * [position] order reproduces the page's text exactly. The page's own text column is kept as the
 * derived copy that search, export and the lists read.
 */
@Entity(tableName = "note_blocks", indices = [Index("pageId"), Index(value = ["pageId", "position"])])
data class NoteBlockEntity(
    /** Stable identity, generated once. Never an index, never a position. */
    @PrimaryKey val id: String,
    /** The page this block belongs to. */
    val pageId: Long,
    val position: Int,
    /** One of [com.blife_os.bisto.core.BlockSplit.Kind]; a string so old rows never break. */
    val kind: String,
    val content: String,
    /** Child data for the block's own editor: table cells, a toggle's open state, an image's file. */
    val data: String = ""
) {
    companion object {
        /** A fresh identity for a block that is about to exist. */
        fun newId(): String = java.util.UUID.randomUUID().toString()
    }
}
