package com.blife_os.bisto.core.engines.commands

/**
 * Command engine (G3): the `/` action registry behind global search.
 * Features register commands with metadata; the search UI renders and
 * filters whatever is registered — adding a command never edits the
 * search screen. Execution is the caller's job and must go through the
 * same use cases as normal UI controls; typing never executes.
 */
data class CommandParam(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val required: Boolean = false
)

data class CommandDef(
    val id: String,
    /** Names after `/`, English and Arabic (e.g. "note", "ملاحظة"). */
    val aliases: List<String>,
    val titleEn: String,
    val titleAr: String,
    val descriptionEn: String = "",
    val descriptionAr: String = "",
    val category: String = "general",
    val keywords: List<String> = emptyList(),
    val params: List<CommandParam> = emptyList(),
    /** Destructive commands require explicit confirmation before running. */
    val destructive: Boolean = false,
    /** Section that owns this command (Section Registry id). */
    val sectionId: String? = null
)

data class ParsedCommand(
    val command: CommandDef,
    /** Free text after the command name, e.g. the new note's title. */
    val argument: String
)

class CommandRegistry {
    private val byId = LinkedHashMap<String, CommandDef>()

    fun register(def: CommandDef): CommandRegistry {
        require(def.id.isNotBlank()) { "command id must not be blank" }
        require(def.id !in byId) { "duplicate command id: ${def.id}" }
        require(def.aliases.isNotEmpty()) { "command ${def.id} needs an alias" }
        val taken = byId.values.flatMap { it.aliases }.map { normalize(it) }.toSet()
        require(def.aliases.none { normalize(it) in taken }) {
            "command alias already taken: ${def.aliases}"
        }
        byId[def.id] = def
        return this
    }

    fun registerAll(defs: Iterable<CommandDef>): CommandRegistry {
        defs.forEach { register(it) }
        return this
    }

    fun all(): List<CommandDef> = byId.values.toList()

    fun byId(id: String): CommandDef? = byId[id]

    fun byAlias(alias: String): CommandDef? {
        val wanted = normalize(alias)
        return byId.values.firstOrNull { def ->
            def.aliases.any { normalize(it) == wanted }
        }
    }

    /**
     * Ranked filter for the text after `/`: exact alias, then alias
     * prefix, then title/keyword contains. Arabic is folded (ة/ه, ي/ى,
     * hamza forms, diacritics) so either spelling finds the command.
     */
    fun filter(query: String): List<CommandDef> {
        val q = normalize(query.trim().removePrefix("/"))
        if (q.isEmpty()) return all()
        fun rank(def: CommandDef): Int? {
            val aliases = def.aliases.map { normalize(it) }
            return when {
                aliases.any { it == q } -> 0
                aliases.any { it.startsWith(q) } -> 1
                normalize(def.titleEn).contains(q) ||
                    normalize(def.titleAr).contains(q) -> 2
                def.keywords.any { normalize(it).contains(q) } -> 3
                else -> null
            }
        }
        return byId.values.mapNotNull { def -> rank(def)?.let { it to def } }
            .sortedWith(compareBy({ it.first }, { it.second.id }))
            .map { it.second }
    }

    /**
     * Parses `/note my title`. Returns null for normal search text and
     * for unknown commands — an unknown `/word` is searched, not run.
     */
    fun parse(input: String): ParsedCommand? {
        val trimmed = input.trim()
        if (!trimmed.startsWith("/")) return null
        val body = trimmed.drop(1).trim()
        if (body.isEmpty()) return null
        val name = body.substringBefore(' ')
        val command = byAlias(name) ?: return null
        return ParsedCommand(command, body.drop(name.length).trim())
    }

    companion object {
        /** Light Arabic/Latin folding for matching; display text untouched. */
        fun normalize(input: String): String {
            val out = StringBuilder()
            for (ch in input.lowercase()) {
                when (ch) {
                    in '\u064B'..'\u0652', '\u0640' -> Unit // diacritics, tatweel
                    'ة' -> out.append('ه')
                    'ى' -> out.append('ي')
                    'إ', 'أ', 'آ' -> out.append('ا')
                    'ؤ' -> out.append('و')
                    'ئ' -> out.append('ي')
                    else -> out.append(ch)
                }
            }
            return out.toString().trim()
        }
    }
}
