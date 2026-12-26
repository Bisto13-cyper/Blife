package com.blife_os.bisto.ui.notes

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * The app's own copies of the pictures he adds.
 *
 * A picker hands back an address that is only good until the phone is restarted, so the picture is
 * copied into the app's own folder and the page is given that path instead. A note that loses its
 * photos after a reboot would be worse than a note that never had them.
 */
object NoteImages {

    private const val FOLDER = "images"

    private fun folder(context: Context): File =
        File(context.filesDir, FOLDER).apply { if (!exists()) mkdirs() }

    /**
     * Copies the picture at [uri] into the app, and returns the address to write into the page -
     * relative to the app's files, so it survives the app being moved or restored.
     */
    fun copyInto(context: Context, uri: Uri): String? = runCatching {
        val target = folder(context)
        val extension = context.contentResolver.getType(uri)
            ?.substringAfter('/', "")
            ?.substringBefore('+')
            ?.takeIf { it.isNotBlank() && it.length <= 5 }
            ?: "png"
        val name = java.util.UUID.randomUUID().toString() + "." + extension
        val file = File(target, name)
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        if (!file.exists() || file.length() == 0L) {
            file.delete()
            return null
        }
        FOLDER + "/" + name
    }.getOrNull()

    /**
     * Writes bytes the app already holds - a picture carried inside an imported roadmap - into the
     * app's own folder, and returns the address to store. The name is kept when it is safe, so two
     * pictures with the same name do not overwrite each other.
     */
    fun store(context: Context, name: String, bytes: ByteArray): String? = runCatching {
        val target = folder(context)
        val safe = name.substringAfterLast('/').takeIf { it.isNotBlank() && it.length <= 80 } ?: "image.png"
        var file = File(target, safe)
        if (file.exists()) {
            file = File(target, java.util.UUID.randomUUID().toString() + "-" + safe)
        }
        file.outputStream().use { output -> output.write(bytes) }
        if (!file.exists() || file.length() == 0L) return null
        FOLDER + "/" + file.name
    }.getOrNull()

    /** The bytes of a stored picture, for carrying it inside an export. */
    fun read(context: Context, stored: String): ByteArray? = runCatching {
        resolve(context, stored)?.readBytes()
    }.getOrNull()

    /** Where a page's stored address actually points, or null when the file is gone. */
    fun resolve(context: Context, target: String): File? {
        if (target.isBlank()) return null
        val file = when {
            target.startsWith("file://") -> File(Uri.parse(target).path.orEmpty())
            target.startsWith("/") -> File(target)
            else -> File(context.filesDir, target)
        }
        return file.takeIf { it.exists() && it.isFile }
    }
}
