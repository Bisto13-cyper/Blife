package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.IdeaStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Notes settings / Todo / Ideas-archive specification's pure rules:
 * exact choice sets, three-scope resolution for the new fields, theme
 * scopes, todo defaults that never rewrite existing lists, and the Done
 * archive as a status change that preserves everything.
 */
class NotesSettingsSpecTest {

    @Test
    fun exactChoiceSetsFromTheSpec() {
        assertEquals(
            listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f),
            NotesSettings.lineSpacingChoices
        )
        assertEquals((12..20).toList(), NotesSettings.textSizeChoices)
        assertEquals(10, NotesSettings.clampMarginDp(3))
        assertEquals(32, NotesSettings.clampMarginDp(99))
        assertEquals(15, NotesSettings.clampMarginDp(15))
        assertEquals(NotesSettings.DEFAULT_MARGIN_DP, NotesSettings.clampMarginDp(0))
        assertEquals(12, NotesSettings.clampTextSize(4f))
        assertEquals(20, NotesSettings.clampTextSize(28f))
        assertEquals(16, NotesSettings.clampTextSize(Float.NaN))
    }

    @Test
    fun newLookFieldsResolveThroughTheThreeScopes() {
        val defaults = PageLook(
            marginColor = "#111111",
            backgroundImage = "images/default.jpg",
            alignment = BlockAlign.CENTER.name
        )
        val page = PageOverrides(marginColor = "#222222")
        val resolved = PageDefaults.resolvePageLook(defaults, PageOverrides(), page)
        assertEquals("#222222", resolved.marginColor)
        // Untouched fields still inherit; a default change reaches them.
        assertEquals("images/default.jpg", resolved.backgroundImage)
        assertEquals(BlockAlign.CENTER.name, resolved.alignment)
        assertEquals(
            setOf(PageField.MARGIN_COLOR),
            PageDefaults.overridden(page)
        )
        val reset = PageDefaults.reset(page, PageField.MARGIN_COLOR)
        assertFalse(reset.any)
        assertEquals(
            "#111111",
            PageDefaults.resolvePageLook(defaults, PageOverrides(), reset).marginColor
        )
    }

    @Test
    fun sectionThemesSaveRenameDuplicateDeleteAndRoundTrip() {
        var saved = emptyList<NotesTheme>()
        val theme = NotesTheme(
            name = "Sand Notes",
            look = PageLook(background = "#F5EFE0", ink = "#332211", marginColor = "#E8DCC0"),
            externalColor = "#14110C",
            toolbarColor = "#1D1811",
            lineSpacing = 1.75f
        )
        saved = NotesThemes.withSaved(saved, theme)
        saved = NotesThemes.duplicated(saved, "Sand Notes")
        assertEquals(listOf("Sand Notes", "Sand Notes 2"), saved.map { it.name })
        saved = NotesThemes.renamed(saved, "Sand Notes 2", "Sand Notes")
        assertEquals("Sand Notes 2", saved[1].name)
        saved = NotesThemes.without(saved, "Sand Notes 2")
        assertEquals(1, saved.size)
        assertEquals(saved, NotesThemes.decodeSaved(NotesThemes.encodeSaved(saved)))
        assertEquals(listOf(theme), NotesThemes.decodeFile(NotesThemes.encode(theme)))
        assertTrue(NotesThemes.isThemeFile(NotesThemes.encode(theme)))
        assertFalse(NotesThemes.isThemeFile("{\"kind\":\"blife.look\"}"))
        assertTrue(NotesThemes.decodeFile("junk").isEmpty())
        assertEquals(
            LookNameProblem.TAKEN,
            NotesThemes.nameProblem("sand notes", saved)
        )
    }

    @Test
    fun globalThemeAppliedToNotesMapsOnlyNotesValues() {
        val mapped = NotesThemes.fromLook(Looks.presets.first { it.name == "Sand" })
        assertEquals("#14110C", mapped.externalColor)
        assertEquals("#1D1811", mapped.look.background)
        assertEquals("#F3EDE2", mapped.look.ink)
        assertEquals("#14110C", mapped.look.marginColor)
    }

    @Test
    fun todoDefaultsRoundTripAndSanitise() {
        val defaults = TodoDefaults(
            marker = TodoMarker.CIRCLE,
            textColor = "#2244ff",
            completedStyle = TodoCompletedStyle.DIM,
            taskSpacingDp = 99,
            sort = TodoSort.COMPLETED_LAST,
            remindersEnabled = true,
            reminderPreset = TodoReminderPreset.TOMORROW_MORNING
        )
        val decoded = TodoDefaultsCodec.decode(TodoDefaultsCodec.encode(defaults))
        assertEquals(TodoMarker.CIRCLE, decoded.marker)
        assertEquals("#2244FF", decoded.textColor)
        assertEquals(TodoDefaults.MAX_SPACING_DP, decoded.taskSpacingDp)
        assertEquals(TodoDefaults(), TodoDefaultsCodec.decode("junk"))
        val lists = mapOf("uuid-1" to defaults, "uuid-2" to TodoDefaults())
        val decodedLists = TodoDefaultsCodec.decodeLists(TodoDefaultsCodec.encodeLists(lists))
        assertEquals(setOf("uuid-1", "uuid-2"), decodedLists.keys)
        assertEquals(TodoMarker.CIRCLE, decodedLists.getValue("uuid-1").marker)
    }

    @Test
    fun todoReminderPresetsAndSorting() {
        val startOfDay = 1_700_000_000_000L
        val off = TodoDefaults(reminderPreset = TodoReminderPreset.TODAY_EVENING)
        assertNull(TodoDefaultsCodec.reminderAt(off, startOfDay, startOfDay))
        val on = off.copy(remindersEnabled = true)
        val evening = TodoDefaultsCodec.reminderAt(on, startOfDay, startOfDay)!!
        assertTrue(evening > startOfDay)
        // Already past this evening: rolls to tomorrow, never fires at once.
        val late = TodoDefaultsCodec.reminderAt(on, evening + 1000, startOfDay)!!
        assertEquals(evening + 24L * 60 * 60 * 1000, late)
        val tasks = listOf("a" to true, "b" to false, "c" to true, "d" to false)
        assertEquals(
            listOf("b", "d", "a", "c"),
            TodoDefaultsCodec.sorted(tasks, TodoSort.COMPLETED_LAST) { it.second }
                .map { it.first }
        )
        assertEquals(tasks, TodoDefaultsCodec.sorted(tasks, TodoSort.MANUAL) { it.second })
    }

    @Test
    fun doneArchivePreservesAndRestores() {
        val idea = IdeaLike(
            id = 7, title = "Trip", body = "words",
            status = IdeaStatus.STARTED, createdAt = 100L, updatedAt = 200L
        )
        val done = IdeaWorkflows.movedToDone(idea, nowMillis = 300L)
        assertEquals(IdeaStatus.DONE, done.status)
        assertEquals(300L, done.completedAt)
        assertEquals("STARTED", done.statusBeforeDone)
        assertEquals(100L, done.createdAt)
        assertEquals("words", done.body)
        // Moving again keeps the original completion date.
        assertEquals(300L, IdeaWorkflows.movedToDone(done, 400L).completedAt)
        val restored = IdeaWorkflows.restored(done, nowMillis = 500L)
        assertEquals(IdeaStatus.STARTED, restored.status)
        assertNull(restored.completedAt)
        // Legacy DONE with no recorded origin restores to IDEA.
        val legacy = idea.copy(status = IdeaStatus.DONE)
        assertEquals(IdeaStatus.IDEA, IdeaWorkflows.restored(legacy, 500L).status)
        // Active and archive partition the shelf; archive searches.
        val shelf = listOf(idea, done.copy(id = 8, title = "Other"), legacy.copy(id = 9))
        assertEquals(listOf(7L), IdeaWorkflows.active(shelf).map { it.id })
        assertEquals(listOf(8L, 9L), IdeaWorkflows.archived(shelf).map { it.id })
        assertEquals(
            listOf(8L),
            IdeaWorkflows.searchArchive(shelf, "other").map { it.id }
        )
    }

    @Test
    fun toolbarOrderIsTheUsersOwn() {
        val stored = EditorToolbarModel.decode("redo,bold,colour", EditorToolbarModel.notesDefault)
        assertEquals(
            listOf(EditorAction.REDO, EditorAction.BOLD, EditorAction.COLOUR),
            stored
        )
        val moved = EditorToolbarModel.move(stored, 0, 2)
        assertEquals(
            listOf(EditorAction.BOLD, EditorAction.COLOUR, EditorAction.REDO),
            moved
        )
        assertEquals(stored, EditorToolbarModel.move(stored, 0, 99))
        // Toggling a tool back on appends; the arranged order is not reshuffled.
        val toggled = EditorToolbarModel.toggle(moved - EditorAction.BOLD, EditorAction.BOLD)
        assertEquals(EditorAction.BOLD, toggled.last())
        // Alignment is still always drawn, at its default-strip place.
        val drawn = EditorToolbarModel.editingOnly(listOf(EditorAction.BOLD, EditorAction.UNDO))
        assertEquals(
            listOf(
                EditorAction.ALIGN, EditorAction.BOLD,
                EditorAction.INDENT, EditorAction.OUTDENT, EditorAction.UNDO
            ),
            drawn
        )
    }

    @Test
    fun themeCategoriesOrganiseWithoutTouchingThemes() {
        val sand = NotesTheme(name = "Sand", category = "Warm")
        val sea = NotesTheme(name = "Sea", category = "Cool")
        val plain = NotesTheme(name = "Plain")
        var saved = listOf(sand, sea, plain)
        var created = NotesThemes.withCategory(emptyList(), "Warm")
        created = NotesThemes.withCategory(created, "warm")
        created = NotesThemes.withCategory(created, "Uncategorized")
        assertEquals(listOf("Warm"), created)
        assertEquals(
            listOf("Uncategorized", "Cool", "Warm"),
            NotesThemes.categories(saved, created)
        )
        assertEquals(
            listOf("Sand"),
            NotesThemes.inCategory(saved, "warm").map { it.name }
        )
        assertEquals(3, NotesThemes.inCategory(saved, null).size)
        // Move between categories; Uncategorized is the default.
        saved = NotesThemes.moved(saved, "Plain", "Cool")
        assertEquals("Cool", saved[2].category)
        saved = NotesThemes.moved(saved, "Plain", "  ")
        assertEquals(NotesThemes.UNCATEGORIZED, saved[2].category)
        // Rename a category everywhere; delete moves themes, never deletes.
        val renamed = NotesThemes.renamedCategory(saved, created, "Warm", "Desert")
        assertEquals("Desert", renamed.first[0].category)
        assertEquals(listOf("Desert"), renamed.second)
        val deleted = NotesThemes.withoutCategory(
            renamed.first, renamed.second, "Desert"
        )
        assertEquals(NotesThemes.UNCATEGORIZED, deleted.first[0].category)
        assertEquals(3, deleted.first.size)
        assertTrue(deleted.second.isEmpty())
        // Uncategorized itself cannot be renamed or deleted away.
        assertEquals(
            deleted,
            NotesThemes.withoutCategory(deleted.first, deleted.second, "Uncategorized")
        )
    }

    @Test
    fun themeCodecCarriesCategoriesAndOldFilesStillDecode() {
        val saved = listOf(
            NotesTheme(
                name = "Sand", category = "Warm",
                look = PageLook(background = "#F5EFE0")
            ),
            NotesTheme(name = "Plain")
        )
        val encoded = NotesThemes.encodeSaved(saved, listOf("Warm", "Empty Cat"))
        assertEquals(saved, NotesThemes.decodeSaved(encoded))
        assertEquals(
            listOf("Empty Cat", "Warm"), NotesThemes.decodeCategories(encoded)
        )
        assertEquals(
            listOf(saved[0]),
            NotesThemes.decodeFile(NotesThemes.encode(saved[0]))
        )
        // A v1 file (no category anywhere) decodes to Uncategorized.
        val old = "{\"kind\":\"blife.notesThemes\",\"version\":1," +
            "\"section\":\"notes\",\"themes\":[{\"name\":\"Old\"," +
            "\"background\":\"#112233\"}]}"
        val decodedOld = NotesThemes.decodeSaved(old)
        assertEquals(1, decodedOld.size)
        assertEquals(NotesThemes.UNCATEGORIZED, decodedOld[0].category)
        assertTrue(NotesThemes.decodeCategories(old).isEmpty())
        // Stored category list round-trips.
        assertEquals(
            listOf("Warm", "Cool"),
            NotesThemes.decodeStoredCategories(
                NotesThemes.encodeCategories(listOf("Warm", "Cool", "warm"))
            )
        )
    }

    @Test
    fun themeStableIdentitySurvivesRenameDuplicateAndOldFiles() {
        var counter = 0
        val mint = { "00000000-0000-4000-8000-%012d".format(++counter) }
        // Pre-identity themes are minted distinct ids; valid ones kept.
        val keptId = "11111111-1111-4111-8111-111111111111"
        val ensured = NotesThemes.ensureIds(
            listOf(
                NotesTheme(name = "Sand"),
                NotesTheme(name = "Sea", stableId = keptId),
                NotesTheme(name = "Copy", stableId = keptId),
                NotesTheme(name = "Bad", stableId = "not-a-uuid")
            ),
            mint
        )
        assertEquals(keptId, ensured[1].stableId)
        assertEquals(4, ensured.map { it.stableId }.distinct().size)
        assertTrue(ensured.all { StableIds.isValid(it.stableId) })
        // Idempotent: ensuring again changes nothing.
        assertEquals(ensured, NotesThemes.ensureIds(ensured, mint))
        // Rename keeps identity; duplicate mints a fresh one.
        val renamed = NotesThemes.renamed(ensured, "Sand", "Dune")
        assertEquals(ensured[0].stableId, renamed[0].stableId)
        val duplicated = NotesThemes.duplicated(ensured, "Sand")
        assertEquals(5, duplicated.size)
        assertTrue(duplicated.last().stableId != ensured[0].stableId)
        assertTrue(StableIds.isValid(duplicated.last().stableId))
        // Save-current over an existing name keeps its identity.
        val overwritten = NotesThemes.withSaved(
            ensured, NotesTheme(name = "Sand", category = "Warm")
        )
        assertEquals(ensured[0].stableId, overwritten[0].stableId)
        // Identity round-trips through the saved-list file (and so
        // through preference backup, which carries the same string).
        assertEquals(
            ensured,
            NotesThemes.decodeSaved(NotesThemes.encodeSaved(ensured))
        )
        // An old file without identity decodes blank, then mints on save.
        val old = "{\"kind\":\"blife.notesThemes\",\"version\":2," +
            "\"section\":\"notes\",\"themes\":[{\"name\":\"Old\"}]}"
        val decodedOld = NotesThemes.decodeSaved(old)
        assertEquals("", decodedOld.single().stableId)
        assertTrue(
            StableIds.isValid(
                NotesThemes.ensureIds(decodedOld, mint).single().stableId
            )
        )
    }

    @Test
    fun scopeAndFilterLogic() {
        assertEquals(
            DocumentSection.IDEAS, DocumentSection.fromOwnerKind("idea")
        )
        assertEquals(
            DocumentSection.NOTES, DocumentSection.fromOwnerKind("note")
        )
        assertEquals(
            listOf(
                PageSettingScope.THIS_PAGE,
                PageSettingScope.ALL_PAGES_IN_DOCUMENT,
                PageSettingScope.NEW_PAGES
            ),
            PageSettingScope.entries
        )
        // Filter is by criteria, Search by text; they stay distinct.
        assertTrue(
            SettingsFiltering.matches(
                SettingsFilter.ALL, SettingsRowKind.COLOR, false
            )
        )
        assertTrue(
            SettingsFiltering.matches(
                SettingsFilter.CHANGED, SettingsRowKind.OTHER, true
            )
        )
        assertFalse(
            SettingsFiltering.matches(
                SettingsFilter.CHANGED, SettingsRowKind.COLOR, false
            )
        )
        assertTrue(
            SettingsFiltering.matches(
                SettingsFilter.COLORS, SettingsRowKind.COLOR, false
            )
        )
        assertFalse(
            SettingsFiltering.matches(
                SettingsFilter.COLORS, SettingsRowKind.BEHAVIOUR, true
            )
        )
        assertTrue(
            SettingsFiltering.matchesSearch("margin", "Margin colour", "Appearance")
        )
        assertTrue(SettingsFiltering.matchesSearch("", "Anything"))
        assertFalse(
            SettingsFiltering.matchesSearch("toolbar", "Margin colour", "Appearance")
        )
    }
}
