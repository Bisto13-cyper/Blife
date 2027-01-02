package com.blife_os.bisto.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The one colour language of Blife (Notes settings spec §5): every colour the
 * user picks anywhere is stored as normalized `#RRGGBB` text, validated the
 * same way, and read back through here. The shared Color Picker is only a
 * face over this object — swatches, spectrum, HEX/RGB fields, recently used
 * and saved colours all speak these rules, so no section can drift into its
 * own format or its own idea of what a valid colour is.
 *
 * Pure logic only: no Android, no Compose. A colour is `#RRGGBB` text or an
 * opaque ARGB [Long], exactly like [Looks] and [Contrast] already use.
 */
object BlifeColor {

    /** Recently used colours kept, most recent first. */
    const val RECENT_LIMIT = 24

    /** Saved colours kept; saving past this drops nothing silently — see [withSaved]. */
    const val SAVED_LIMIT = 200

    /**
     * Normalized `#RRGGBB` (uppercase, leading `#`), or null when the text is
     * not a colour. Accepts `RRGGBB`, `#RRGGBB`, `#RGB` and `RGB` (the short
     * form doubles each digit, as CSS does); anything else — wrong length,
     * non-hex characters, an alpha channel — is refused rather than guessed.
     */
    fun normalize(text: String?): String? {
        val clean = text?.trim()?.removePrefix("#")?.uppercase() ?: return null
        if (clean.isEmpty() || !clean.all { it in "0123456789ABCDEF" }) return null
        return when (clean.length) {
            3 -> "#" + clean.map { "$it$it" }.joinToString("")
            6 -> "#$clean"
            else -> null
        }
    }

    fun isValid(text: String?): Boolean = normalize(text) != null

    /** Opaque ARGB for a stored colour, or null when it is not one. */
    fun argb(text: String?): Long? =
        normalize(text)?.let { 0xFF000000L or it.removePrefix("#").toLong(16) }

    /** `#RRGGBB` for an ARGB value; alpha is dropped, colours here are opaque. */
    fun hex(argb: Long): String = "#%06X".format(argb and 0xFFFFFFL)

    fun hexOf(red: Int, green: Int, blue: Int): String = hex(
        0xFF000000L or
            (red.coerceIn(0, 255).toLong() shl 16) or
            (green.coerceIn(0, 255).toLong() shl 8) or
            blue.coerceIn(0, 255).toLong()
    )

    /** The three channels of a colour, each 0..255; null when not a colour. */
    fun rgb(text: String?): Triple<Int, Int, Int>? {
        val value = argb(text) ?: return null
        return Triple(
            ((value shr 16) and 0xFFL).toInt(),
            ((value shr 8) and 0xFFL).toInt(),
            (value and 0xFFL).toInt()
        )
    }

