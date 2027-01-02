package com.blife_os.bisto.core

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The last crash, kept on disk so it can be read and sent instead of guessed at.
 *
 * A crash handler cannot fix anything by itself; what it can do is turn "the app closes" into a
 * stack trace with a file name and a line number, which is the difference between a guess and a fix.
 */
object CrashLog {

    private const val FILE_NAME = "crash-last.txt"

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    fun write(context: Context, error: Throwable) {
        runCatching {
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val text = buildString {
                appendLine("Blife crash at $stamp")
                appendLine("App version ${Build.info()}")
                appendLine()
                appendLine(error.toString())
                appendLine()
                appendLine(error.stackTraceToString())
            }
            file(context).writeText(text)
        }
    }

    fun read(context: Context): String? = runCatching {
        val f = file(context)
        if (!f.exists()) null else f.readText()
    }.getOrNull()

    fun clear(context: Context) {
        runCatching { file(context).delete() }
    }

    fun hasCrash(context: Context): Boolean = runCatching { file(context).exists() }.getOrDefault(false)
}

/** The version the build reports, so a crash log says which build it came from. */
object Build {
    fun info(): String = "${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}), ${android.os.Build.MODEL}"
}
