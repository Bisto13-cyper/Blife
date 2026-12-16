package com.blife_os.bisto.core.vault

/** A vault entry as the app holds it in memory while the vault is unlocked. */
data class VaultPayload(
    val title: String,
    val username: String = "",
    val password: String = "",
    val url: String = "",
    val notes: String = "",
    val category: String = ""
)

/**
 * Field encoding for the encrypted blob. One line per field, prefixed with its key, so a future
 * version can add fields without breaking what is already stored. Values are escaped: a backslash
 * and every newline or separator is written as an escape, so a password containing anything at all
 * survives the round trip.
 */
object VaultCodec {

    private const val SEPARATOR = '\u001F'

    fun encode(payload: VaultPayload): String = buildString {
        appendField("title", payload.title)
        appendField("username", payload.username)
        appendField("password", payload.password)
        appendField("url", payload.url)
        appendField("notes", payload.notes)
        appendField("category", payload.category)
    }

    fun decode(raw: String): VaultPayload {
        val map = raw.split(SEPARATOR)
            .mapNotNull { line ->
                val index = line.indexOf('=')
                if (index <= 0) null else line.substring(0, index) to unescape(line.substring(index + 1))
            }
            .toMap()
        return VaultPayload(
            title = map["title"].orEmpty(),
            username = map["username"].orEmpty(),
            password = map["password"].orEmpty(),
            url = map["url"].orEmpty(),
            notes = map["notes"].orEmpty(),
            category = map["category"].orEmpty()
        )
    }

    private fun StringBuilder.appendField(key: String, value: String) {
        if (isNotEmpty()) append(SEPARATOR)
        append(key).append('=').append(escape(value))
    }

    private fun escape(value: String): String {
        val out = StringBuilder(value.length)
        value.forEach { ch ->
            when (ch) {
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                SEPARATOR -> out.append("\\s")
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private fun unescape(value: String): String {
        val out = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            if (ch == '\\' && index + 1 < value.length) {
                when (value[index + 1]) {
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    's' -> out.append(SEPARATOR)
                    '\\' -> out.append('\\')
                    else -> out.append(value[index + 1])
                }
                index += 2
            } else {
                out.append(ch)
                index++
            }
        }
        return out.toString()
    }
}
