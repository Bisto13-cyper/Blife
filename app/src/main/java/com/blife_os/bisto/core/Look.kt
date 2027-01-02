package com.blife_os.bisto.core

/**
 * A look: every colour the app is painted with, plus how round its corners are, how deep its
 * shadows sit and how quickly its small movements run. A preset is one of these, and so is a look
 * he builds himself and saves by name.
 *
 * Colours are stored as `#RRGGBB` text rather than as numbers so a look can be written to a file,
 * read on another phone and still be readable by a person opening it in a text editor.
 */
data class Look(
    val name: String = NAME,
    val dark: Boolean = true,
    val background: String = "#0A0B0D",
    val surface: String = "#12141A",
    val accent: String = "#7AA2FF",
    val ink: String = "#ECEDEF",
    /** The design's colour roles beside the first four: paper is the warm raised tone, outline the
     *  edge between surfaces, muted the secondary text, success the quiet green. They travel with
     *  the look, so a look file carries all eight. */
    val paper: String = "#12141A",
    val outline: String = "#242833",
    val muted: String = "#9AA1AD",
    val success: String = "#4C9A6A",
    /** Corner radius in dp. */
    val corner: Int = 16,
    /** 0..5, where 0 is flat and 5 is the deepest shadow the app draws. */
    val shadow: Int = 2,
    /** 0..5, where 0 stops the app's small movements and 5 makes them quick. */
    val motion: Int = 3
) {
    /** The look the app shipped with. A look equal to this one changes nothing on screen. */
    val isBlife: Boolean get() = this == BLIFE

    companion object {
        const val NAME = "Blife"
        /** The look the app shipped with before the Centaurus A identity. */
        val BLIFE = Look()

        /**
         * Centaurus A, the identity the design settled on: a warm near-black ground, a warm raised
         * surface, cream paper, and the orange that marks everything he can act on. These are the
         * design's own IDENTITY values, not an approximation of them.
         */
        val CENTAURUS_A = Look(
            name = "Centaurus A",
            dark = true,
            background = "#0C0908",
            surface = "#1B1512",
            accent = "#C96A3A",
            ink = "#F6EFE6",
            paper = "#DCC9B2",
            outline = "#6E4A2E",
            muted = "#A08F7C",
            success = "#9FC3A8",
            corner = 20,
            shadow = 2,
            motion = 3
        )

        /** What a phone with no look of its own wears. */
        val DEFAULT = CENTAURUS_A
    }
}

/** Why a look cannot be saved under a name, or null when it can. */
enum class LookNameProblem { EMPTY, TAKEN }

object Looks {

    /**
     * The looks that come with the app. Blife is the original; the other four are whole looks, not
     * just a different accent, so switching between them is visible at a glance.
     */
    val presets: List<Look> = listOf(
        Look.CENTAURUS_A,
        Look(
            name = "Cigar streak",
            dark = true,
            background = "#0A0706",
            surface = "#1C1310",
            accent = "#8A4A28",
            ink = "#FBF1E6",
            paper = "#E8D6C2",
            outline = "#4A3524",
            muted = "#A8917B",
            success = "#A9C6A4",
            corner = 14,
            shadow = 2,
            motion = 3
        ),
        Look(
            name = "Hoag night",
            dark = true,
            background = "#08090C",
            surface = "#14161C",
            accent = "#3F5670",
            ink = "#F2F5F9",
            paper = "#D8DEE9",
            outline = "#2A3340",
            muted = "#93A0B2",
            success = "#9FC3A8",
            corner = 26,
            shadow = 1,
            motion = 3
        ),
        Look(
            name = "Paper light",
            dark = false,
            background = "#F3EFE7",
            surface = "#FFFDF9",
            accent = "#B98A5E",
            ink = "#241A13",
            paper = "#6E4A2E",
            outline = "#D8CEC0",
            muted = "#7A6A5B",
            success = "#4C7A57",
            corner = 18,
            shadow = 1,
            motion = 3
        ),
        Look.BLIFE,
        Look(
            name = "Paper",
            dark = false,
            background = "#F5F6F8",
            surface = "#FFFFFF",
            accent = "#2E5AA8",
            ink = "#14171C",
            corner = 12,
            shadow = 1,
            motion = 3
        ),
        Look(
            name = "Midnight",
            dark = true,
            background = "#000000",
            surface = "#0A0C10",
            accent = "#C9D1DC",
            ink = "#ECEDEF",
            corner = 4,
            shadow = 0,
            motion = 2
        ),
        Look(
            name = "Nile",
            dark = false,
            background = "#F1F6F3",
            surface = "#FFFFFF",
            accent = "#006A4E",
            ink = "#10201A",
            corner = 22,
            shadow = 3,
            motion = 4
        ),
        Look(
            name = "Sand",
            dark = true,
            background = "#14110C",
            surface = "#1D1811",
            accent = "#E7B24B",
            ink = "#F3EDE2",
            corner = 18,
            shadow = 2,
            motion = 3
        )
    )

