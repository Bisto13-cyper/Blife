package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Deleting a document takes its own copied images with it — never one another document still
 * shows, and never a file outside the app's image folder.
 */
class DeleteCascadeTest {

    @Test
    fun an_unreferenced_app_image_is_deleted_with_its_document() {
        val deleted = listOf("intro\n\n![](images/cat.png)\n\noutro")
        assertEquals(
            setOf("images/cat.png"),
            DeleteCascade.imageTargetsToDelete(deleted, remainingTexts = listOf("no images here"))
        )
    }

    @Test
    fun an_image_still_shown_elsewhere_is_kept() {
        val deleted = listOf("![](images/shared.png)\n\n![](images/only-here.png)")
        val remaining = listOf("another note\n\n![the cat](images/shared.png)")
        assertEquals(
            setOf("images/only-here.png"),
            DeleteCascade.imageTargetsToDelete(deleted, remaining)
        )
    }

    @Test
    fun targets_outside_the_app_image_folder_are_never_deleted() {
        val deleted = listOf(
            "![](https://example.com/cat.png)\n\n" +
                "![](/storage/emulated/0/Pictures/cat.png)\n\n" +
                "![](file:///data/user/0/files/cat.png)\n\n" +
                "![](images/../secret.png)\n\n" +
                "![](other/cat.png)"
        )
        assertEquals(
            emptySet<String>(),
            DeleteCascade.imageTargetsToDelete(deleted, remainingTexts = emptyList())
        )
    }

    @Test
    fun a_target_used_many_times_is_deleted_once() {
        val deleted = listOf(
            "![](images/cat.png)\n\n![](images/cat.png)",
            "second page\n\n![](images/cat.png)\n\n![](images/dog.png)"
        )
        assertEquals(
            setOf("images/cat.png", "images/dog.png"),
            DeleteCascade.imageTargetsToDelete(deleted, remainingTexts = emptyList())
        )
    }

    @Test
    fun text_without_image_lines_deletes_nothing() {
        assertEquals(
            emptySet<String>(),
            DeleteCascade.imageTargetsToDelete(
                listOf("plain text", "a [link](images/cat.png) is not an image"),
                remainingTexts = listOf("![](images/cat.png)")
            )
        )
        assertEquals(
            emptySet<String>(),
            DeleteCascade.imageTargetsToDelete(emptyList(), emptyList())
        )
    }

    @Test
    fun an_unreferenced_attachment_is_deleted_but_a_shared_one_is_kept() {
        val deleted = listOf("[report](attachments/1-report.pdf)\n\n[shared](attachments/2-shared.pdf)")
        val remaining = listOf("[shared](attachments/2-shared.pdf)")
        assertEquals(
            setOf("attachments/1-report.pdf"),
            DeleteCascade.imageTargetsToDelete(deleted, remaining)
        )
        assertEquals(
            emptySet<String>(),
            DeleteCascade.imageTargetsToDelete(
                listOf("[x](attachments/../secret)"), remainingTexts = emptyList()
            )
        )
    }
}
