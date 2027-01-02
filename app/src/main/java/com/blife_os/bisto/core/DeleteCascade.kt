package com.blife_os.bisto.core

/**
 * Which image files a deletion may take with it.
 *
 * Deleting a note, page or block must not orphan the pictures copied into app storage for it —
 * but it must also never delete a file another document still shows, and never reach outside the
 * app's own image folder. Only app-relative `images/...` targets are deletable: an absolute
 * path, a `file://` address or a web address in the text is not ours to remove.
 */
object DeleteCascade {

    /**
     * The app-relative image targets referenced by [deletedTexts] that no text in
     * [remainingTexts] still references. Each target appears once, however often it was used.
     */
    fun imageTargetsToDelete(deletedTexts: List<String>, remainingTexts: List<String>): Set<String> {
        val stillUsed = remainingTexts.flatMapTo(mutableSetOf()) { fileTargets(it) }
        return deletedTexts
            .flatMap { fileTargets(it) }
            .filterTo(LinkedHashSet()) { isAppFile(it) && it !in stillUsed }
    }

    /** Image targets plus attachment link targets (`[name](attachments/file)`). */
    private fun fileTargets(text: String): List<String> =
        imageTargets(text) + Regex("\\]\\((attachments/[^)]+)\\)").findAll(text).map { it.groupValues[1] }

    /** Every image target written in [text], one per image line. */
    private fun imageTargets(text: String): List<String> =
        text.split("\n").mapNotNull { Images.parse(it)?.target }

    /** Ours to delete: inside the app's image folder, with no way out of it. */
    private fun isAppFile(target: String): Boolean =
        (target.length > "images/".length && target.startsWith("images/") ||
            target.length > "attachments/".length && target.startsWith("attachments/")) &&
            ".." !in target &&
            '\\' !in target
}
