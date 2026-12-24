package com.blife_os.bisto.core

/**
 * What the formula editor offers while he types, and what the help screen says.
 *
 * Function names are English whatever the app language is, the way a programming language works;
 * the explanations around them are translated. The list here is the single source for both the
 * slash menu and the help page, so the two can never disagree.
 */
object FormulaHelp {

    /** One function, and how to use it. */
    data class Entry(val name: String, val signature: String, val example: String, val about: String)

    val entries: List<Entry> = listOf(
        Entry(
            name = "SUM",
            signature = "SUM({Column})",
            example = "SUM({Maths}) + SUM({Science})",
            about = "Adds up every number in the columns it is given."
        ),
        Entry(
            name = "AVG",
            signature = "AVG({Column})",
            example = "AVG({Maths})",
            about = "The average of the numbers in the column."
        ),
        Entry(
            name = "COUNT",
            signature = "COUNT({Column})",
            example = "COUNT({Maths})",
            about = "How many cells in the column have a number in them."
        ),
        Entry(
            name = "MIN",
            signature = "MIN({Column})",
            example = "MIN({Maths})",
            about = "The smallest number in the column."
        ),
        Entry(
            name = "MAX",
            signature = "MAX({Column})",
            example = "MAX({Maths})",
            about = "The largest number in the column."
        ),
        Entry(
            name = "IF",
            signature = "IF({Column})",
            example = "IF(SUM({Maths}))",
            about = "Gives the value back when it is not zero, and zero when it is."
        ),
        Entry(
            name = "ROUND",
            signature = "ROUND(number)",
            example = "ROUND(AVG({Maths}))",
            about = "Rounds to the nearest whole number."
        ),
        Entry(
            name = "PERCENT",
            signature = "PERCENT(number)",
            example = "PERCENT(SUM({Maths}))",
            about = "Keeps a value as a percentage of what it is measured against."
        )
    )

    /**
     * What the slash menu shows after a slash was typed: the columns he can reference and the
     * functions, narrowed by whatever he has typed after the slash.
     */
    fun suggestions(typed: String, columns: List<String>): List<String> {
        val needle = typed.trim().lowercase()
        val columnEntries = columns.filter { it.isNotBlank() }
            .map { "{" + it + "}" }
            .filter { needle.isEmpty() || it.lowercase().contains(needle) }
        val functionEntries = entries.map { it.name }
            .filter { needle.isEmpty() || it.lowercase().startsWith(needle) }
        return columnEntries + functionEntries
    }

    /** The whole word the slash menu is replacing, so a suggestion can be put in its place. */
    fun replaceSlash(text: String, caret: Int, suggestion: String): TextEdit {
        val at = caret.coerceIn(0, text.length)
        var start = at
        while (start > 0 && (text[start - 1].isLetterOrDigit() || text[start - 1] == '_' || text[start - 1] == '{' || text[start - 1] == '}')) {
            start--
        }
        if (start > 0 && text[start - 1] == '/') start--
        val next = text.substring(0, start) + suggestion + text.substring(at)
        val end = start + suggestion.length
        return TextEdit(next, end, end)
    }
}
