package com.blife_os.bisto.core

/**
 * Phase 3 Smart Color Engine: palettes and smart-colour settings.
 *
 * Colour math itself lives in [BlifeColor] (HSL, harmony) and [Contrast]
 * (analyzer) — this file is only the palette model, its versioned codec and
 * the persisted settings shape. Pure Kotlin, offline, no native code: the
 * arithmetic is a handful of float operations per colour, so a Rust core
 * would add build/FFI cost for no measured gain.
 *
 * Palette file format (export/import, also the stored form):
 * ```
 * {"kind":"blife.palettes","version":1,"palettes":[
 *   {"id":"p-…","name":"Ocean","colors":["#0B3D5C","#1D7A8C"]}]}
 * ```
 * Import also accepts a plain-text palette: an optional name line followed
 * by `#RRGGBB` colours separated by whitespace/commas, one per line or
 * inline. Malformed JSON, a wrong `kind`, or a newer `version` is refused
 * (null) rather than half-imported; individual invalid colours inside an
 * otherwise valid file are dropped, never guessed.
 */
object Palettes {

    const val MAX_PALETTES = 50
    const val MAX_COLORS = 32
    const val FORMAT_VERSION = 1

    data class Palette(
        val id: String,
        val name: String,
        val colors: List<String> = emptyList()
    ) {
        /** Colours normalized, de-duplicated in order, bounded. */
        fun sanitised(): Palette = copy(
            name = name.trim().ifEmpty { "Palette" }.take(60),
            colors = colors.mapNotNull { BlifeColor.normalize(it) }
                .distinct().take(MAX_COLORS)
        )
    }

    /** Deterministic-enough id from content + a caller nonce (clock/random). */
    fun newId(nonce: Long): String = "p-" + nonce.toString(36)

    fun create(
        palettes: List<Palette>,
        name: String,
        colors: List<String>,
        nonce: Long
    ): List<Palette> {
        if (palettes.size >= MAX_PALETTES) return palettes
        val palette = Palette(newId(nonce), freeName(name, palettes), colors).sanitised()
        // Id collision (same nonce twice): suffix until free.
        var id = palette.id
        var n = 2
        while (palettes.any { it.id == id }) id = "${palette.id}-${n++}"
        return palettes + palette.copy(id = id)
    }

    /** A harmony palette generated from one selected colour. */
    fun fromHarmony(
        palettes: List<Palette>,
        base: String?,
        kind: BlifeColor.Harmony,
        name: String,
        nonce: Long
    ): List<Palette> {
        val colors = BlifeColor.harmony(base, kind)
        if (colors.isEmpty()) return palettes
        return create(palettes, name, colors, nonce)
    }

    fun rename(palettes: List<Palette>, id: String, name: String): List<Palette> =
        palettes.map {
            if (it.id == id) it.copy(name = freeName(name, palettes, exceptId = id))
                .sanitised() else it
        }

    /** Caller confirms first (UI); this only removes. */
    fun delete(palettes: List<Palette>, id: String): List<Palette> =
        palettes.filterNot { it.id == id }

    fun addColor(palettes: List<Palette>, id: String, color: String?): List<Palette> {
        val hex = BlifeColor.normalize(color) ?: return palettes
        return palettes.map {
            if (it.id == id && hex !in it.colors && it.colors.size < MAX_COLORS) {
                it.copy(colors = it.colors + hex)
            } else it
        }
    }

    fun removeColorAt(palettes: List<Palette>, id: String, index: Int): List<Palette> =
        palettes.map {
            if (it.id == id && index in it.colors.indices) {
                it.copy(colors = it.colors.filterIndexed { i, _ -> i != index })
            } else it
        }

    /** Replace the colour at [index]; duplicates collapse via sanitised(). */
    fun editColorAt(
        palettes: List<Palette>, id: String, index: Int, color: String?
    ): List<Palette> {
        val hex = BlifeColor.normalize(color) ?: return palettes
        return palettes.map {
            if (it.id == id && index in it.colors.indices) {
                it.copy(colors = it.colors.mapIndexed { i, c -> if (i == index) hex else c })
                    .sanitised()
            } else it
        }
    }

    /** Move a colour [from] → [to] (clamped); out-of-range is a no-op. */
    fun moveColor(palettes: List<Palette>, id: String, from: Int, to: Int): List<Palette> =
        palettes.map { palette ->
            if (palette.id != id || from !in palette.colors.indices) palette
            else {
                val colors = palette.colors.toMutableList()
                val moved = colors.removeAt(from)
                colors.add(to.coerceIn(0, colors.size), moved)
                palette.copy(colors = colors)
            }
        }

