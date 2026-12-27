package com.blife_os.bisto.core

/** How a text block sits on the page. START is the writing direction's start, so RTL mirrors. */
enum class BlockAlign { START, CENTER, END }

/**
 * Paragraph alignment, stored in the block's own data field beside any other child data
 * (an image's scale, a toggle's state) as `align=center` / `align=end`. START is the
 * default and stores nothing, so existing blocks, backups and exports are untouched by a
 * block that was never aligned, and aligning back to START removes the marker again.
 */
object BlockAlignCodec {

    fun parse(data: String): BlockAlign =
        data.split(",")
            .firstOrNull { it.startsWith("align=") }
            ?.removePrefix("align=")
            ?.let { value ->
                BlockAlign.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
            }
            ?: BlockAlign.START

    /** [data] with its alignment set to [align], every other part kept exactly as it was. */
    fun encode(data: String, align: BlockAlign): String {
        val kept = data.split(",").filter { it.isNotEmpty() && !it.startsWith("align=") }
        val parts = if (align == BlockAlign.START) {
            kept
        } else {
            kept + ("align=" + align.name.lowercase())
        }
        return parts.joinToString(",")
    }
}
