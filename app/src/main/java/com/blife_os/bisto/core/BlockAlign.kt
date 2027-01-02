package com.blife_os.bisto.core

/**
 * How a text block sits on the page. START is the writing direction's start, so RTL
 * mirrors; JUSTIFY stretches lines to both edges where the renderer supports it.
 */
enum class BlockAlign { START, CENTER, END, JUSTIFY }

/**
 * Paragraph alignment, stored in the block's own data field beside any other child data
 * (an image's scale, a toggle's state) as `align=center` / `align=end`. START is the
 * default and stores nothing, so existing blocks, backups and exports are untouched by a
 * block that was never aligned, and aligning back to START removes the marker again.
 */
object BlockAlignCodec {

    fun parse(data: String): BlockAlign = parseOrNull(data) ?: BlockAlign.START

    /**
     * The block's own alignment, or null when it never chose one — the page's
     * default alignment (spec §2.1I) applies then. An explicit `align=start`
     * marker is a real choice and wins over a non-start page default.
     */
    fun parseOrNull(data: String): BlockAlign? =
        data.split(",")
            .firstOrNull { it.startsWith("align=") }
            ?.removePrefix("align=")
            ?.let { value ->
                BlockAlign.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
            }

    /**
     * [data] with its alignment set to [align], every other part kept exactly
     * as it was. START stores nothing (the historic default) unless
     * [explicitStart] — needed when the page default is not START, so
     * choosing start for this block is recorded instead of falling back.
     */
    fun encode(data: String, align: BlockAlign, explicitStart: Boolean = false): String {
        val kept = data.split(",").filter { it.isNotEmpty() && !it.startsWith("align=") }
        val parts = if (align == BlockAlign.START && !explicitStart) {
            kept
        } else {
            kept + ("align=" + align.name.lowercase())
        }
        return parts.joinToString(",")
    }
}
