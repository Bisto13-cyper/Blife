package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The eyedropper's document colours: everything already in use, once. */
class DocumentColorsTest {

    @Test
    fun inkRunsTableColoursAndPageChoicesAreCollectedOnce() {
        val colors = DocumentColors.collect(
            pageTexts = listOf(
                "plain [[r]]red words[[/]] and [[#3366FF]]exact[[/]] " +
                    "and [[r]]red again[[/]] ==highlighted=="
            ),
            tableColors = listOf(
                Tables.TableColors(
                    background = "#101010", header = "#3366FF",
                    border = null, text = "#EEEEEE"
                )
            ),
            pageOverrides = listOf(
                PageOverrides(
                    background = "#FAFAFA", marginColor = "#101010",
                    accentColor = "#FF8800", ink = "auto"
                )
            ),
            extra = listOf("#123456", null, "not-a-colour", "#123456")
        )
        // Palette red as its hex, exact ink, then table, page, extra;
        // duplicates and non-colours dropped, order is first-seen.
        assertEquals(
            listOf(
                BlifeColor.hex(NoteInk.RED.argb),
                "#3366FF", "#101010", "#EEEEEE",
                "#FAFAFA", "#FF8800", "#123456"
            ),
            colors
        )
    }

    @Test
    fun emptyDocumentGivesNoSamples() {
        assertTrue(DocumentColors.collect(listOf("just words")).isEmpty())
        assertTrue(DocumentColors.collect(emptyList()).isEmpty())
    }

    @Test
    fun themeColoursIncludeLookAndBars() {
        val theme = NotesTheme(
            name = "Sand",
            look = PageLook(
                background = "#F5EFE0", marginColor = "#E8DCC0",
                accentColor = "#B5651D", ink = "#333333"
            ),
            externalColor = "#D9C7A0",
            topToolbarColor = "#8A6D3B",
            toolbarColor = "#6B5320"
        )
        assertEquals(
            listOf(
                "#F5EFE0", "#E8DCC0", "#B5651D", "#333333",
                "#D9C7A0", "#8A6D3B", "#6B5320"
            ),
            DocumentColors.ofThemes(listOf(theme))
        )
    }
}
