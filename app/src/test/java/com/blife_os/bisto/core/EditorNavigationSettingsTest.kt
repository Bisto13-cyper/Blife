package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Step 7 regression gaps for the Notes/Ideas editor spec: settings-scope resolution
 * (global/default/per-page, reset, no-rewrite), tap insertion edges, go-to-page
 * validation edges, duplicate/delete/reorder edges, delimiter-wrap toggling and
 * colour scope edges. The main behaviours are pinned by TapInsertionTest,
 * PageOrderTest, PageDefaultsTest, DelimitersTest and ToolbarFormattingTest;
 * nothing here duplicates those.
 */
class EditorNavigationSettingsTest {

    // ---- settings scope: default change never rewrites existing pages ----

    @Test
    fun changingDefaultsNeverRewritesStoredPageOverrides() {
        val pages = listOf(
            PageOverrides(paper = "grid", background = "#121212", ink = "r", fontSp = 20f, font = "serif"),
            PageOverrides(ink = "b"),
            PageOverrides()
        )
        val before = pages.map { it.copy() }
        val oldDefaults = PageLook(paper = "ruled", ink = "auto", fontSp = 16f, font = "sans")
        val newDefaults = PageLook(
            paper = "dots", background = "#FFF8E1", ink = "g", fontSp = 24f, font = "mono"
        )
        // Resolving every page against the new defaults is a read, not a write:
        // the stored overrides are byte-for-byte what they were.
        pages.forEach { PageDefaults.resolvePageLook(newDefaults, PageOverrides(), it) }
        assertEquals(before, pages)
        // A page that chose everything looks exactly the same after the change.
        assertEquals(
            PageDefaults.resolve(oldDefaults, pages[0]),
            PageDefaults.resolve(newDefaults, pages[0])
        )
        // A page that chose only its ink keeps that ink; only inherited fields follow.
        val partial = PageDefaults.resolve(newDefaults, pages[1])
        assertEquals("b", partial.ink)
        assertEquals("dots", partial.paper)
    }

    @Test
    fun aNewPageStartsFromTheCurrentDefaults() {
        // A new page stores no overrides, so it resolves to whatever the defaults
        // are at the moment it is read — including a background colour.
        val defaults = PageLook(
            paper = "grid", background = "#E3F2FD", ink = "b", fontSp = 18f, font = "serif"
        )
        assertEquals(defaults, PageDefaults.resolve(defaults, PageOverrides()))
        val changed = defaults.copy(paper = "blank", background = null)
        assertEquals(changed, PageDefaults.resolve(changed, PageOverrides()))
    }

    @Test
    fun resetPageToDefaultsClearsEveryOverrideAtOnce() {
        val page = PageOverrides(
            paper = "grid", background = "#121212", ink = "r", fontSp = 20f, font = "mono"
        )
        val reset = PageDefaults.resetAll(page)
        assertEquals(PageOverrides(), reset)
        assertFalse(reset.any)
        assertEquals(emptySet<PageField>(), PageDefaults.overridden(reset))
        // After reset the page inherits through the document layer again.
        val defaults = PageLook(paper = "ruled", ink = "auto", fontSp = 16f, font = "sans")
        val document = PageOverrides(ink = "g", fontSp = 19f)
        val look = PageDefaults.resolvePageLook(defaults, document, reset)
        assertEquals("ruled", look.paper)
        assertEquals("g", look.ink)
        assertEquals(19f, look.fontSp, 0.001f)
        // Resetting an already-inherited page changes nothing.
        assertEquals(PageOverrides(), PageDefaults.resetAll(PageOverrides()))
    }

    @Test
    fun notesWideChoicesSnapStoredValuesToRealOptions() {
        assertEquals(18, NotesSettings.clampMarginDp(18))
        // Spec §2.3C: any margin from 10 to 32, kept as chosen.
        assertEquals(15, NotesSettings.clampMarginDp(15))
        assertEquals(10, NotesSettings.clampMarginDp(2))
        assertEquals(32, NotesSettings.clampMarginDp(500))
        assertEquals(NotesSettings.DEFAULT_MARGIN_DP, NotesSettings.clampMarginDp(0))
        assertEquals(NotesSettings.DEFAULT_MARGIN_DP, NotesSettings.clampMarginDp(-4))
        assertEquals(1.5f, NotesSettings.clampLineSpacing(1.5f), 0.001f)
        assertEquals(1.75f, NotesSettings.clampLineSpacing(1.7f), 0.001f)
        assertEquals(2.0f, NotesSettings.clampLineSpacing(9f), 0.001f)
        assertEquals(
            NotesSettings.DEFAULT_LINE_SPACING,
            NotesSettings.clampLineSpacing(Float.NaN), 0.001f
        )
        assertEquals(
            NotesSettings.DEFAULT_LINE_SPACING,
            NotesSettings.clampLineSpacing(0f), 0.001f
        )
    }

