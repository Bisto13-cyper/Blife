package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * App-file references in stored text: attachments as well as images, names
 * with spaces or Arabic kept whole, and the substring check deletion safety
 * relies on (a file named by any surviving text is never deleted).
 */
class FileReferencesTest {

    @Test
    fun attachment_link_target_is_extracted() {
        val text = "see [report](attachments/abc-report.pdf) please"
        assertEquals(listOf("attachments/abc-report.pdf"), FileReferences.extract(text))
    }

    @Test
    fun spaced_and_arabic_attachment_names_stay_whole() {
        val text = "[ملف](attachments/abc-تقرير final.pdf)"
        assertEquals(
            listOf("attachments/abc-تقرير final.pdf"),
            FileReferences.extract(text)
        )
    }

    @Test
    fun quoted_json_cell_path_with_spaces_is_extracted() {
        val cellsJson = """[{"t":"file","v":"attachments/abc-my file.pdf"}]"""
        assertEquals(
            listOf("attachments/abc-my file.pdf"),
            FileReferences.extract(cellsJson)
        )
    }

    @Test
    fun bare_image_path_is_extracted_and_duplicates_collapse() {
        val text = "![](images/cat.png)\nagain images/cat.png and images/dog.jpg"
        assertEquals(
            listOf("images/cat.png", "images/dog.jpg"),
            FileReferences.extract(text)
        )
    }

    @Test
    fun foreign_and_escaping_paths_are_ignored() {
        val text = "files/secret.txt https://example.com/images/x.png " +
            "images/../secret.txt content://media/images/1"
        assertTrue(FileReferences.extract(text).none { ".." in it })
        assertTrue(FileReferences.extract(text).none { it.startsWith("files/") })
    }

    @Test
    fun referenced_among_finds_candidates_by_substring() {
        val candidates = setOf(
            "attachments/abc-my file.pdf",
            "images/cover.png",
            "images/gone.png"
        )
        val texts = listOf(
            """{"coverUri":"images/cover.png"}""",
            "block text [x](attachments/abc-my file.pdf)"
        )
        assertEquals(
            setOf("attachments/abc-my file.pdf", "images/cover.png"),
            FileReferences.referencedAmong(candidates, texts)
        )
    }

    @Test
    fun missing_among_reports_referenced_files_not_on_disk() {
        // The restore-honesty shapes: a cover column that IS a path
        // (spaces kept whole), a sheet file cell inside cells JSON, a
        // Markdown attachment link, a default cover inside a theme's
        // JSON — and one file that is present, which stays unreported.
        val texts = listOf(
            "images/my cover.png",
            """[{"t":"file","v":"attachments/report.pdf"}]""",
            "see [notes](attachments/lecture notes.pdf)",
            """{"backgroundImage":"images/theme bg.png"}""",
            "images/present.png"
        )
        assertEquals(
            listOf(
                "attachments/lecture notes.pdf",
                "attachments/report.pdf",
                "images/my cover.png",
                "images/theme bg.png"
            ),
            FileReferences.missingAmong(texts) { it == "images/present.png" }
        )
    }

    @Test
    fun missing_among_empty_and_web_texts_report_nothing() {
        assertEquals(
            emptyList<String>(),
            FileReferences.missingAmong(emptyList()) { false }
        )
        assertEquals(
            emptyList<String>(),
            FileReferences.missingAmong(
                listOf("", "https://example.com/images/cat.png", "plain words")
            ) { false }
        )
    }

    @Test
    fun referenced_among_empty_inputs() {
        assertEquals(
            emptySet<String>(),
            FileReferences.referencedAmong(emptySet(), listOf("images/a.png"))
        )
        assertEquals(
            emptySet<String>(),
            FileReferences.referencedAmong(setOf("images/a.png"), emptyList())
        )
    }
}
