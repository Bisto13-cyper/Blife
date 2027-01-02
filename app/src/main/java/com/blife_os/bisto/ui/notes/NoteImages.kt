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

    /** Why a picked picture was not stored, so the screen can say which. */
    sealed interface CopyResult {
        data class Stored(val target: String) : CopyResult
        /** Over the backup limit; storing it would break every future backup. */
        data object TooLarge : CopyResult
        data object Failed : CopyResult
    }

    /**
     * Copies the picture at [uri] into the app (capped at the whole-app
     * backup limit), returning the address to write into the page -
     * relative to the app's files, so it survives the app being moved or
     * restored.
     */
    fun copyIntoResult(context: Context, uri: Uri): CopyResult = runCatching {
        val target = folder(context)
        val extension = context.contentResolver.getType(uri)
            ?.substringAfter('/', "")
            ?.substringBefore('+')
            ?.takeIf { it.isNotBlank() && it.length <= 5 }
            ?: "png"
        val name = java.util.UUID.randomUUID().toString() + "." + extension
        val file = File(target, name)
        val input = context.contentResolver.openInputStream(uri)
            ?: return CopyResult.Failed
        val outcome = input.use {
            com.blife_os.bisto.core.StoredFiles.copyCapped(it, file)
        }
        when (outcome) {
            com.blife_os.bisto.core.StoredFiles.CopyOutcome.STORED ->
                CopyResult.Stored(FOLDER + "/" + name)
            com.blife_os.bisto.core.StoredFiles.CopyOutcome.TOO_LARGE ->
                CopyResult.TooLarge
            com.blife_os.bisto.core.StoredFiles.CopyOutcome.EMPTY ->
                CopyResult.Failed
        }
    }.getOrElse { CopyResult.Failed }

    /** [copyIntoResult] for callers with no error surface of their own. */
    fun copyInto(context: Context, uri: Uri): String? =
        (copyIntoResult(context, uri) as? CopyResult.Stored)?.target

    /**
     * Writes bytes the app already holds - a picture carried inside an imported roadmap - into the
     * app's own folder, and returns the address to store. The name is kept when it is safe, so two
     * pictures with the same name do not overwrite each other.
     */
    fun store(context: Context, name: String, bytes: ByteArray): String? = runCatching {
        // Same backup limit as a picked file: an imported picture over it
        // would break every future whole-app backup.
        if (com.blife_os.bisto.core.StoredFiles.tooLargeForBackup(bytes.size.toLong())) {
            return null
        }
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

    // Decoded pictures, sampled to display width and kept briefly: a page of full-size
    // photos decoded at native resolution is an out-of-memory crash waiting for a scroll.
    private val cache = object : android.util.LruCache<String, android.graphics.Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: android.graphics.Bitmap): Int = value.byteCount
    }

    /** Decodes [file] sampled so its width is at most [maxWidthPx], cached by path+width. */
    fun decodeSampled(file: File, maxWidthPx: Int = 1080): android.graphics.Bitmap? {
        val key = file.absolutePath + "@" + maxWidthPx + ":" + file.lastModified()
        cache.get(key)?.let { return it }
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxWidthPx || bounds.outHeight / (sample * 2) >= maxWidthPx * 2) sample *= 2
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = runCatching {
            android.graphics.BitmapFactory.decodeFile(file.absolutePath, options)
        }.getOrNull() ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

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
