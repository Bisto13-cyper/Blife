package com.blife_os.bisto.core

/**
 * How the sheet shelf is laid out once sheets can be grouped.
 *
 * Ungrouped sheets come first, then one section per group in the order he made them. A sheet whose
 * group no longer exists shows up as ungrouped rather than vanishing, and a group with nothing in
 * it still shows, so an empty group he just made is visible instead of looking like it failed.
 */
data class SheetSection(
    val groupId: Long,
    val title: String,
    val sheetIds: List<Long>
)

object SheetGroups {

    const val NO_GROUP = 0L

    /** A name is usable when it is not blank and no other group already uses it. */
    fun nameProblem(name: String, existing: List<Pair<Long, String>>, selfId: Long = 0L): GroupNameProblem? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> GroupNameProblem.EMPTY
            trimmed.length > 40 -> GroupNameProblem.TOO_LONG
            existing.any { it.first != selfId && it.second.equals(trimmed, ignoreCase = true) } ->
                GroupNameProblem.DUPLICATE
            else -> null
        }
    }

    /**
     * The shelf: ungrouped sheets in their own order, then every group with the sheets that point
     * at it. A sheet pointing at a group that is gone is treated as ungrouped.
     */
    fun arrange(
        sheets: List<Pair<Long, Long>>,
        groups: List<Pair<Long, String>>
    ): List<SheetSection> {
        val known = groups.map { it.first }.toSet()
        val ungrouped = sheets.filter { it.second == NO_GROUP || it.second !in known }.map { it.first }
        val sections = mutableListOf<SheetSection>()
        if (ungrouped.isNotEmpty()) {
            sections += SheetSection(NO_GROUP, "", ungrouped)
        }
        groups.forEach { (id, name) ->
            sections += SheetSection(id, name, sheets.filter { it.second == id }.map { it.first })
        }
        return sections
    }

    /** What making or renaming a group produced, so the screen can say it plainly. */
    sealed interface NameResult {
        data class Made(val name: String) : NameResult
        data class Refused(val reason: Refusal) : NameResult
    }

    enum class Refusal { EMPTY, TOO_LONG, DUPLICATE }
}

enum class GroupNameProblem { EMPTY, TOO_LONG, DUPLICATE }
