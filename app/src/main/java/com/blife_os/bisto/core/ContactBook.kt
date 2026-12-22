package com.blife_os.bisto.core

/**
 * The lines of a person's profile that there can be more than one of: numbers, emails and links.
 * Each is kept as `label|value`, one per line, so the whole list lives in one column and an entry
 * can be added or taken away without a table of its own.
 */
data class ContactEntry(val label: String, val value: String)

object ContactBook {

    private const val SEPARATOR = '|'

    fun parse(raw: String): List<ContactEntry> = raw
        .split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { line ->
            val cut = line.indexOf(SEPARATOR)
            if (cut < 0) ContactEntry("", line.trim())
            else ContactEntry(line.substring(0, cut).trim(), line.substring(cut + 1).trim())
        }
        .filter { it.value.isNotEmpty() }

    fun format(entries: List<ContactEntry>): String = entries
        .filter { it.value.isNotBlank() }
        .joinToString("\n") { "${it.label.trim()}$SEPARATOR${it.value.trim()}" }

    fun add(raw: String, label: String, value: String): String =
        format(parse(raw) + ContactEntry(label.trim(), value.trim()))

    fun remove(raw: String, index: Int): String {
        val entries = parse(raw).toMutableList()
        if (index !in entries.indices) return raw
        entries.removeAt(index)
        return format(entries)
    }

    /** Replaces one entry in place, which is what typing in a row does. */
    fun replace(raw: String, index: Int, entry: ContactEntry): String {
        val entries = parse(raw).toMutableList()
        if (index !in entries.indices) return raw
        entries[index] = entry
        return format(entries)
    }
}
