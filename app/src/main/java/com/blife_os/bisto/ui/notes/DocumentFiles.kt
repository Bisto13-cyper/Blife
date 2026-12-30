package com.blife_os.bisto.ui.notes

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.blife_os.bisto.core.MarkdownFile
import java.io.File

/**
 * Files that leave and enter the app through the system picker: Markdown folders, group
 * exports, attachments and links.
 *
 * Folder access goes through [DocumentsContract] directly (the app carries no DocumentFile
 * dependency): a picked tree is walked and written by document id, so an export can lay down
 * `note.md` beside an `images/` folder and a group export can mirror its subgroups.
 */
object SafTree {

    data class Entry(val documentUri: Uri, val name: String, val isDirectory: Boolean)

    fun rootDocumentUri(treeUri: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(
            treeUri, DocumentsContract.getTreeDocumentId(treeUri)
        )

    fun children(context: Context, treeUri: Uri, folderUri: Uri): List<Entry> {
        val folderId = DocumentsContract.getDocumentId(folderUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderId)
        val out = mutableListOf<Entry>()
        runCatching {
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null, null, null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1).orEmpty()
                    val mime = cursor.getString(2).orEmpty()
                    out += Entry(
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, id),
                        name,
                        mime == DocumentsContract.Document.MIME_TYPE_DIR
                    )
                }
            }
        }
        return out
    }

    fun createFolder(context: Context, treeUri: Uri, parentUri: Uri, name: String): Uri? =
        runCatching {
            DocumentsContract.createDocument(
                context.contentResolver, parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR, name
            )?.let { created ->
                DocumentsContract.buildDocumentUriUsingTree(
                    treeUri, DocumentsContract.getDocumentId(created)
                )
            }
        }.getOrNull()

    fun createFile(
        context: Context, treeUri: Uri, parentUri: Uri, mime: String, name: String
    ): Uri? = runCatching {
        DocumentsContract.createDocument(context.contentResolver, parentUri, mime, name)
            ?.let { created ->
                DocumentsContract.buildDocumentUriUsingTree(
                    treeUri, DocumentsContract.getDocumentId(created)
                )
            }
    }.getOrNull()

    fun write(context: Context, uri: Uri, bytes: ByteArray): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } != null
    }.getOrDefault(false)

    fun readBytes(context: Context, uri: Uri): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }.getOrNull()

    fun readText(context: Context, uri: Uri): String? =
        readBytes(context, uri)?.decodeToString()

    /** Every Markdown file in the tree (bounded depth), with the folder each sits in. */
    fun markdownFiles(context: Context, treeUri: Uri): List<Pair<Entry, Uri>> {
        val out = mutableListOf<Pair<Entry, Uri>>()
        fun walk(folderUri: Uri, depth: Int) {
            if (depth > 6 || out.size > 200) return
            children(context, treeUri, folderUri).forEach { entry ->
                when {
                    entry.isDirectory -> walk(entry.documentUri, depth + 1)
                    entry.name.endsWith(".md", true) || entry.name.endsWith(".markdown", true) ||
                        entry.name.endsWith(".txt", true) -> out += entry to folderUri
                }
            }
        }
        walk(rootDocumentUri(treeUri), 0)
        return out
    }

    /**
     * Finds [relativePath] (for example `images/cat.png`) under [folderUri], walking segment
     * by segment; falls back to a same-named file anywhere under the folder, because exports
     * from other tools do not all lay their images out the same way.
     */
    fun resolveRelative(
        context: Context, treeUri: Uri, folderUri: Uri, relativePath: String
    ): Uri? {
        val segments = relativePath.replace('\\', '/').split('/')
            .filter { it.isNotBlank() && it != "." && it != ".." }
        if (segments.isEmpty()) return null
        var current = folderUri
        for ((index, segment) in segments.withIndex()) {
            val last = index == segments.lastIndex
            val match = children(context, treeUri, current).firstOrNull {
                it.name.equals(segment, ignoreCase = true) && it.isDirectory != last
            } ?: break
            if (last) return match.documentUri
            current = match.documentUri
        }
        val wanted = segments.last()
        fun search(folder: Uri, depth: Int): Uri? {
            if (depth > 6) return null
            val entries = children(context, treeUri, folder)
            entries.firstOrNull { !it.isDirectory && it.name.equals(wanted, true) }
                ?.let { return it.documentUri }
            for (entry in entries) {
                if (entry.isDirectory) search(entry.documentUri, depth + 1)?.let { return it }
            }
            return null
        }
        return search(folderUri, 0)
    }
}

