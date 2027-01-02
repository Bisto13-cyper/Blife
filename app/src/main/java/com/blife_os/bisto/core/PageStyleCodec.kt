package com.blife_os.bisto.core

import com.blife_os.bisto.data.prefs.Preferences.PageStyle

/**
 * Reads a page style out of whatever the settings store holds, without ever throwing.
 *
 * An older build wrote the lettering under the same key as the text size, so a string can sit
 * where a number is expected. Reading that as a number is what crashed the notes and ideas
 * editors the moment a font, text colour or page colour was touched. Every value is type-checked
 * here, and anything that is not what it should be falls back instead of throwing.
 */
object PageStyleCodec {

    fun decode(values: Map<String, *>, key: String, fallback: PageStyle): PageStyle {
        fun text(name: String, or: String): String =
            (values["${key}_$name"] as? String)?.takeIf { it.isNotBlank() } ?: or

        fun number(name: String, or: Float): Float =
            (values["${key}_$name"] as? Float)?.takeIf { it.isFinite() && it > 0f } ?: or

        val palette = (values["${key}_palette"] as? String)
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.takeIf { it.isNotEmpty() }
            ?: fallback.palette

        return PageStyle(
            ink = text("ink", fallback.ink),
            fontSp = number("size", fallback.fontSp),
            palette = palette,
            paper = text("paper", fallback.paper),
            font = text("lettering", fallback.font)
        )
    }
}
