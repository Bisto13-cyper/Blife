package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three levels of settings: the document's defaults, a page's own choices, and a bulk change
 * across several pages. The rule that matters is that a page which chose something for itself is
 * never quietly overwritten.
 */
class PageDefaultsTest {

    private val defaults = PageLook(paper = "ruled", background = null, ink = "auto", fontSp = 16f, font = "sans")

    @Test
    fun a_page_with_no_choices_looks_exactly_like_the_default() {
        assertEquals(defaults, PageDefaults.resolve(defaults, PageOverrides()))
    }

    @Test
    fun a_page_choice_wins_over_the_default_for_that_setting_only() {
        val page = PageOverrides(paper = "grid")
        val look = PageDefaults.resolve(defaults, page)
        assertEquals("grid", look.paper)
        assertEquals(defaults.ink, look.ink)
        assertEquals(defaults.fontSp, look.fontSp, 0.001f)
    }

    @Test
    fun changing_a_document_default_reaches_every_page_that_never_overrode_it() {
        val page = PageOverrides(paper = "grid")
        val changed = defaults.copy(ink = "r", fontSp = 19f)
        val look = PageDefaults.resolve(changed, page)
        assertEquals("r", look.ink)
        assertEquals(19f, look.fontSp, 0.001f)
        // The page's own paper is still its own.
        assertEquals("grid", look.paper)
    }

    @Test
    fun the_overridden_fields_are_known_one_by_one() {
        val page = PageOverrides(paper = "dots", fontSp = 20f)
        assertEquals(setOf(PageField.PAPER, PageField.SIZE), PageDefaults.overridden(page))
        assertTrue(page.any)
        assertFalse(PageOverrides().any)
    }

    @Test
    fun resetting_one_setting_puts_it_back_to_inherited_and_leaves_the_rest() {
        val page = PageOverrides(paper = "dots", ink = "b", fontSp = 20f)
        val reset = PageDefaults.reset(page, PageField.INK)
        assertNull(reset.ink)
        assertEquals("dots", reset.paper)
        assertEquals(20f, reset.fontSp!!, 0.001f)
    }

    @Test
    fun a_bulk_change_can_spare_the_pages_that_chose_their_own_value() {
        val pages = listOf(
            1L to PageOverrides(),
            2L to PageOverrides(paper = "grid"),
            3L to PageOverrides()
        )
        assertEquals(listOf(1L, 3L), PageDefaults.targets(pages, PageField.PAPER, PageDefaults.BulkMode.INHERITED_ONLY))
        assertEquals(listOf(1L, 2L, 3L), PageDefaults.targets(pages, PageField.PAPER, PageDefaults.BulkMode.ALL))
    }

    @Test
    fun a_bulk_change_knows_when_it_would_lose_someone_s_choice() {
        val pages = listOf(1L to PageOverrides(), 2L to PageOverrides(ink = "r"))
        assertTrue(PageDefaults.losesCustomisation(pages, PageField.INK))
        assertFalse(PageDefaults.losesCustomisation(pages, PageField.SIZE))
    }

    @Test
    fun a_navigation_direction_and_a_separator_have_safe_defaults() {
        val document = PageDefaults.Document()
        assertEquals(PageNav.HORIZONTAL, document.nav)
        assertEquals(PageSeparator.VERTICAL, document.separator)
    }

    @Test
    fun wide_ruled_paper_is_a_real_paper_style() {
        assertEquals(PaperStyle.WIDE_RULED, PaperStyle.fromKey("wide_ruled"))
        assertEquals(PaperStyle.BLANK, PaperStyle.fromKey("nonsense"))
    }

    @Test
    fun threeLayersResolveFieldByFieldPageThenDocumentThenDefault() {
        val document = PageOverrides(paper = "grid", ink = "b", fontSp = 18f)
        val page = PageOverrides(ink = "r")
        val look = PageDefaults.resolvePageLook(defaults, document, page)
        assertEquals("r", look.ink) // the page's own choice
        assertEquals("grid", look.paper) // the document's, the page never chose
        assertEquals(18f, look.fontSp, 0.001f) // the document's
        assertEquals("sans", look.font) // nobody chose: the module default
    }

    @Test
    fun onePagesOverrideNeverLeaksIntoAnotherPage() {
        val document = PageOverrides(paper = "grid")
        val customised = PageDefaults.resolvePageLook(defaults, document, PageOverrides(paper = "dots", fontSp = 22f))
        val plain = PageDefaults.resolvePageLook(defaults, document, PageOverrides())
        assertEquals("dots", customised.paper)
        assertEquals("grid", plain.paper)
        assertEquals(16f, plain.fontSp, 0.001f)
    }

    @Test
    fun theTwoLayerResolveIsTheThreeLayerOneWithNoDocumentChoices() {
        val page = PageOverrides(paper = "grid", ink = "r")
        assertEquals(
            PageDefaults.resolvePageLook(defaults, PageOverrides(), page),
            PageDefaults.resolve(defaults, page)
        )
    }

    @Test
    fun legacyDocumentInkAndSizeBecomeOverridesOnlyWhenChosen() {
        assertEquals(PageOverrides(), PageOverrides.fromDocument("", 0f))
        assertEquals(PageOverrides(), PageOverrides.fromDocument("  ", -1f))
        val chosen = PageOverrides.fromDocument("b", 19f)
        assertEquals("b", chosen.ink)
        assertEquals(19f, chosen.fontSp!!, 0.001f)
        // And they slot into the middle layer.
        val look = PageDefaults.resolvePageLook(defaults, chosen, PageOverrides())
        assertEquals("b", look.ink)
        assertEquals(19f, look.fontSp, 0.001f)
    }

    // ---- cancellable All-pages applies (settings session) ----