    @Test
    fun storageSizesAreHonestAtTheBoundaries() {
        assertEquals("0 B", NotesSettings.formatBytes(0))
        assertEquals("0 B", NotesSettings.formatBytes(-50))
        assertEquals("512 B", NotesSettings.formatBytes(512))
        assertEquals("1.0 KB", NotesSettings.formatBytes(1024))
        assertEquals("1.5 KB", NotesSettings.formatBytes(1536))
        assertEquals("1.0 MB", NotesSettings.formatBytes(1024L * 1024))
        assertEquals("2.5 GB", NotesSettings.formatBytes(2684354560L))
    }

    // ---- tap insertion edges ----

    @Test
    fun tapsOutsideThePageStillMapToTheNearestLogicalEnd() {
        val page = listOf(
            BlockTapBounds(top = 100f, bottom = 200f),
            BlockTapBounds(top = 220f, bottom = 320f)
        )
        // Above everything (even negative) is the beginning, below is the end.
        assertEquals(TapInsertion.InsertBlock(0), TapInsertionResolver.resolve(-50f, page))
        assertEquals(
            TapInsertion.InsertBlock(0),
            TapInsertionResolver.resolve(Float.NEGATIVE_INFINITY, page)
        )
        assertEquals(TapInsertion.InsertBlock(2), TapInsertionResolver.resolve(10_000f, page))
        assertEquals(
            TapInsertion.InsertBlock(2),
            TapInsertionResolver.resolve(Float.POSITIVE_INFINITY, page)
        )
    }

    @Test
    fun aBlankNeighbourWinsOverAnObjectNeighbour() {
        // Gap between a blank text block and an image: focus the blank, never the image.
        val page = listOf(
            BlockTapBounds(top = 0f, bottom = 40f, isBlank = true),
            BlockTapBounds(top = 100f, bottom = 300f, isObject = true)
        )
        assertEquals(TapInsertion.FocusBlock(0), TapInsertionResolver.resolve(70f, page))
        // Gap between an image and a blank block below it: same rule from the other side.
        val flipped = listOf(
            BlockTapBounds(top = 0f, bottom = 200f, isObject = true),
            BlockTapBounds(top = 260f, bottom = 300f, isBlank = true)
        )
        assertEquals(TapInsertion.FocusBlock(1), TapInsertionResolver.resolve(230f, flipped))
    }

    @Test
    fun aSingleWrittenBlockInsertsAroundItself() {
        val page = listOf(BlockTapBounds(top = 100f, bottom = 200f))
        assertEquals(TapInsertion.InsertBlock(0), TapInsertionResolver.resolve(50f, page))
        assertEquals(TapInsertion.None, TapInsertionResolver.resolve(150f, page))
        assertEquals(TapInsertion.InsertBlock(1), TapInsertionResolver.resolve(250f, page))
    }

    // ---- go-to-page validation edges ----

    @Test
    fun goToPageRejectsMixedAndZeroDigitForms() {
        assertNull(PageOrder.goToIndex("٠", 3)) // Arabic-Indic zero names no page
        assertNull(PageOrder.goToIndex("٢a", 3))
        assertNull(PageOrder.goToIndex("2 3", 3))
        assertNull(PageOrder.goToIndex("٢.٥", 3))
        assertNull(PageOrder.goToIndex("1", -1))
        // Surrounding space and multi-digit Arabic numbers still work.
        assertEquals(1, PageOrder.goToIndex(" ٢ ", 5))
        assertEquals(11, PageOrder.goToIndex("١٢", 20))
        assertEquals(11, PageOrder.goToIndex("۱۲", 20))
    }

    // ---- duplicate / delete / reorder edges ----

    @Test
    fun duplicateDeleteAndMoveRefuseOutOfRangeIndexes() {
        val pages = listOf("a", "b", "c")
        assertEquals(pages, PageOrder.duplicated(pages, -1))
        assertEquals(pages, PageOrder.removed(pages, -1))
        assertEquals(pages, PageOrder.removed(pages, 3))
        assertEquals(pages, PageOrder.moved(pages, -1, 1))
        assertEquals(pages, PageOrder.moved(pages, 1, -1))
        assertEquals(pages, PageOrder.moved(pages, 1, 3))
        // Duplicating the last page appends the copy at the end.
        assertEquals(listOf("a", "b", "c", "c"), PageOrder.duplicated(pages, 2))
        // Empty lists stay empty and never crash.
        assertEquals(emptyList<String>(), PageOrder.duplicated(emptyList<String>(), 0))
        assertEquals(emptyList<String>(), PageOrder.removed(emptyList<String>(), 0))
        assertEquals(emptyList<String>(), PageOrder.moved(emptyList<String>(), 0, 0))
    }