/** A folder inside a picked tree, creating subfolders on demand and remembering them. */
class TreeFolder(
    private val context: Context,
    private val treeUri: Uri,
    val documentUri: Uri
) {
    private val subfolders = mutableMapOf<String, TreeFolder?>()
    private val usedNames = mutableSetOf<String>()

    fun child(name: String): TreeFolder? {
        val clean = DocumentExport.safeName(name)
        return subfolders.getOrPut(clean) {
            // Reuse a folder that is already there instead of making "images (1)".
            val existing = SafTree.children(context, treeUri, documentUri)
                .firstOrNull { it.isDirectory && it.name.equals(clean, true) }
            val uri = existing?.documentUri
                ?: SafTree.createFolder(context, treeUri, documentUri, clean)
            uri?.let { TreeFolder(context, treeUri, it) }
        }
    }

    /** Writes [bytes] as [name], stepping aside to `name (2)` rather than overwriting. */
    fun writeFile(name: String, mime: String, bytes: ByteArray): Boolean {
        var candidate = name
        var counter = 2
        while (!usedNames.add(candidate.lowercase())) {
            val dot = name.lastIndexOf('.')
            candidate = if (dot > 0) {
                name.substring(0, dot) + " (" + counter + ")" + name.substring(dot)
            } else {
                name + " (" + counter + ")"
            }
            counter++
        }
        val uri = SafTree.createFile(context, treeUri, documentUri, mime, candidate)
            ?: return false
        return SafTree.write(context, uri, bytes)
    }
}

/** Writing documents out as Markdown with their pictures and attachments beside them. */
object DocumentExport {

    data class Outcome(
        val documents: Int,
        val missing: List<String>,
        val warnings: List<String>,
        val failed: Boolean = false
    )

    /** One document of a group export: the subgroup folders it sits under, relative to root. */
    data class GroupDocument(
        val folderPath: List<String>,
        val title: String,
        val pages: List<String>,
        /** Live mention titles for [pages]; export renders @Title. */
        val mentionLabels: Map<String, String?> = emptyMap(),
        /** Table colours per page, embedded as table-style comments. */
        val tableColors: List<List<com.blife_os.bisto.core.Tables.TableColors>> =
            emptyList(),
        /** Merged-cell spans per page, embedded in the same comments. */
        val tableMerges: List<List<List<com.blife_os.bisto.core.CellSpan>>> =
            emptyList()
    )

    fun safeName(name: String): String {
        val clean = name.replace(Regex("[/\\\\:*?\"<>|\\u0000-\\u001F]"), "-").trim()
            .trim('.').take(80).trim()
        return clean.ifBlank { "Untitled" }
    }

    private val attachmentTarget = Regex("\\]\\((attachments/[^)]+)\\)")

    fun attachmentTargets(pages: List<String>): List<String> =
        pages.flatMap { page ->
            attachmentTarget.findAll(page).map { it.groupValues[1] }.toList()
        }.distinct()

    /**
     * One document into [folder]: `<title>.md` plus `images/` and `attachments/` copies, with
     * the Markdown rewritten to point at the copies. A picture whose file is gone keeps its
     * written path and is named in [Outcome.missing] — never silently dropped.
     */
    fun exportDocument(
        context: Context,
        folder: TreeFolder,
        title: String,
        pages: List<String>,
        mentionLabels: Map<String, String?> = emptyMap(),
        tableColors: List<List<com.blife_os.bisto.core.Tables.TableColors>> =
            emptyList(),
        tableMerges: List<List<List<com.blife_os.bisto.core.CellSpan>>> =
            emptyList()
    ): Outcome {
        val missing = mutableListOf<String>()
        val imageMap = mutableMapOf<String, String>()
        val targets = pages.flatMap { MarkdownFile.imageTargets(it) }.distinct()
        if (targets.isNotEmpty()) {
            val imagesFolder = folder.child("images")
            targets.forEach { target ->
                val file = NoteImages.resolve(context, target)
                val bytes = file?.let { runCatching { it.readBytes() }.getOrNull() }
                if (file == null || bytes == null || imagesFolder == null) {
                    missing += target
                } else if (imagesFolder.writeFile(file.name, mimeOf(file.name), bytes)) {
                    imageMap[target] = "images/" + file.name
                } else {
                    missing += target
                }
            }
        }
        val attachments = attachmentTargets(pages)
        if (attachments.isNotEmpty()) {
            val attachmentsFolder = folder.child("attachments")
            attachments.forEach { target ->
                val file = NoteAttachments.resolve(context, target)
                val bytes = file?.let { runCatching { it.readBytes() }.getOrNull() }
                if (file == null || bytes == null || attachmentsFolder == null ||
                    !attachmentsFolder.writeFile(file.name, mimeOf(file.name), bytes)
                ) {
                    missing += target
                }
            }
        }
        val markdown = MarkdownFile.export(
            title, pages,
            mentionLabel = { ref -> mentionLabels[ref.toString()] },
            tableColors = tableColors,
            tableMerges = tableMerges,
            imageRewrite = { target -> imageMap[target] ?: target }
        )
        val written = folder.writeFile(
            safeName(title) + ".md", "text/markdown", markdown.toByteArray()
        )
        return Outcome(
            documents = if (written) 1 else 0,
            missing = missing.distinct(),
            warnings = MarkdownFile.exportWarnings(title, pages),
            failed = !written
        )
    }