    fun freeName(base: String, palettes: List<Palette>, exceptId: String? = null): String {
        val clean = base.trim().ifEmpty { "Palette" }
        fun taken(candidate: String) = palettes.any {
            it.id != exceptId && it.name.equals(candidate, ignoreCase = true)
        }
        if (!taken(clean)) return clean
        var suffix = 2
        while (taken("$clean $suffix")) suffix += 1
        return "$clean $suffix"
    }

    // ---------- codec ----------

    fun encode(palettes: List<Palette>): String = MiniJson.write(
        MiniJson.obj(
            "kind" to MiniJson.str("blife.palettes"),
            "version" to MiniJson.num(FORMAT_VERSION),
            "palettes" to MiniJson.arr(palettes.take(MAX_PALETTES).map { palette ->
                val clean = palette.sanitised()
                MiniJson.obj(
                    "id" to MiniJson.str(clean.id),
                    "name" to MiniJson.str(clean.name),
                    "colors" to MiniJson.arr(clean.colors.map { MiniJson.str(it) })
                )
            })
        )
    )

    /** Stored form decode: anything unreadable is an empty list, never a crash. */
    fun decode(stored: String?): List<Palette> =
        if (stored.isNullOrBlank()) emptyList() else parse(stored) ?: emptyList()

    /**
     * Strict parse for import: null when the text is not a palette file of a
     * supported version. A palette with no valid colours is dropped.
     */
    fun parse(text: String): List<Palette>? {
        val root = runCatching { MiniJson.parse(text.trim()) }.getOrNull()
            as? JsonValue.Obj ?: return null
        if ((root.values["kind"] as? JsonValue.Str)?.value != "blife.palettes") return null
        val version = (root.values["version"] as? JsonValue.Num)?.value ?: return null
        if (version < 1 || version > FORMAT_VERSION) return null
        val array = root.values["palettes"] as? JsonValue.Arr ?: return null
        val seenIds = mutableSetOf<String>()
        return array.values.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val colors = (obj.values["colors"] as? JsonValue.Arr)?.values
                ?.mapNotNull { BlifeColor.normalize((it as? JsonValue.Str)?.value) }
                .orEmpty().distinct().take(MAX_COLORS)
            if (colors.isEmpty()) return@mapNotNull null
            var id = (obj.values["id"] as? JsonValue.Str)?.value?.trim()
                ?.takeIf { it.isNotEmpty() } ?: newId(colors.hashCode().toLong())
            var n = 2
            while (!seenIds.add(id)) id = "$id-${n++}"
            val name = (obj.values["name"] as? JsonValue.Str)?.value ?: "Palette"
            Palette(id, name, colors).sanitised()
        }.take(MAX_PALETTES)
    }

    /** One palette as shareable text: name line, then one hex per line. */
    fun exportText(palette: Palette): String =
        (listOf(palette.sanitised().name) + palette.sanitised().colors)
            .joinToString("\n")

    /**
     * Import from JSON or plain text. Text form: hex colours anywhere in the
     * text are collected in order; the first non-colour line, if any, names
     * the palette. Null when no colour can be found / JSON is malformed.
     */
    fun importAny(text: String, nonce: Long): List<Palette>? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("{")) return parse(trimmed)
        val hexes = Regex("#?[0-9A-Fa-f]{6}\\b|#[0-9A-Fa-f]{3}\\b")
            .findAll(trimmed)
            .mapNotNull { BlifeColor.normalize(it.value) }
            .toList().distinct().take(MAX_COLORS)
        if (hexes.isEmpty()) return null
        val name = trimmed.lineSequence()
            .map { it.trim().trimEnd(':') }
            .firstOrNull { line ->
                line.isNotEmpty() && BlifeColor.normalize(line) == null &&
                    !line.contains('#')
            } ?: "Imported palette"
        return listOf(Palette(newId(nonce), name, hexes).sanitised())
    }

    /**
     * Merge imported palettes into [existing]: ids that collide get a fresh
     * id, names that collide get a numbered sibling, the cap is respected —
     * importing never overwrites a palette the user already has.
     */
    fun merge(existing: List<Palette>, imported: List<Palette>, nonce: Long): List<Palette> {
        var result = existing
        imported.forEachIndexed { index, palette ->
            if (result.size >= MAX_PALETTES) return@forEachIndexed
            val id = if (result.any { it.id == palette.id }) {
                newId(nonce + index)
            } else palette.id
            result = result + palette.copy(
                id = id,
                name = freeName(palette.name, result)
            ).sanitised()
        }
        return result
    }
}

/**
 * Smart-colour switches (Settings → Smart Colors). Suggestions = harmony /
 * palette offers in the picker; contrast warnings = analyzer levels shown.
 * Both only control what is *shown* — neither ever changes a chosen colour.
 */
data class SmartColorSettings(
    val suggestionsEnabled: Boolean = true,
    val contrastWarningsEnabled: Boolean = true,
    val defaultPaletteId: String? = null
)
