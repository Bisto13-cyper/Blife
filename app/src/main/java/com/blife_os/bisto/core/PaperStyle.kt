package com.blife_os.bisto.core

/** What the page is printed on. It only changes the drawing behind the words, never the text. */
enum class PaperStyle(val key: String) {
    BLANK("blank"),
    RULED("ruled"),
    GRID("grid"),
    DOTS("dots");

    companion object {
        fun fromKey(key: String): PaperStyle = entries.firstOrNull { it.key == key } ?: BLANK
    }
}