    /**
     * One RGB field as typed: a whole number in 0..255, or null. Empty,
     * signed, decimal or out-of-range text is invalid — the picker shows its
     * validation state and keeps the previous valid colour.
     */
    fun channel(text: String): Int? {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > 3 || !clean.all { it.isDigit() }) return null
        return clean.toIntOrNull()?.takeIf { it in 0..255 }
    }

    // ---------- HSV, for the spectrum surface ----------

    /** Hue 0..360, saturation 0..1, value 0..1. */
    data class Hsv(val hue: Float, val saturation: Float, val value: Float)

    fun hsvOf(text: String?): Hsv? {
        val (r, g, b) = rgb(text) ?: return null
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC
        val hue = when {
            delta == 0f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }
        return Hsv(
            hue = (hue + 360f) % 360f,
            saturation = if (maxC == 0f) 0f else delta / maxC,
            value = maxC
        )
    }

    fun hexOf(hsv: Hsv): String {
        val h = ((hsv.hue % 360f) + 360f) % 360f
        val s = hsv.saturation.coerceIn(0f, 1f)
        val v = hsv.value.coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (rf, gf, bf) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return hexOf(
            ((rf + m) * 255f).roundToInt(),
            ((gf + m) * 255f).roundToInt(),
            ((bf + m) * 255f).roundToInt()
        )
    }

    // ---------- swatches ----------

    /**
     * The swatch grid: one grayscale row, then each hue from pale to deep.
     * Generated from HSV so the grid is structured (hues × shades) rather
     * than a hand-picked pile, and every cell is a real selectable colour.
     */
    fun swatchRows(): List<List<String>> {
        val grays = listOf(1f, 0.92f, 0.8f, 0.65f, 0.5f, 0.38f, 0.25f, 0.14f, 0f)
            .map { hexOf(Hsv(0f, 0f, it)) }
        val hues = (0 until 12).map { it * 30f }
        val shades = listOf(
            0.12f to 1f, 0.3f to 1f, 0.55f to 1f, 0.8f to 0.95f,
            1f to 0.85f, 1f to 0.65f, 1f to 0.45f, 0.85f to 0.3f
        )
        return listOf(grays) + hues.map { hue ->
            shades.map { (saturation, value) -> hexOf(Hsv(hue, saturation, value)) }
        }
    }

    // ---------- recently used ----------

    /**
     * [recent] after [applied] was actually applied (never for a preview or
     * a cancel): the colour moves to the front, duplicates collapse, and the
     * history stays bounded. An invalid colour changes nothing.
     */
    fun withRecent(recent: List<String>, applied: String?): List<String> {
        val colour = normalize(applied) ?: return recent.mapNotNull { normalize(it) }
            .distinct().take(RECENT_LIMIT)
        return (listOf(colour) + recent.mapNotNull { normalize(it) })
            .distinct().take(RECENT_LIMIT)
    }

    fun encodeRecent(recent: List<String>): String =
        recent.mapNotNull { normalize(it) }.distinct().take(RECENT_LIMIT).joinToString(",")

    fun decodeRecent(stored: String?): List<String> =
        stored.orEmpty().split(",").mapNotNull { normalize(it) }
            .distinct().take(RECENT_LIMIT)

    // ---------- saved colours ----------

    /** A colour the user explicitly saved, under a name of his choosing. */
    data class SavedColor(val name: String, val hex: String)

    /**
     * [saved] with [colour] added under [name]. The same colour saved again
     * renames its entry instead of duplicating it; a name already used by a
     * different colour gets a numbered sibling ("My Blue 2"), the same rule
     * saved looks use. A blank name falls back to the hex itself. At the
     * limit the oldest entry is *not* silently dropped: the list is returned
     * unchanged and the caller can say so — see [savedFull].
     */
    fun withSaved(saved: List<SavedColor>, name: String, colour: String?): List<SavedColor> {
        val hex = normalize(colour) ?: return saved
        val cleanName = name.trim().ifEmpty { hex }
        val sameColour = saved.indexOfFirst { normalize(it.hex) == hex }
        if (sameColour >= 0) {
            val renamed = saved.toMutableList()
            renamed[sameColour] = SavedColor(freeName(cleanName, saved, except = sameColour), hex)
            return renamed
        }
        if (saved.size >= SAVED_LIMIT) return saved
        return saved + SavedColor(freeName(cleanName, saved), hex)
    }

    fun savedFull(saved: List<SavedColor>, colour: String?): Boolean {
        val hex = normalize(colour) ?: return false
        return saved.size >= SAVED_LIMIT && saved.none { normalize(it.hex) == hex }
    }

    fun withoutSaved(saved: List<SavedColor>, hex: String): List<SavedColor> {
        val target = normalize(hex) ?: return saved
        return saved.filterNot { normalize(it.hex) == target }
    }

    fun renamedSaved(saved: List<SavedColor>, hex: String, name: String): List<SavedColor> {
        val target = normalize(hex) ?: return saved
        val cleanName = name.trim().ifEmpty { target }
        val index = saved.indexOfFirst { normalize(it.hex) == target }
        if (index < 0) return saved
        val next = saved.toMutableList()
        next[index] = SavedColor(freeName(cleanName, saved, except = index), target)
        return next
    }

    private fun freeName(base: String, saved: List<SavedColor>, except: Int = -1): String {
        fun taken(candidate: String): Boolean = saved.withIndex().any { (index, entry) ->
            index != except && entry.name.equals(candidate, ignoreCase = true)
        }
        if (!taken(base)) return base
        var suffix = 2
        while (taken("$base $suffix")) suffix += 1
        return "$base $suffix"
    }

    fun encodeSaved(saved: List<SavedColor>): String = MiniJson.write(
        MiniJson.obj(
            "kind" to MiniJson.str("blife.savedColors"),
            "version" to MiniJson.num(1),
            "colors" to MiniJson.arr(saved.mapNotNull { entry ->
                normalize(entry.hex)?.let { hex ->
                    MiniJson.obj(
                        "name" to MiniJson.str(entry.name.ifBlank { hex }),
                        "hex" to MiniJson.str(hex)
                    )
                }
            })
        )
    )

    fun decodeSaved(stored: String?): List<SavedColor> {
        if (stored.isNullOrBlank()) return emptyList()
        val root = runCatching { MiniJson.parse(stored) }.getOrNull() as? JsonValue.Obj
            ?: return emptyList()
        val array = root.values["colors"] as? JsonValue.Arr ?: return emptyList()
        val seen = mutableSetOf<String>()
        return array.values.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val hex = normalize((obj.values["hex"] as? JsonValue.Str)?.value)
                ?: return@mapNotNull null
            if (!seen.add(hex)) return@mapNotNull null
            val name = (obj.values["name"] as? JsonValue.Str)?.value?.trim()
                ?.takeIf { it.isNotEmpty() } ?: hex
            SavedColor(name, hex)
        }.take(SAVED_LIMIT)
    }


    // ---------- HSL + adjustments (Phase 3 Smart Color Engine) ----------

    /** Hue 0..360, saturation 0..1, lightness 0..1 (CSS HSL). */
    data class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

    /** HSL of a colour, or null when malformed — never a guessed colour. */
    fun hslOf(text: String?): Hsl? {
        val (r, g, b) = rgb(text) ?: return null
        val rf = r / 255f; val gf = g / 255f; val bf = b / 255f
        val maxC = max(rf, max(gf, bf)); val minC = min(rf, min(gf, bf))
        val delta = maxC - minC
        val lightness = (maxC + minC) / 2f
        val saturation = when {
            delta == 0f -> 0f
            lightness > 0.5f -> delta / (2f - maxC - minC)
            else -> delta / (maxC + minC)
        }
        val hue = when {
            delta == 0f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }
        return Hsl((hue + 360f) % 360f, saturation.coerceIn(0f, 1f), lightness)
    }

    /** `#RRGGBB` for HSL; hue wraps, saturation/lightness clamp. NaN-safe. */
    fun hexOf(hsl: Hsl): String {
        fun clean(v: Float, fallback: Float) = if (v.isNaN()) fallback else v
        val h = ((clean(hsl.hue, 0f) % 360f) + 360f) % 360f
        val s = clean(hsl.saturation, 0f).coerceIn(0f, 1f)
        val l = clean(hsl.lightness, 0f).coerceIn(0f, 1f)
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (rf, gf, bf) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return hexOf(
            ((rf + m) * 255f).roundToInt(),
            ((gf + m) * 255f).roundToInt(),
            ((bf + m) * 255f).roundToInt()
        )
    }

    /** Lightness moved by [amount] (-1..1, clamped); null when malformed. */
    fun adjustLightness(text: String?, amount: Float): String? {
        val hsl = hslOf(text) ?: return null
        val step = if (amount.isNaN()) 0f else amount.coerceIn(-1f, 1f)
        return hexOf(hsl.copy(lightness = (hsl.lightness + step).coerceIn(0f, 1f)))
    }

    fun lighten(text: String?, amount: Float = 0.1f): String? =
        adjustLightness(text, abs(amount))

    fun darken(text: String?, amount: Float = 0.1f): String? =
        adjustLightness(text, -abs(amount))

    /** Saturation moved by [amount] (-1..1, clamped); null when malformed. */
    fun adjustSaturation(text: String?, amount: Float): String? {
        val hsl = hslOf(text) ?: return null
        val step = if (amount.isNaN()) 0f else amount.coerceIn(-1f, 1f)
        return hexOf(hsl.copy(saturation = (hsl.saturation + step).coerceIn(0f, 1f)))
    }

    /** Hue rotated by [degrees] (wraps); null when malformed. */
    fun rotateHue(text: String?, degrees: Float): String? {
        val hsl = hslOf(text) ?: return null
        if (degrees.isNaN()) return normalize(text)
        return hexOf(hsl.copy(hue = hsl.hue + degrees))
    }

    /**
     * [steps] tints toward white, lightest last, excluding the base itself.
     * Deterministic; empty for a malformed colour or non-positive steps.
     */
    fun tints(text: String?, steps: Int = 4): List<String> {
        val hsl = hslOf(text) ?: return emptyList()
        if (steps <= 0) return emptyList()
        val n = steps.coerceAtMost(16)
        return (1..n).map { i ->
            hexOf(hsl.copy(lightness = hsl.lightness + (1f - hsl.lightness) * i / (n + 1f)))
        }
    }

    /** [steps] shades toward black, darkest last, excluding the base itself. */
    fun shades(text: String?, steps: Int = 4): List<String> {
        val hsl = hslOf(text) ?: return emptyList()
        if (steps <= 0) return emptyList()
        val n = steps.coerceAtMost(16)
        return (1..n).map { i ->
            hexOf(hsl.copy(lightness = hsl.lightness * (1f - i / (n + 1f))))
        }
    }

    // ---------- harmony (deterministic, hue-wheel rules) ----------

    enum class Harmony { COMPLEMENTARY, ANALOGOUS, TRIADIC, TETRADIC, MONOCHROMATIC, SHADES_TINTS }

    /**
     * A harmony palette from one base colour, base first. Pure hue/lightness
     * arithmetic — same input, same output, on every device. Malformed input
     * yields an empty list rather than an invented palette.
     *  - complementary: base, +180, and a lighter/darker step of each (4)
     *  - analogous: -30, base, +30, +60 (4)
     *  - triadic: base, +120, +240 (3)
     *  - tetradic: base, +60, +180, +240 (rectangle, 4)
     *  - monochromatic: same hue/saturation, lightness 0.25/0.45/base/0.7/0.88
     *  - shades/tints: darkest shade … base … lightest tint (5)
     */
    fun harmony(text: String?, kind: Harmony): List<String> {
        val base = normalize(text) ?: return emptyList()
        val hsl = hslOf(base) ?: return emptyList()
        fun at(degrees: Float, lightness: Float = hsl.lightness, saturation: Float = hsl.saturation) =
            hexOf(Hsl(hsl.hue + degrees, saturation, lightness.coerceIn(0.05f, 0.95f)))
        return when (kind) {
            Harmony.COMPLEMENTARY -> listOf(
                base, at(180f),
                at(0f, hsl.lightness + 0.22f), at(180f, hsl.lightness - 0.22f)
            )
            Harmony.ANALOGOUS -> listOf(at(-30f), base, at(30f), at(60f))
            Harmony.TRIADIC -> listOf(base, at(120f), at(240f))
            Harmony.TETRADIC -> listOf(base, at(60f), at(180f), at(240f))
            Harmony.MONOCHROMATIC -> listOf(0.25f, 0.45f, hsl.lightness, 0.7f, 0.88f)
                .map { hexOf(hsl.copy(lightness = it)) }.distinct()
            Harmony.SHADES_TINTS ->
                shades(base, 2).reversed() + base + tints(base, 2)
        }.mapNotNull { normalize(it) }.distinct()
    }

    // ---------- contrast hint ----------

    /**
     * True when [colour] would be hard to read on [ground] (below the body
     * text floor). The picker warns; it never silently replaces the choice.
     */
    fun lowContrast(colour: String?, ground: String?): Boolean {
        val ink = argb(colour) ?: return false
        val back = argb(ground) ?: return false
        return Contrast.ratio(ink, back) < Contrast.BODY
    }
}
