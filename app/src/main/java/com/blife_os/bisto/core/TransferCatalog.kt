package com.blife_os.bisto.core

/**
 * What can be sent between two Blife users, as sections with their own children (spec 9.5).
 *
 * The list is deliberately a tree and not a flat list of everything: a section opens to show its
 * children and closes to hide them, and its checkbox means all of them or none of them, with a
 * third state when only some are picked. Secrets are never part of Select All: a child marked
 * sensitive stays unselected until it is picked on its own, which the spec requires and which the
 * transfer flow never bypasses.
 */
object TransferCatalog {

    enum class Tri { NONE, SOME, ALL }

    data class Child(
        val id: String,
        val label: String,
        val available: Boolean = true,
        /** Never included by Select All, and never sent without being picked by name. */
        val sensitive: Boolean = false
    )

    data class Category(
        val id: String,
        val label: String,
        val children: List<Child>,
        val available: Boolean = true
    )

    // Category ids
    const val NOTES = "notes"
    const val IDEAS = "ideas"
    const val PERSONS = "persons"
    const val ROADMAPS = "roadmaps"
    const val THEMES = "themes"
    const val OTHER = "other"

    val categories: List<Category> = listOf(
        Category(
            NOTES, "Notes",
            listOf(
                Child("notes.all", "All notes"),
                Child("notes.folders", "Folders"),
                Child("notes.attachments", "Attachments"),
                Child("notes.quick", "Quick notes"),
                Child("notes.vault", "Vault entries", sensitive = true)
            )
        ),
        Category(
            IDEAS, "Ideas",
            listOf(
                Child("ideas.all", "All ideas"),
                Child("ideas.categories", "Categories"),
                Child("ideas.attachments", "Attachments")
            )
        ),
        Category(
            PERSONS, "Persons",
            listOf(
                Child("persons.contacts", "Contacts"),
                Child("persons.relationships", "Relationships"),
                Child("persons.groups", "Groups")
            )
        ),
        Category(
            ROADMAPS, "Roadmaps",
            listOf(
                Child("roadmaps.all", "All roadmaps"),
                Child("roadmaps.blueprint", "Blueprint"),
                Child("roadmaps.progress", "Progress data"),
                Child("roadmaps.assets", "Roadmap pictures")
            )
        ),
        Category(
            THEMES, "Themes",
            listOf(
                Child("themes.custom", "Custom themes"),
                Child("themes.backgrounds", "Backgrounds"),
                Child("themes.assets", "Theme pictures")
            )
        ),
        Category(
            OTHER, "Other data",
            listOf(
                Child("other.favorites", "Favorites"),
                Child("other.files", "Files"),
                Child("other.settings", "Settings")
            )
        )
    )

    /** Which categories have a working export and import today. The rest are shown disabled. */
    val supported: Set<String> = setOf(NOTES, IDEAS, PERSONS, ROADMAPS)

    fun child(id: String): Child? = categories.flatMap { it.children }.firstOrNull { it.id == id }

    fun categoryOf(childId: String): Category? =
        categories.firstOrNull { category -> category.children.any { it.id == childId } }

    fun availableChildren(category: Category): List<Child> =
        category.children.filter { it.available && supported.contains(category.id) }

    fun state(selected: Set<String>, category: Category): Tri {
        val children = availableChildren(category)
        if (children.isEmpty()) return Tri.NONE
        val picked = children.count { it.id in selected }
        return when (picked) {
            0 -> Tri.NONE
            children.size -> Tri.ALL
            else -> Tri.SOME
        }
    }

    /** Ticking a section takes its children; unticking it, or a partial state, clears them. */
    fun toggleCategory(selected: Set<String>, category: Category): Set<String> {
        val children = availableChildren(category)
        return when (state(selected, category)) {
            Tri.ALL -> selected - children.map { it.id }.toSet()
            else -> selected + children.map { it.id }
        }
    }

    fun toggleChild(selected: Set<String>, childId: String): Set<String> =
        if (childId in selected) selected - childId else selected + childId

    /** Select All means every available child that is not sensitive. */
    fun selectAll(selected: Set<String> = emptySet()): Set<String> =
        selected + categories
            .filter { supported.contains(it.id) }
            .flatMap { availableChildren(it) }
            .filterNot { it.sensitive }
            .map { it.id }

    fun deselectAll(): Set<String> = emptySet()

    /** What will actually be sent: picked, available, and in a supported category. */
    fun effective(selected: Set<String>): Set<String> =
        selected.filter { id ->
            val child = child(id) ?: return@filter false
            val category = categoryOf(id) ?: return@filter false
            child.available && supported.contains(category.id)
        }.toSet()

    fun sensitiveSelected(selected: Set<String>): Set<String> =
        effective(selected).filter { child(it)?.sensitive == true }.toSet()
}
