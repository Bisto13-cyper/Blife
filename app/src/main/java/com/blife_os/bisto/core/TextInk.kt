package com.blife_os.bisto.core

/**
 * The colour the whole page is written in. "Auto" is the default and is not a colour: it asks
 * [Contrast] what can be read on the page's own ground, so black text on a black page cannot
 * happen even if the theme changes under it.
 */
enum class TextInk(val key: String, val argb: Long) {
    AUTO("auto", 0L),
    WHITE("white", 0xFFFFFFFFL),
    BLACK("black", 0xFF000000L),
    CREAM("cream", 0xFFF2EADAL),
    AMBER("amber", 0xFFE7B24BL),
    MINT("mint", 0xFF7BE3B0L),
    ROSE("rose", 0xFFF2A0B5L),
    SKY("sky", 0xFF8CC6FFL);

    /**
     * The colour to actually draw on [ground]. An explicit choice is kept when it reads, and lifted
     * towards black or white when it does not, so the words are always visible.
     */
    fun resolve(ground: Long, minimum: Double = Contrast.BODY): Long =
        if (this == AUTO) Contrast.readable(ground) else Contrast.adjust(argb, ground, minimum)

    companion object {
        fun fromKey(key: String): TextInk = entries.firstOrNull { it.key == key } ?: AUTO
    }
}
