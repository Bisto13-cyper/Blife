package com.blife_os.bisto.core

/**
 * Finding app-file references (`images/…`, `attachments/…`) inside stored text.
 *
 * Stored names may contain spaces and non-ASCII (an attachment keeps the
 * picked file's display name), so a bare-path regex alone truncates them.
 * Extraction therefore recognises the three shapes references actually take
 * in stored content: a Markdown link target `[name](attachments/…)`, a
 * quoted JSON string (sheet cells, manifests, preference values), and a bare
 * path with a conservative charset (image lines, cover fields).
 *
 * For deletion safety the inverse question matters more — "is this exact
 * candidate path mentioned anywhere in these texts?" — and that is answered
 * by substring search ([referencedAmong]), which no charset can truncate.
 */
object FileReferences {

    private val LINK_TARGET =
        Regex("""\]\(((?:images|attachments)/[^)]+)\)""")
    private val QUOTED =
        Regex(""""((?:images|attachments)/[^"]+)"""")
    // Not preceded by a path/URL character, so a web address that merely
    // contains "images/…" is not mistaken for an app file.
    private val BARE =
        Regex("""(?<![A-Za-z0-9._\-/:])(?:images|attachments)/[A-Za-z0-9._\-/]+""")

    /** Every distinct app-file path referenced by [text], in first-seen order. */
    fun extract(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        val found = LinkedHashSet<String>()
        LINK_TARGET.findAll(text).forEach { found += it.groupValues[1] }
        QUOTED.findAll(text).forEach { found += it.groupValues[1] }
        // A bare match inside a link/quoted path with spaces is that path
        // truncated at the first space; the whole form above already has it.
        BARE.findAll(text).forEach { match ->
            if (found.none { it.startsWith(match.value) }) found += match.value
        }
        return found.filter { isAppFile(it) }
    }

    /**
     * The subset of [candidates] mentioned in any of [texts]. Substring
     * matching on purpose: a candidate with spaces or Arabic in its name is
     * found exactly as stored, where regex extraction would truncate it.
     */
    fun referencedAmong(candidates: Set<String>, texts: Iterable<String>): Set<String> {
        if (candidates.isEmpty()) return emptySet()
        val remaining = candidates.toMutableSet()
        val found = mutableSetOf<String>()
        for (text in texts) {
            if (remaining.isEmpty()) break
            if (text.isEmpty()) continue
            val hit = remaining.filter { it in text }
            found += hit
            remaining -= hit.toSet()
        }
        return found
    }

    /**
     * App-file paths [texts] reference that [exists] says are not on
     * disk, distinct and sorted. For backup restore honesty: a backup
     * whose rows/preferences point at files it did not carry (or whose
     * file write failed) must say so at restore time, not leave the
     * reference dangling silently until something tries to open it.
     *
     * A text that IS a path (a cover column, a default-cover
     * preference) is taken whole, spaces and all, like
     * Preferences.protectedFilePaths; paths nested in larger texts
     * (sheet cells JSON, Markdown links, theme JSON) come from
     * [extract]. Advisory only: a path merely mentioned in prose is
     * reported too — a warning, never a deletion.
     */
    fun missingAmong(
        texts: Iterable<String>,
        exists: (String) -> Boolean
    ): List<String> {
        val referenced = LinkedHashSet<String>()
        for (text in texts) {
            if (text.isEmpty()) continue
            val trimmed = text.trim()
            // A whole-path text is taken as-is and not also extracted:
            // the bare-path shape would truncate it at its first space
            // ("images/my cover.png" -> "images/my") and report a file
            // nothing references.
            if (isAppFile(trimmed) &&
                trimmed.none { it == '\n' || it == '\r' || it == '\t' }
            ) {
                referenced += trimmed
            } else {
                referenced += extract(text)
            }
        }
        return referenced.filter { !exists(it) }.sorted()
    }

    /** Ours to touch: inside the app's own folders, with no way out of them. */
    fun isAppFile(path: String): Boolean =
        (path.length > "images/".length && path.startsWith("images/") ||
            path.length > "attachments/".length && path.startsWith("attachments/")) &&
            ".." !in path &&
            '\\' !in path
}