    fun byName(name: String): Look? = presets.firstOrNull { it.name == name }

    // ---------- names ----------

    fun nameProblem(name: String, existing: List<Look>): LookNameProblem? {
        val clean = name.trim()
        if (clean.isEmpty()) return LookNameProblem.EMPTY
        if (existing.any { it.name.equals(clean, ignoreCase = true) }) return LookNameProblem.TAKEN
        return null
    }

    /** A name for a copy that is not already taken: "Sand", then "Sand 2", then "Sand 3". */
    fun freeName(base: String, existing: List<Look>): String {
        val clean = base.trim().ifEmpty { "Look" }
        if (existing.none { it.name.equals(clean, ignoreCase = true) }) return clean
        var index = 2
        while (existing.any { it.name.equals("$clean $index", ignoreCase = true) }) index += 1
        return "$clean $index"
    }

    // ---------- the list he keeps ----------

    /** Replaces a saved look with the same name, or adds it at the end. */
    fun withSaved(saved: List<Look>, look: Look): List<Look> {
        val index = saved.indexOfFirst { it.name.equals(look.name, ignoreCase = true) }
        return if (index >= 0) saved.toMutableList().also { it[index] = look } else saved + look
    }

    fun without(saved: List<Look>, name: String): List<Look> =
        saved.filterNot { it.name.equals(name, ignoreCase = true) }

    // ---------- the file ----------

    fun encode(look: Look): String = MiniJson.write(
        MiniJson.obj(
            "kind" to MiniJson.str("blife.look"),
            "version" to MiniJson.num(1),
            "name" to MiniJson.str(look.name),
            "dark" to MiniJson.bool(look.dark),
            "background" to MiniJson.str(look.background),
            "surface" to MiniJson.str(look.surface),
            "accent" to MiniJson.str(look.accent),
            "ink" to MiniJson.str(look.ink),
            "paper" to MiniJson.str(look.paper),
            "outline" to MiniJson.str(look.outline),
            "muted" to MiniJson.str(look.muted),
            "success" to MiniJson.str(look.success),
            "corner" to MiniJson.num(look.corner),
            "shadow" to MiniJson.num(look.shadow),
            "motion" to MiniJson.num(look.motion)
        )
    )

    /** Reads a look from text, and gives back the original look rather than nothing when it cannot. */
    fun decode(text: String?): Look {
        if (text.isNullOrBlank()) return Look.DEFAULT
        val value = runCatching { MiniJson.parse(text) }.getOrNull() as? JsonValue.Obj ?: return Look.DEFAULT
        return read(value)
    }

    /**
     * True when the text is one of our look files. An import can then say "that is not a look"
     * instead of quietly replacing the app with the default one.
     */
    fun isLookFile(text: String): Boolean {
        val value = runCatching { MiniJson.parse(text) }.getOrNull() as? JsonValue.Obj ?: return false
        val kind = (value.values["kind"] as? JsonValue.Str)?.value
        if (kind == "blife.look") return true
        return value.values.keys.containsAll(listOf("background", "surface", "accent", "ink"))
    }

    fun encodeSaved(saved: List<Look>): String = MiniJson.write(
        MiniJson.obj(
            "kind" to MiniJson.str("blife.looks"),
            "version" to MiniJson.num(1),
            "looks" to MiniJson.arr(saved.map { look ->
                MiniJson.obj(
                    "name" to MiniJson.str(look.name),
                    "dark" to MiniJson.bool(look.dark),
                    "background" to MiniJson.str(look.background),
                    "surface" to MiniJson.str(look.surface),
                    "accent" to MiniJson.str(look.accent),
                    "ink" to MiniJson.str(look.ink),
            "paper" to MiniJson.str(look.paper),
            "outline" to MiniJson.str(look.outline),
            "muted" to MiniJson.str(look.muted),
            "success" to MiniJson.str(look.success),
                    "corner" to MiniJson.num(look.corner),
                    "shadow" to MiniJson.num(look.shadow),
                    "motion" to MiniJson.num(look.motion)
                )
            })
        )
    )

    fun decodeSaved(text: String?): List<Look> {
        if (text.isNullOrBlank()) return emptyList()
        val value = runCatching { MiniJson.parse(text) }.getOrNull() as? JsonValue.Obj ?: return emptyList()
        val array = value.values["looks"] as? JsonValue.Arr ?: return emptyList()
        return array.values.mapNotNull { (it as? JsonValue.Obj)?.let { obj -> read(obj) } }
    }

