package com.blife_os.bisto.core

/**
 * Keeping a block itself when its page's text is rewritten wholesale.
 *
 * Undo, a toolbar edit, or any whole-page rewrite arrives as one string, but the blocks under it
 * have identities (UUIDs) and private [Existing.data] — an image's width, say — that a rewrite
 * must not throw away. [plan] cuts the new text into blocks and matches each piece back to the
 * block it came from: an unchanged block keeps its identity wherever it moved, an edited block
 * keeps the identity of the block that stood in its place, and only a genuinely new block is
 * given a fresh id.
 */
object BlockIdentity {

    /** A block as it is stored now. [kind] is the stored kind name (see [BlockSplit.Kind]). */
    data class Existing(val id: String, val kind: String, val content: String, val data: String)

    /** A block the rewrite should store. [isNew] means [id] was freshly minted by the caller. */
    data class Planned(
        val id: String,
        val kind: String,
        val content: String,
        val data: String,
        val isNew: Boolean
    )

    /**
     * Matches the blocks cut from [newText] to [existing], preserving ids and data.
     *
     * Matching runs in three passes over the whole page, each existing block used at most once:
     * exact content first (preferring the same position, so duplicates stay put), then the same
     * position with the same kind (the block that was edited in place), then the nearest unused
     * block of the same kind. A seed matched by none of these is new: it gets [newId] and empty
     * data. A matched block takes the seed's kind; its data survives only when the kind is
     * unchanged or the content matched exactly — data written for one kind of block must not be
     * read back as another's. Empty [newText] plans no blocks.
     */
    fun plan(existing: List<Existing>, newText: String, newId: () -> String): List<Planned> {
        val seeds = BlockSplit.split(newText)
        if (seeds.isEmpty()) return emptyList()

        val used = BooleanArray(existing.size)
        val matchOf = IntArray(seeds.size) { -1 }
        val exactMatch = BooleanArray(seeds.size)

        // Pass 1: exact content, same position preferred, otherwise the nearest unused copy.
        for (i in seeds.indices) {
            val atSameIndex = i < existing.size && !used[i] && existing[i].content == seeds[i].content
            val found = if (atSameIndex) i else nearestUnused(existing, used, i) {
                it.content == seeds[i].content
            }
            if (found >= 0) {
                matchOf[i] = found
                exactMatch[i] = true
                used[found] = true
            }
        }
        // Pass 2: same position, same kind — the block edited in place.
        for (i in seeds.indices) {
            if (matchOf[i] >= 0 || i >= existing.size || used[i]) continue
            if (existing[i].kind == seeds[i].kind.name) {
                matchOf[i] = i
                used[i] = true
            }
        }
        // Pass 3: nearest unused block of the same kind.
        for (i in seeds.indices) {
            if (matchOf[i] >= 0) continue
            val found = nearestUnused(existing, used, i) { it.kind == seeds[i].kind.name }
            if (found >= 0) {
                matchOf[i] = found
                used[found] = true
            }
        }

        return seeds.mapIndexed { i, seed ->
            val matched = matchOf[i]
            if (matched < 0) {
                Planned(newId(), seed.kind.name, seed.content, "", isNew = true)
            } else {
                val old = existing[matched]
                val keepData = old.kind == seed.kind.name || exactMatch[i]
                Planned(old.id, seed.kind.name, seed.content, if (keepData) old.data else "", isNew = false)
            }
        }
    }

    /** The unused existing block nearest to [index] satisfying [predicate]; ties go to the earlier. */
    private fun nearestUnused(
        existing: List<Existing>,
        used: BooleanArray,
        index: Int,
        predicate: (Existing) -> Boolean
    ): Int {
        var best = -1
        var bestDistance = Int.MAX_VALUE
        for (j in existing.indices) {
            if (used[j] || !predicate(existing[j])) continue
            val distance = kotlin.math.abs(j - index)
            if (distance < bestDistance) {
                best = j
                bestDistance = distance
            }
        }
        return best
    }
}

/**
 * The derived copies of a document, regenerated from the blocks that are the truth: a page's text
 * is its blocks joined, and a document's body is its pages joined. Nothing else may invent these
 * strings, or list preview, search, backup and export drift away from what the editor shows.
 */
object DocumentDerived {

    /** One page's text from its blocks' contents, in order. The inverse of [BlockSplit.split]. */
    fun pageText(blockContents: List<String>): String = BlockSplit.join(blockContents)

    /** The one-string body of a document from its pages' texts, in order. */
    fun body(pageTexts: List<String>): String = NotePages.join(pageTexts)
}
