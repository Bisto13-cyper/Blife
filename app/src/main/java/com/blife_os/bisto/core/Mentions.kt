package com.blife_os.bisto.core

/**
 * Inline mentions (Advanced Editor Upgrade, Phase 2): a reference to another
 * thing in Blife, stored inside the block text itself.
 *
 * Storage token: `[[ref:<kind>:<stableId>]]`, e.g.
 * `[[ref:person:3f9c…]]`. The shape sits beside the ink markers the editor
 * already hides (`[[r]]`, `[[#RRGGBB]]`) and cannot collide with them: ink
 * keys are one character or a hex colour, never `ref:…`. The reference is
 * the shared [EntityRef] (kind + stable UUID), so renaming the target never
 * breaks it, backup/transfer carry it inside the block text they already
 * carry, and a target that is missing (deleted, not imported yet) resolves
 * as explicitly unavailable instead of crashing or pointing elsewhere.
 * Old documents contain no tokens and are untouched.
 *
 * Only kinds with a real stable identity and a real screen to open are
 * mentionable ([mentionableKinds]): notes, ideas, sheets, people,
 * projects, roadmaps (stableId column since schema v37) and saved themes
 * (stable id stored with the theme in preferences). Related Items keeps
 * its own narrower [EntityKind.linkable] set; mentions are the wider one.
 */

/** One mention token found in a text: its span and what it points at. */
data class MentionToken(
    val start: Int,
    /** Exclusive end, just past the closing `]]`. */
    val end: Int,
    val ref: EntityRef
)

object Mentions {

    /** Kinds the @ menu offers: stable identity + a screen to open. */
    val mentionableKinds: List<EntityKind> =
        EntityKind.linkable + EntityKind.ROADMAP + EntityKind.THEME

    fun isMentionable(kind: EntityKind): Boolean = kind in mentionableKinds

    /** The stored token for [ref]. */
    fun token(ref: EntityRef): String = "[[ref:${ref.kind.wire}:${ref.stableId}]]"

    private val tokenPattern = Regex(
        "\\[\\[ref:([a-z_]+):([^\\[\\]\\s]+)]]"
    )

    /** Every well-formed mention token in [text], in order. */
    fun findAll(text: String): List<MentionToken> =
        tokenPattern.findAll(text).mapNotNull { match ->
            val kind = EntityKind.fromWire(match.groupValues[1]) ?: return@mapNotNull null
            val id = match.groupValues[2]
            if (id.isBlank()) {
                null
            } else {
                MentionToken(
                    start = match.range.first,
                    end = match.range.last + 1,
                    ref = EntityRef(kind, id)
                )
            }
        }.toList()

    /** The token starting exactly at [index], for the renderer's single pass. */
    fun parseAt(text: String, index: Int): MentionToken? {
        val match = tokenPattern.matchAt(text, index) ?: return null
        val kind = EntityKind.fromWire(match.groupValues[1]) ?: return null
        val id = match.groupValues[2]
        if (id.isBlank()) return null
        return MentionToken(index, match.range.last + 1, EntityRef(kind, id))
    }

    /** The token covering [offset] (either edge counts, for a caret). */
    fun at(text: String, offset: Int): MentionToken? =
        findAll(text).firstOrNull { offset in it.start..it.end }

    /**
     * [text] with tokens replaced for plain reading (export, preview body,
     * search snippets): `@<label>` when [labelFor] resolves the target,
     * `@<kind>` when it does not. The stored text is never changed.
     */
    fun plainText(text: String, labelFor: (EntityRef) -> String? = { null }): String {
        val tokens = findAll(text)
        if (tokens.isEmpty()) return text
        val out = StringBuilder(text.length)
        var cursor = 0
        for (token in tokens) {
            out.append(text, cursor, token.start)
            out.append('@').append(labelFor(token.ref) ?: token.ref.kind.wire)
            cursor = token.end
        }
        out.append(text, cursor, text.length)
        return out.toString()
    }

    /**
     * Deleting part of a token deletes the token whole: a backspace that
     * would leave `[[ref:note:…]` litter behind instead removes the
     * mention (and one following space, the one insertion added). Returns
     * the edit for [previous] -> [next] when [next] is [previous] minus a
     * range touching a token, else null (the deletion stands as typed).
     */
    fun deletionEdit(previous: String, next: String): TextEdit? {
        if (next.length >= previous.length) return null
        var prefix = 0
        while (prefix < next.length && previous[prefix] == next[prefix]) prefix++
        var suffix = 0
        while (suffix < next.length - prefix &&
            previous[previous.length - 1 - suffix] == next[next.length - 1 - suffix]
        ) {
            suffix++
        }
        val removedStart = prefix
        val removedEnd = previous.length - suffix
        if (removedEnd <= removedStart) return null
        val touched = findAll(previous).filter { token ->
            removedStart < token.end && token.start < removedEnd
        }
        if (touched.isEmpty()) return null
        // The whole span from the first touched token to the last, widened
        // to cover whatever else the deletion took with it.
        var start = minOf(removedStart, touched.first().start)
        var end = maxOf(removedEnd, touched.last().end)
        // Swallow the single space insertion put after the token, when the
        // deletion started inside/at the token and that space survives.
        if (end < previous.length && previous[end] == ' ' &&
            removedStart >= touched.first().start
        ) {
            end++
        }
        val result = previous.removeRange(start, end)
        return TextEdit(result, start, start)
    }
}

/** One pickable mention target, as the @ menu shows it. */
data class MentionCandidate(
    val ref: EntityRef,
    val title: String,
    val subtitle: String = "",
    val imageUri: String = ""
)

/**
 * What a mention preview shows. [unavailable] is the honest state for a
 * target that cannot be found here; title/body are then empty and the UI
 * says so instead of inventing content.
 */
data class MentionPreview(
    val ref: EntityRef,
    val title: String = "",
    val subtitle: String = "",
    val body: String = "",
    val imageUri: String = "",
    val unavailable: Boolean = false,
    /** Theme previews: the theme's colours as `#RRGGBB`, in paint order. */
    val colors: List<String> = emptyList()
) {
    companion object {
        fun unavailable(ref: EntityRef): MentionPreview =
            MentionPreview(ref = ref, unavailable = true)
    }
}

/**
 * The data side of mentions: search targets of one kind, resolve one
 * reference to its current preview. Implemented in `data/` over the same
 * DAOs Related Items uses; the editor never queries tables itself.
 */
interface MentionResolver {
    suspend fun search(kind: EntityKind, query: String): List<MentionCandidate>

    /** Current preview for [ref], or an unavailable preview — never null. */
    suspend fun resolve(ref: EntityRef): MentionPreview
}