    @Test
    fun currentIndexAfterDeleteAndMoveIsAlwaysValid() {
        // Nonsense inputs are clamped to a real page, never an invalid index.
        assertEquals(1, PageOrder.indexAfterDelete(countBefore = 3, deletedIndex = 9, currentIndex = 9))
        assertEquals(0, PageOrder.indexAfterDelete(countBefore = 0, deletedIndex = 0, currentIndex = 0))
        assertEquals(2, PageOrder.indexAfterMove(count = 3, currentIndex = 9, from = 0, to = 1))
        assertEquals(0, PageOrder.indexAfterMove(count = 0, currentIndex = 0, from = 0, to = 0))
        // Deleting the last page while reading the first keeps the first current.
        assertEquals(0, PageOrder.indexAfterDelete(countBefore = 4, deletedIndex = 3, currentIndex = 0))
    }

    // ---- delimiter wrap toggling ----

    @Test
    fun wrappingAnAlreadyWrappedSelectionTakesTheMarkersOff() {
        // Selection is the word inside the markers.
        val inside = RichText.wrapSelection("a **bold** word", 4, 8, "**")!!
        assertEquals("a bold word", inside.text)
        assertEquals("bold", inside.text.substring(inside.selectionStart, inside.selectionEnd))
        // Selection includes the markers themselves.
        val including = RichText.wrapSelection("a **bold** word", 2, 10, "**")!!
        assertEquals("a bold word", including.text)
        assertEquals("bold", including.text.substring(including.selectionStart, including.selectionEnd))
    }

    @Test
    fun wrapSelectionClampsAndHandlesReversedSelections() {
        val reversed = RichText.wrapSelection("one two", 7, 4, "*")!!
        assertEquals("one *two*", reversed.text)
        assertEquals("two", reversed.text.substring(reversed.selectionStart, reversed.selectionEnd))
        val clamped = RichText.wrapSelection("one", -5, 99, "**")!!
        assertEquals("**one**", clamped.text)
        assertNull(RichText.wrapSelection("one", 2, 2, "**"))
        assertNull(RichText.wrapSelection("", 0, 0, "**"))
    }

    @Test
    fun delimiterWrapAtTextBoundariesKeepsContent() {
        val start = Delimiters.wrap("word rest", 0, 4, Delimiters.Pair("\"", "\""))
        assertEquals("\"word\" rest", start.text)
        val end = Delimiters.wrap("rest word", 5, 9, Delimiters.Pair("(", ")"))
        assertEquals("rest (word)", end.text)
        assertEquals("word", end.text.substring(end.selectionStart, end.selectionEnd))
    }

    // ---- colour scope edges ----

    @Test
    fun paintingAcrossRunsColoursOnlyTheSelection() {
        val text = "[[r]]one[[/]] two [[b]]three[[/]]"
        val start = text.indexOf("two")
        val edit = NoteInkMarkup.paint(text, start, start + 3, NoteInk.GREEN)!!
        // The neighbouring runs keep their colours; only "two" gained one.
        assertEquals(
            listOf(NoteInk.RED, NoteInk.GREEN, NoteInk.BLUE),
            NoteInkMarkup.runs(edit.text).map { it.ink }
        )
        assertEquals("one two three", NoteInkMarkup.visible(edit.text))
        assertEquals("two", edit.text.substring(edit.selectionStart, edit.selectionEnd))
    }

    @Test
    fun clearingUncolouredTextChangesNothing() {
        val edit = NoteInkMarkup.clear("plain words", 0, 5)
        assertEquals("plain words", edit.text)
        assertEquals("plain", edit.text.substring(edit.selectionStart, edit.selectionEnd))
        assertTrue(NoteInkMarkup.runs(edit.text).isEmpty())
    }

    @Test
    fun paintingAtTextBoundariesStaysInsideTheText() {
        val whole = NoteInkMarkup.paint("word", 0, 4, NoteInk.RED)!!
        assertEquals("[[r]]word[[/]]", whole.text)
        val caretAtEnd = NoteInkMarkup.paintCaret("word", 4, NoteInk.BLUE)
        val typed = caretAtEnd.text.substring(0, caretAtEnd.selectionStart) + "s" +
            caretAtEnd.text.substring(caretAtEnd.selectionStart)
        assertEquals("words", NoteInkMarkup.visible(typed))
        assertEquals(NoteInk.BLUE, NoteInkMarkup.runs(typed).single().ink)
    }
}
