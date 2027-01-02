package com.blife_os.bisto.core

/**
 * A relationship tag: what this person is to him. The name is what he types, the colour is one of
 * a small fixed set so two tags never look almost the same, and the pair is stored on its own row.
 */
data class RelationTag(val name: String, val colour: String = RelationTags.COLOURS.first())

/** Why a tag name cannot be used, or null when it can. */
enum class TagProblem { EMPTY, DUPLICATE }

object RelationTags {

    /**
     * The colours a tag can wear. Eight, all readable on both a dark and a light ground, so a tag
     * never turns into a smudge. The first one is the default for a new tag.
     */
    val COLOURS: List<String> = listOf(
        "#7AA2FF", "#57C88A", "#E7B24B", "#FF6B6B",
        "#C792EA", "#4FC3F7", "#F48FB1", "#B0BEC5"
    )

    /** A name with the stray spaces and the leading hash taken off, which is how it is stored. */
    fun clean(name: String): String = name.trim().trimStart('#').trim()

    /**
     * Null when [name] can be used. Names are compared without case and without a leading hash,
     * because "Family" and "family" are the same relationship and he should not end up with both.
     */
    fun problem(name: String, existing: List<String>): TagProblem? {
        val clean = clean(name)
        if (clean.isEmpty()) return TagProblem.EMPTY
        if (existing.any { clean(it).equals(clean, ignoreCase = true) }) return TagProblem.DUPLICATE
        return null
    }

    /**
     * The colour to store: any valid colour from the shared picker is kept
     * exactly as chosen; only an unreadable value falls back to the first
     * ready-made colour.
     */
    fun colourOf(value: String?): String =
        BlifeColor.normalize(value) ?: COLOURS.first()

    /** The next colour along, so a row of new tags does not come out all the same colour. */
    fun nextColour(used: List<String>): String =
        COLOURS.firstOrNull { candidate -> used.none { colourOf(it) == candidate } } ?: COLOURS.first()

    /** One line for a card: "family · work". Empty when there are no tags. */
    fun label(names: List<String>): String = names.filter { it.isNotBlank() }.joinToString(" · ")
}
