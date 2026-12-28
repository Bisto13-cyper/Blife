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

        /**
         * The colour a stored ink value draws on [ground]. The value is one
         * of the legacy keys above, `auto`, or — since the shared Color
         * Picker — any `#RRGGBB` the user chose. An explicit colour is kept
         * exactly as chosen (spec §5.3: warn about contrast, never silently
         * replace); only `auto` and the legacy keys are lifted for
         * readability, as they always were. Junk falls back to `auto`.
         */
        fun resolveValue(value: String?, ground: Long): Long {
            val clean = value?.trim().orEmpty()
            BlifeColor.argb(clean)?.let { return it }
            return fromKey(clean).resolve(ground)
        }

        /** The stored value as a picker colour, or null for auto/legacy keys. */
        fun hexOfValue(value: String?): String? = BlifeColor.normalize(value)
    }
}
