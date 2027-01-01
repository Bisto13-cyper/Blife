package com.blife_os.bisto.core.engines.main

/**
 * Layout export/import codec (G5): one page as portable JSON
 * (`blife-main-layout`, version 1) — workspace, groups and
 * placements with their configs. The same encoding is the undo /
 * history snapshot, so export, import and undo can never disagree
 * about what a layout is. Pure Kotlin with a small strict JSON
 * reader; malformed input decodes to null, never a half layout.
 * Importing mints fresh ids in the repository, so an imported page
 * can never collide with or overwrite an existing one.
 */
object MainLayoutCodec {
    const val FORMAT = "blife-main-layout"
    const val VERSION = 1

    fun encode(layout: MainLayout): String {
        val w = layout.workspace
        val sb = StringBuilder()
        sb.append("{\"format\":").append(str(FORMAT))
        sb.append(",\"version\":").append(VERSION)
        sb.append(",\"workspace\":{")
        sb.append("\"id\":").append(str(w.id))
        sb.append(",\"name\":").append(str(w.name))
        sb.append(",\"mode\":").append(str(w.mode.name))
        sb.append(",\"position\":").append(w.position)
        sb.append(",\"isPreset\":").append(w.isPreset)
        sb.append(",\"timeRule\":").append(str(w.timeRule.encode()))
        sb.append(",\"config\":").append(configJson(w.config))
        sb.append(",\"createdAt\":").append(w.createdAt)
        sb.append(",\"updatedAt\":").append(w.updatedAt)
        sb.append("},\"groups\":[")
        layout.sortedGroups().forEachIndexed { i, g ->
            if (i > 0) sb.append(',')
            sb.append("{\"id\":").append(str(g.id))
            sb.append(",\"workspaceId\":").append(str(g.workspaceId))
            sb.append(",\"name\":").append(str(g.name))
            sb.append(",\"position\":").append(g.position)
            sb.append(",\"collapsed\":").append(g.collapsed)
            sb.append(",\"config\":").append(configJson(g.config))
            sb.append('}')
        }
        sb.append("],\"placements\":[")
        layout.placements
            .sortedWith(compareBy({ it.position }, { it.id }))
            .forEachIndexed { i, p ->
                if (i > 0) sb.append(',')
                sb.append("{\"id\":").append(str(p.id))
                sb.append(",\"workspaceId\":").append(str(p.workspaceId))
                sb.append(",\"groupId\":")
                    .append(p.groupId?.let { str(it) } ?: "null")
                sb.append(",\"kind\":").append(str(p.kind.name))
                sb.append(",\"sectionId\":").append(str(p.sectionId))
                sb.append(",\"itemKind\":").append(str(p.itemKind))
                sb.append(",\"itemId\":").append(p.itemId)
                sb.append(",\"itemStableId\":").append(str(p.itemStableId))
                sb.append(",\"titleOverride\":").append(str(p.titleOverride))
                sb.append(",\"position\":").append(p.position)
                sb.append(",\"size\":").append(str(p.size.name))
                sb.append(",\"config\":").append(configJson(p.config))
                sb.append('}')
            }
        sb.append("]}")
        return sb.toString()
    }

    fun decode(raw: String?): MainLayout? {
        if (raw.isNullOrBlank()) return null
        val root = runCatching { JsonReader(raw).read() }.getOrNull()
            as? Map<*, *> ?: return null
        if (root["format"] != FORMAT) return null
        val version = (root["version"] as? Number)?.toInt() ?: return null
        if (version > VERSION) return null
        val w = root["workspace"] as? Map<*, *> ?: return null
        val workspace = MainWorkspace(
            id = w.str("id") ?: return null,
            name = w.str("name") ?: "",
            mode = runCatching {
                MainLayoutMode.valueOf(w.str("mode") ?: "")
            }.getOrDefault(MainLayoutMode.DASHBOARD),
            position = w.int("position"),
            isPreset = w["isPreset"] == true,
            timeRule = MainTimeRule.decode(w.str("timeRule")),
            config = w.config(),
            createdAt = w.long("createdAt"),
            updatedAt = w.long("updatedAt")
        )
        if (workspace.id.isBlank()) return null
        val groups = (root["groups"] as? List<*>)?.mapNotNull { node ->
            val g = node as? Map<*, *> ?: return@mapNotNull null
            val id = g.str("id")?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            MainGroup(
                id = id,
                workspaceId = g.str("workspaceId") ?: workspace.id,
                name = g.str("name") ?: "",
                position = g.int("position"),
                collapsed = g["collapsed"] == true,
                config = g.config()
            )
        } ?: emptyList()
        val placements = (root["placements"] as? List<*>)?.mapNotNull { node ->
            val p = node as? Map<*, *> ?: return@mapNotNull null
            val id = p.str("id")?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            MainPlacement(
                id = id,
                workspaceId = p.str("workspaceId") ?: workspace.id,
                groupId = p.str("groupId")?.takeIf { it.isNotBlank() },
                kind = runCatching { SlotKind.valueOf(p.str("kind") ?: "") }
                    .getOrDefault(SlotKind.EMPTY),
                sectionId = p.str("sectionId") ?: "",
                itemKind = p.str("itemKind") ?: "",
                itemId = p.long("itemId"),
                itemStableId = p.str("itemStableId") ?: "",
                titleOverride = p.str("titleOverride") ?: "",
                position = p.int("position"),
                size = runCatching { SlotSize.valueOf(p.str("size") ?: "") }
                    .getOrDefault(SlotSize.M),
                config = p.config()
            )
        } ?: emptyList()
        // Vault sources never enter through import either.
        val safe = placements.filter {
            MainRules.isAllowedSource(it.sectionId, it.itemKind)
        }
        return MainLayout(workspace, groups, safe)
    }