    private fun read(value: JsonValue.Obj): Look {
        val base = Look.BLIFE
        return Look(
            name = str(value, "name")?.trim().takeUnless { it.isNullOrEmpty() } ?: base.name,
            dark = bool(value, "dark") ?: base.dark,
            background = colourOrNull(str(value, "background")) ?: base.background,
            surface = colourOrNull(str(value, "surface")) ?: base.surface,
            accent = colourOrNull(str(value, "accent")) ?: base.accent,
            ink = colourOrNull(str(value, "ink")) ?: base.ink,
            // A look saved before these roles existed keeps the old defaults rather than a hole.
            paper = colourOrNull(str(value, "paper")) ?: base.paper,
            outline = colourOrNull(str(value, "outline")) ?: base.outline,
            muted = colourOrNull(str(value, "muted")) ?: base.muted,
            success = colourOrNull(str(value, "success")) ?: base.success,
            corner = (num(value, "corner") ?: base.corner.toDouble()).toInt().coerceIn(0, 32),
            shadow = (num(value, "shadow") ?: base.shadow.toDouble()).toInt().coerceIn(0, 5),
            motion = (num(value, "motion") ?: base.motion.toDouble()).toInt().coerceIn(0, 5)
        )
    }

    private fun str(value: JsonValue.Obj, key: String): String? =
        (value.values[key] as? JsonValue.Str)?.value

    private fun num(value: JsonValue.Obj, key: String): Double? =
        (value.values[key] as? JsonValue.Num)?.value?.takeIf { it.isFinite() }

    private fun bool(value: JsonValue.Obj, key: String): Boolean? =
        (value.values[key] as? JsonValue.Bool)?.value

    // ---------- colours ----------

    /** `#RRGGBB` (or `RRGGBB`) as an opaque ARGB long, or null when it is not a colour. */
    fun argb(hex: String?): Long? {
        val clean = hex?.trim()?.removePrefix("#")?.uppercase() ?: return null
        if (clean.length != 6) return null
        if (!clean.all { it in "0123456789ABCDEF" }) return null
        return 0xFF000000L or clean.toLong(16)
    }

    fun hex(argb: Long): String = "#%06X".format(argb and 0xFFFFFFL)

    private fun colourOrNull(hex: String?): String? = argb(hex)?.let { hex(it) }

    /** The surface a card sits on, lifted a little off the ground so it can be seen. */
    fun raised(look: Look): String {
        // The look's own paper role wins: the design names that tone, so the app uses it rather
        // than inventing a blend that only looks close.
        if (argb(look.paper) != null && look.paper != Look.BLIFE.paper) return look.paper
        val ground = argb(look.background) ?: return look.surface
        val surface = argb(look.surface) ?: return look.surface
        val ink = argb(look.ink) ?: Contrast.WHITE
        return hex(Contrast.blend(Contrast.blend(ground, surface, 0.7f), ink, if (look.dark) 0.06f else 0.02f))
    }

    /** A quieter ink for captions, mixed towards the ground. */
    fun muted(look: Look): String {
        // Same rule: a look that names its muted tone keeps it; an old look without one is blended.
        if (argb(look.muted) != null && look.muted != Look.BLIFE.muted) return look.muted
        val ink = argb(look.ink) ?: return look.ink
        val ground = argb(look.background) ?: return look.ink
        return hex(Contrast.blend(ink, ground, 0.38f))
    }

    /** True when the ink can be read on the ground it sits on. */
    fun readable(look: Look): Boolean {
        val ink = argb(look.ink) ?: return false
        val ground = argb(look.background) ?: return false
        return Contrast.ratio(ink, ground) >= Contrast.BODY
    }

    /** The same look with an ink that can be read, when the one he picked cannot be. */
    fun withReadableInk(look: Look): Look {
        if (readable(look)) return look
        val ground = argb(look.background) ?: return look
        val white = Contrast.ratio(Contrast.WHITE, ground) >= Contrast.ratio(Contrast.BLACK, ground)
        return look.copy(ink = hex(if (white) Contrast.WHITE else Contrast.BLACK))
    }

    // ---------- motion and depth ----------

    /** How long the app's small movements take, as a fraction of the standard duration. */
    fun motionScale(look: Look): Float = when (look.motion.coerceIn(0, 5)) {
        0 -> 0f
        1 -> 0.55f
        2 -> 0.8f
        3 -> 1f
        4 -> 1.4f
        else -> 1.9f
    }

    /** The alpha of a card's shadow, straight from the look's depth. */
    fun shadowAlpha(look: Look): Float = look.shadow.coerceIn(0, 5) * 0.07f

    fun cornerDp(look: Look): Int = look.corner.coerceIn(0, 32)
}
