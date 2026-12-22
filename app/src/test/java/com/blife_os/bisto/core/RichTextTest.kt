package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the note editor draws, checked as data instead of by eye. */
class RichTextTest {

    @Test
    fun aHeadingLosesItsHashes() {
        val rendered = RichText.render("# Hello")
        assertEquals("Hello", rendered.text)
        assertEquals(LineKind.HEADING1, rendered.lines.first().kind)
    }

    @Test
    fun theSecondLevelKeepsItsOwnSize() {
        assertEquals(LineKind.HEADING2, RichText.render("## Two").lines.first().kind)
        assertEquals(LineKind.HEADING3, RichText.render("### Three").lines.first().kind)
    }

    @Test
    fun boldIsDrawnWithoutItsStars() {
        val rendered = RichText.render("a **bold** word")
        assertEquals("a bold word", rendered.text)
        val bold = rendered.spans.first { it.kind == SpanKind.BOLD }
        assertEquals("bold", rendered.text.substring(bold.start, bold.end))
    }

    @Test
    fun anOpenMarkerStillStylesTheLine() {
        val rendered = RichText.render("**unfinished")
        assertEquals("unfinished", rendered.text)
        assertEquals(SpanKind.BOLD, rendered.spans.first().kind)
    }

    @Test
    fun aCheckboxBecomesABox() {
        val open = RichText.render("- [ ] milk")
        assertEquals("\u2610 milk", open.text)
        assertEquals(LineKind.CHECK_OPEN, open.lines.first().kind)

        val done = RichText.render("- [x] milk")
        assertEquals("\u2611 milk", done.text)
        assertEquals(LineKind.CHECK_DONE, done.lines.first().kind)
    }

    @Test
    fun aLinkKeepsTheWordsAndHidesTheAddress() {
        val rendered = RichText.render("see [the site](https://example.com) now")
        assertEquals("see the site now", rendered.text)
        val link = rendered.spans.first { it.kind == SpanKind.LINK }
        assertEquals("the site", rendered.text.substring(link.start, link.end))
    }

    @Test
    fun aColouredWordKeepsItsColour() {
        val rendered = RichText.render("a [[r]]red[[/]] word")
        assertEquals("a red word", rendered.text)
        val ink = rendered.spans.first { it.kind == SpanKind.INK }
        assertEquals(NoteInk.RED, ink.ink)
        assertEquals("red", rendered.text.substring(ink.start, ink.end))
    }

    @Test
    fun theCaretLandsAfterTheHiddenMarker() {
        val rendered = RichText.render("# Hi")
        // Typing at the start of the words means offset 2 in the stored text, 0 on screen.
        assertEquals(0, rendered.origToVisible[2])
        assertEquals(2, rendered.visibleToOrig[0])
    }

    @Test
    fun aQuoteLeansAndADividerIsItsOwnLine() {
        assertEquals(LineKind.QUOTE, RichText.render("> said").lines.first().kind)
        assertEquals(LineKind.DIVIDER, RichText.render("\u2500\u2500\u2500\u2500").lines.first().kind)
    }

    @Test
    fun theToolbarTogglesAPrefixInsteadOfStackingIt() {
        val once = RichText.togglePrefix("milk", 0, 0, "> ")
        assertEquals("> milk", once.text)
        val twice = RichText.togglePrefix(once.text, 2, 2, "> ")
        assertEquals("milk", twice.text)
    }

    @Test
    fun theHeadingButtonWalksThroughTheLevels() {
        var edit = RichText.cycleHeading("Title", 0, 0)
        assertEquals("# Title", edit.text)
        edit = RichText.cycleHeading(edit.text, 2, 2)
        assertEquals("## Title", edit.text)
        edit = RichText.cycleHeading(edit.text, 3, 3)
        assertEquals("### Title", edit.text)
        edit = RichText.cycleHeading(edit.text, 4, 4)
        assertEquals("Title", edit.text)
    }

    @Test
    fun theCheckboxButtonTicksAndUnticks() {
        val ticked = RichText.toggleCheck("buy milk", 0)
        assertEquals("- [ ] buy milk", ticked.text)
        val done = RichText.toggleCheck(ticked.text, 4)
        assertEquals("- [x] buy milk", done.text)
        val back = RichText.toggleCheck(done.text, 4)
        assertEquals("- [ ] buy milk", back.text)
    }

    @Test
    fun wrappingAWordTwiceTakesItBack() {
        val wrapped = RichText.wrapSelection("a word here", 2, 6, "**")!!
        assertEquals("a **word** here", wrapped.text)
        val unwrapped = RichText.wrapSelection(wrapped.text, wrapped.selectionStart, wrapped.selectionEnd, "**")!!
        assertEquals("a word here", unwrapped.text)
    }

    @Test
    fun anInsertedLinkSelectsTheAddressToType() {
        val edit = RichText.insertLink("see ", 4, 4)
        assertEquals("see [link](https://)", edit.text)
        assertEquals("https://", edit.text.substring(edit.selectionStart, edit.selectionEnd))
    }
}