    private fun configJson(config: Map<String, String>): String =
        config.entries.sortedBy { it.key }
            .joinToString(",", "{", "}") { "${str(it.key)}:${str(it.value)}" }

    private fun str(value: String): String {
        val sb = StringBuilder("\"")
        value.forEach { c ->
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c.code < 0x20) {
                    sb.append("\\u%04x".format(c.code))
                } else sb.append(c)
            }
        }
        return sb.append('"').toString()
    }

    private fun Map<*, *>.str(key: String): String? = this[key] as? String
    private fun Map<*, *>.int(key: String): Int =
        (this[key] as? Number)?.toInt() ?: 0
    private fun Map<*, *>.long(key: String): Long =
        (this[key] as? Number)?.toLong() ?: 0L
    private fun Map<*, *>.config(): Map<String, String> =
        (this["config"] as? Map<*, *>)?.entries
            ?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = v as? String ?: return@mapNotNull null
                key to value
            }?.toMap() ?: emptyMap()
}

/** Minimal strict JSON reader: objects, arrays, strings, numbers, bool, null. */
private class JsonReader(private val text: String) {
    private var i = 0

    fun read(): Any? {
        val value = value()
        ws()
        require(i == text.length) { "trailing content" }
        return value
    }

    private fun ws() {
        while (i < text.length && text[i] in " \t\n\r") i++
    }

    private fun value(): Any? {
        ws()
        require(i < text.length) { "unexpected end" }
        return when (text[i]) {
            '{' -> obj()
            '[' -> arr()
            '"' -> string()
            't' -> literal("true", true)
            'f' -> literal("false", false)
            'n' -> literal("null", null)
            else -> number()
        }
    }

    private fun literal(word: String, result: Any?): Any? {
        require(text.startsWith(word, i)) { "bad literal" }
        i += word.length
        return result
    }

    private fun obj(): Map<String, Any?> {
        i++ // {
        val out = LinkedHashMap<String, Any?>()
        ws()
        if (i < text.length && text[i] == '}') { i++; return out }
        while (true) {
            ws()
            val key = string()
            ws()
            require(i < text.length && text[i] == ':') { "expected :" }
            i++
            out[key] = value()
            ws()
            require(i < text.length) { "unterminated object" }
            when (text[i]) {
                ',' -> i++
                '}' -> { i++; return out }
                else -> error("expected , or }")
            }
        }
    }

    private fun arr(): List<Any?> {
        i++ // [
        val out = mutableListOf<Any?>()
        ws()
        if (i < text.length && text[i] == ']') { i++; return out }
        while (true) {
            out += value()
            ws()
            require(i < text.length) { "unterminated array" }
            when (text[i]) {
                ',' -> i++
                ']' -> { i++; return out }
                else -> error("expected , or ]")
            }
        }
    }

    private fun string(): String {
        require(i < text.length && text[i] == '"') { "expected string" }
        i++
        val sb = StringBuilder()
        while (i < text.length) {
            when (val c = text[i++]) {
                '"' -> return sb.toString()
                '\\' -> {
                    require(i < text.length) { "bad escape" }
                    when (val e = text[i++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            require(i + 4 <= text.length) { "bad unicode" }
                            sb.append(text.substring(i, i + 4).toInt(16).toChar())
                            i += 4
                        }
                        else -> error("bad escape $e")
                    }
                }
                else -> sb.append(c)
            }
        }
        error("unterminated string")
    }

    private fun number(): Number {
        val start = i
        if (i < text.length && text[i] == '-') i++
        while (i < text.length && text[i].isDigit()) i++
        var floating = false
        if (i < text.length && text[i] == '.') {
            floating = true; i++
            while (i < text.length && text[i].isDigit()) i++
        }
        if (i < text.length && (text[i] == 'e' || text[i] == 'E')) {
            floating = true; i++
            if (i < text.length && (text[i] == '+' || text[i] == '-')) i++
            while (i < text.length && text[i].isDigit()) i++
        }
        require(i > start) { "bad value" }
        val raw = text.substring(start, i)
        return if (floating) raw.toDouble() else raw.toLong()
    }
}