    /** A whole group: subgroup folders mirrored, each document exported into its own folder. */
    fun exportGroup(
        context: Context, root: TreeFolder, documents: List<GroupDocument>
    ): Outcome {
        var written = 0
        var failed = false
        val missing = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val folders = mutableMapOf<List<String>, TreeFolder?>()
        documents.forEach { document ->
            val folder = folders.getOrPut(document.folderPath) {
                var current: TreeFolder? = root
                for (segment in document.folderPath) {
                    current = current?.child(segment)
                    if (current == null) break
                }
                current
            }
            if (folder == null) {
                failed = true
                return@forEach
            }
            val outcome = exportDocument(
                context, folder, document.title, document.pages,
                document.mentionLabels, document.tableColors,
                document.tableMerges
            )
            written += outcome.documents
            missing += outcome.missing
            warnings += outcome.warnings
            if (outcome.failed) failed = true
        }
        return Outcome(written, missing.distinct(), warnings.distinct(), failed)
    }

    fun mimeOf(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
    }
}

/**
 * Files attached to a page, copied into the app like pictures are.
 *
 * An attachment is one Markdown link line of its own, `[name](attachments/file)`, so it saves,
 * exports and reloads with the page. Opening one hands the other app a read-only
 * FileProvider URI for the stored copy itself; nothing is duplicated into Downloads.
 */
object NoteAttachments {

    private const val FOLDER = "attachments"

    enum class OpenResult { OPENED, MISSING, UNSUPPORTED, FAILED }

    private fun folder(context: Context): File =
        File(context.filesDir, FOLDER).apply { if (!exists()) mkdirs() }

    /** Why a picked file was not stored, so the screen can say which. */
    sealed interface CopyResult {
        data class Stored(val target: String, val displayName: String) : CopyResult
        /** Over the backup limit; storing it would break every future backup. */
        data object TooLarge : CopyResult
        data object Failed : CopyResult
    }

    /** Copies the picked file in, capped at the whole-app backup limit. */
    fun copyInto(context: Context, uri: Uri): CopyResult = runCatching {
        var displayName = ""
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) displayName = cursor.getString(0).orEmpty() }
        if (displayName.isBlank()) {
            displayName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null }
                ?: "attachment"
        }
        val safe = displayName.replace(Regex("[/\\\\:*?\"<>|\\[\\]()\\u0000-\\u001F]"), "-")
            .trim().take(80).ifBlank { "attachment" }
        val file = File(folder(context), java.util.UUID.randomUUID().toString() + "-" + safe)
        val input = context.contentResolver.openInputStream(uri)
            ?: return CopyResult.Failed
        val outcome = input.use {
            com.blife_os.bisto.core.StoredFiles.copyCapped(it, file)
        }
        when (outcome) {
            com.blife_os.bisto.core.StoredFiles.CopyOutcome.STORED ->
                CopyResult.Stored(FOLDER + "/" + file.name, safe)
            com.blife_os.bisto.core.StoredFiles.CopyOutcome.TOO_LARGE ->
                CopyResult.TooLarge
            com.blife_os.bisto.core.StoredFiles.CopyOutcome.EMPTY ->
                CopyResult.Failed
        }
    }.getOrElse { CopyResult.Failed }

    fun resolve(context: Context, target: String): File? {
        if (!target.startsWith("$FOLDER/")) return null
        val file = File(context.filesDir, target)
        return file.takeIf { it.exists() && it.isFile }
    }

    /** The label and target of an attachment line, or null when the line is not one. */
    fun parseLine(line: String): Pair<String, String>? {
        val match = Regex("^\\[([^\\]]+)]\\((attachments/[^)]+)\\)$")
            .matchEntire(line.trim()) ?: return null
        return match.groupValues[1] to match.groupValues[2]
    }

    fun open(context: Context, target: String, displayName: String): OpenResult {
        val file = resolve(context, target) ?: return OpenResult.MISSING
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context, context.packageName + ".fileprovider", file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, DocumentExport.mimeOf(displayName))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            OpenResult.OPENED
        }.getOrDefault(OpenResult.FAILED)
    }

    /** Shares the stored copy itself through a read-only FileProvider URI. */
    fun share(context: Context, target: String, displayName: String): OpenResult {
        val file = resolve(context, target) ?: return OpenResult.MISSING
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context, context.packageName + ".fileprovider", file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = DocumentExport.mimeOf(displayName)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, displayName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            OpenResult.OPENED
        }.getOrDefault(OpenResult.FAILED)
    }
}

/** Opening a written link, refusing anything that is not really an address. */
object DocumentLinks {

    private val allowedSchemes = setOf("http", "https", "mailto", "tel", "sms", "geo")

    /** The address as it will be opened, or null when it cannot be one. */
    fun normalise(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        val scheme = text.substringBefore(':', "").lowercase()
        return when {
            scheme in allowedSchemes && text.length > scheme.length + 1 -> text
            scheme.isEmpty() || scheme == text.lowercase() -> {
                // A bare domain the writer typed without its scheme.
                if (text.contains('.') && !text.startsWith(".")) "https://$text" else null
            }
            else -> null
        }
    }

    fun open(context: Context, raw: String): Boolean {
        val address = normalise(raw) ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(address)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