    @Test
    fun documentScopeCancelRestoresEveryPageTheSessionTouched() {
        val undo = DocumentScopeUndo()
        val before = listOf(
            1L to PageOverrides(background = "#111111"),
            2L to PageOverrides(),
            3L to PageOverrides(background = "#333333", ink = "r")
        )
        undo.recordBeforeWrite(before)
        // All-pages background, then a theme's ink+size on top.
        val after = before.map { (id, o) ->
            id to o.copy(background = "#ABCDEF", ink = "b", fontSp = 20f)
        }
        undo.recordBeforeWrite(after) // later writes keep the first snapshot
        val writes = undo.restoreWrites(after)
        assertEquals(
            setOf(
                Triple(1L, PageField.BACKGROUND, "#111111"),
                Triple(1L, PageField.INK, null),
                Triple(1L, PageField.SIZE, null),
                Triple(2L, PageField.BACKGROUND, null),
                Triple(2L, PageField.INK, null),
                Triple(2L, PageField.SIZE, null),
                Triple(3L, PageField.BACKGROUND, "#333333"),
                Triple(3L, PageField.INK, "r"),
                Triple(3L, PageField.SIZE, null)
            ),
            writes.toSet()
        )
    }

    @Test
    fun documentScopeDoneAndUnchangedFieldsWriteNothingBack() {
        val undo = DocumentScopeUndo()
        assertTrue(undo.restoreWrites(listOf(1L to PageOverrides())).isEmpty())
        val pages = listOf(1L to PageOverrides(background = "#111111"))
        undo.recordBeforeWrite(pages)
        // Writing the value a page already has is not a change to undo.
        assertTrue(undo.restoreWrites(pages).isEmpty())
        undo.clear() // Done
        assertFalse(undo.hasSnapshot)
        assertTrue(
            undo.restoreWrites(
                listOf(1L to PageOverrides(background = "#999999"))
            ).isEmpty()
        )
    }

    @Test
    fun documentScopeCancelSkipsPagesDeletedSinceTheSnapshot() {
        val undo = DocumentScopeUndo()
        undo.recordBeforeWrite(
            listOf(
                1L to PageOverrides(background = "#111111"),
                2L to PageOverrides(background = "#222222")
            )
        )
        val writes = undo.restoreWrites(
            listOf(1L to PageOverrides(background = "#ABCDEF"))
        )
        assertEquals(
            listOf(Triple(1L, PageField.BACKGROUND, "#111111")),
            writes
        )
    }

    @Test
    fun lineSpacingOverrideWinsOverSectionDefaultAndInheritsOtherwise() {
        assertEquals(
            1.5f,
            PageDefaults.resolveLineSpacing(1.5f, PageOverrides()),
            0.001f
        )
        assertEquals(
            2.0f,
            PageDefaults.resolveLineSpacing(
                1.5f, PageOverrides(lineSpacing = 2.0f)
            ),
            0.001f
        )
        // A stored value between choices snaps to a real choice.
        assertEquals(
            1.25f,
            PageDefaults.resolveLineSpacing(
                1.5f, PageOverrides(lineSpacing = 1.3f)
            ),
            0.001f
        )
        // Nonsense falls back to the historic spacing, never breaks layout.
        assertEquals(
            NotesSettings.DEFAULT_LINE_SPACING,
            PageDefaults.resolveLineSpacing(Float.NaN, PageOverrides()),
            0.001f
        )
    }

    @Test
    fun headingAndAccentResolvePageOverDefaultAndResetToInherit() {
        val withDefaults = defaults.copy(
            headingScale = 1.15f, accentColor = "#112233"
        )
        val inherited = PageDefaults.resolve(withDefaults, PageOverrides())
        assertEquals(1.15f, inherited.headingScale, 0.001f)
        assertEquals("#112233", inherited.accentColor)
        val page = PageOverrides(headingScale = 0.85f, accentColor = "#445566")
        val own = PageDefaults.resolve(withDefaults, page)
        assertEquals(0.85f, own.headingScale, 0.001f)
        assertEquals("#445566", own.accentColor)
        assertEquals(
            setOf(PageField.HEADING_SIZE, PageField.ACCENT_COLOR),
            PageDefaults.overridden(page)
        )
        val reset = PageDefaults.reset(
            PageDefaults.reset(page, PageField.HEADING_SIZE),
            PageField.ACCENT_COLOR
        )
        assertFalse(reset.any)
        // Default look is the historic rendering: scale 1, no accent.
        assertEquals(1.0f, PageLook().headingScale, 0.001f)
        assertNull(PageLook().accentColor)
        assertEquals(26f, NotesSettings.headingSp(1, 1.0f), 0.001f)
        assertEquals(22f * 1.3f, NotesSettings.headingSp(2, 1.3f), 0.001f)
        assertEquals(
            NotesSettings.DEFAULT_HEADING_SCALE,
            NotesSettings.clampHeadingScale(Float.NaN),
            0.001f
        )
    }

    @Test
    fun documentScopeUndoCoversTheNewPageFields() {
        val undo = DocumentScopeUndo()
        undo.recordBeforeWrite(
            listOf(1L to PageOverrides(lineSpacing = 1.25f))
        )
        val writes = undo.restoreWrites(
            listOf(
                1L to PageOverrides(
                    lineSpacing = 2.0f,
                    headingScale = 1.3f,
                    accentColor = "#000000"
                )
            )
        )
        assertEquals(
            setOf(
                Triple(1L, PageField.LINE_SPACING, "1.25"),
                Triple(1L, PageField.HEADING_SIZE, null),
                Triple(1L, PageField.ACCENT_COLOR, null)
            ),
            writes.toSet()
        )
    }
}
