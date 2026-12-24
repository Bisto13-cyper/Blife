package com.blife_os.bisto.data.repository

import com.blife_os.bisto.core.BlockSplit
import com.blife_os.bisto.data.dao.NoteBlockDao
import com.blife_os.bisto.data.dao.NotePageDao
import com.blife_os.bisto.data.entity.NoteBlockEntity
import kotlinx.coroutines.flow.Flow

/**
 * Pages as lists of blocks.
 *
 * The blocks are the page's structure; the page's own text column is the derived copy that search,
 * export and the lists read. Every write here does both: the block changes, then the page's text is
 * rebuilt from the blocks in order. Nothing reads the text column while editing, so the two can
 * never drift into disagreeing about what the page says.
 */
class NoteBlockRepository(
    private val blocks: NoteBlockDao,
    private val pages: NotePageDao
) {

    /**
     * Pages whose stored text was kept because their blocks came back empty.
     *
     * A blank page costs a minute to write again; a note that emptied itself costs the note. So a
     * sync that would replace real text with nothing is refused, the old text stays, and the page
     * is listed here so the refusal is visible instead of silent.
     */
    private val _heldBack = kotlinx.coroutines.flow.MutableStateFlow<Set<Long>>(emptySet())
    val heldBack: kotlinx.coroutines.flow.StateFlow<Set<Long>> = _heldBack

    fun observe(pageId: Long): Flow<List<NoteBlockEntity>> = blocks.observeFor(pageId)

    suspend fun forPage(pageId: Long): List<NoteBlockEntity> = blocks.forPage(pageId)

    /** The page's text, exactly as joining its blocks gives it. */
    suspend fun textOf(pageId: Long): String = BlockSplit.join(blocks.forPage(pageId).map { it.content })

    /**
     * Gives a page blocks if it has none yet. A page written before the block model, or created
     * between two edits, is cut into blocks here rather than being left half-modelled.
     */
    suspend fun ensureBlocks(pageId: Long, text: String): List<NoteBlockEntity> {
        val existing = blocks.forPage(pageId)
        if (existing.isNotEmpty()) return existing
        val seeds = BlockSplit.split(text)
        // Nothing to cut: the page is left exactly as it was rather than being given no blocks.
        if (seeds.isEmpty()) return emptyList()
        val made = seeds.mapIndexed { index, seed ->
            NoteBlockEntity(
                id = NoteBlockEntity.newId(),
                pageId = pageId,
                position = index,
                kind = seed.kind.name,
                content = seed.content
            )
        }
        blocks.insertAll(made)
        return made
    }

    /** Writes one block's text and rebuilds the page's derived copy. */
    suspend fun setContent(pageId: Long, blockId: String, content: String) {
        blocks.setContent(blockId, content)
        syncText(pageId)
    }

    /** Writes the block's own data (a picture's size, a toggle's state) and keeps the page in step. */
    suspend fun setData(pageId: Long, blockId: String, data: String) {
        blocks.setData(blockId, data)
        syncText(pageId)
    }

    /** A brand new block between two others, in flow order. */
    suspend fun insert(pageId: Long, index: Int, content: String): NoteBlockEntity {
        val existing = blocks.forPage(pageId)
        val at = index.coerceIn(0, existing.size)
        existing.drop(at).forEachIndexed { offset, block ->
            blocks.setPosition(block.id, at + offset + 1)
        }
        val made = NoteBlockEntity(
            id = NoteBlockEntity.newId(),
            pageId = pageId,
            position = at,
            kind = BlockSplit.kindOf(content).name,
            content = content
        )
        blocks.insert(made)
        syncText(pageId)
        return made
    }

    suspend fun remove(pageId: Long, blockId: String) {
        val block = blocks.byId(blockId) ?: return
        blocks.delete(block)
        renumber(pageId)
        syncText(pageId)
    }

    suspend fun move(pageId: Long, from: Int, to: Int) {
        val existing = blocks.forPage(pageId).toMutableList()
        if (from !in existing.indices || to !in existing.indices || from == to) return
        val moved = existing.removeAt(from)
        existing.add(to, moved)
        existing.forEachIndexed { index, block -> blocks.setPosition(block.id, index) }
        syncText(pageId)
    }

    /**
     * Replaces every block on the page with a fresh cut of [text].
     *
     * This is what an undo needs: the page's text came back to an earlier state, and the blocks
     * have to follow it. Identities are new afterwards, which is honest - the blocks that existed
     * before an undo are not the same blocks as the ones that come back.
     */
    suspend fun rewrite(pageId: Long, text: String) {
        blocks.deleteForPage(pageId)
        val seeds = BlockSplit.split(text)
        val made = seeds.mapIndexed { index, seed ->
            NoteBlockEntity(
                id = NoteBlockEntity.newId(),
                pageId = pageId,
                position = index,
                kind = seed.kind.name,
                content = seed.content
            )
        }
        if (made.isNotEmpty()) blocks.insertAll(made)
        syncText(pageId)
    }

    /**
     * Rebuilds the page's text column from its blocks - unless that would erase something.
     *
     * If the blocks are empty (not loaded yet, or lost) while the page still has text, the write is
     * refused: the text stays as it was and the page is remembered in [heldBack], which is what the
     * editor shows instead of quietly losing a note.
     */
    suspend fun syncText(pageId: Long) {
        val stored = blocks.forPage(pageId)
        val page = pages.byId(pageId) ?: return
        val text = BlockSplit.join(stored.map { it.content })
        if (!com.blife_os.bisto.core.BlockSafety.mayReplaceText(page.text, text)) {
            _heldBack.value = _heldBack.value + pageId
            return
        }
        if (page.text == text) {
            if (pageId in _heldBack.value) _heldBack.value = _heldBack.value - pageId
            return
        }
        pages.update(page.copy(text = text))
        if (pageId in _heldBack.value) _heldBack.value = _heldBack.value - pageId
    }

    private suspend fun renumber(pageId: Long) {
        blocks.forPage(pageId).forEachIndexed { index, block -> blocks.setPosition(block.id, index) }
    }
}
