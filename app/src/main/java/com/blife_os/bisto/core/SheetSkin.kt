package com.blife_os.bisto.core

/**
 * What a sheet is printed on.
 *
 * Four looks, and one of them is his own colour. Each look comes with an ink chosen for it, so a
 * dark table never gets dark text: the reading colour is computed from the ground, not guessed.
 */
enum class SheetTintKind { AUTO, BLACK, SILVER, GOLD, CUSTOM }

data class SheetSkin(
    val ground: Long,
    val ink: Long,
    val headerGround: Long,
    val line: Long,
    /** True when the table paints its own ground instead of the app's. */
    val painted: Boolean,
    /** The computed area: the column footers and the special rows. */
    val computedGround: Long = headerGround
)

object SheetTints {

    const val BLACK_GROUND = 0xFF0E0E12L
    const val SILVER_GROUND = 0xFFDCDFE4L
    const val GOLD_GROUND = 0xFFE0BF77L

    fun key(kind: SheetTintKind, custom: String? = null): String = when (kind) {
        SheetTintKind.CUSTOM -> custom?.takeIf { it.isNotBlank() } ?: "auto"
        else -> kind.name.lowercase()
    }

    fun kindOf(stored: String?): SheetTintKind {
        val clean = stored?.trim()?.lowercase().orEmpty()
        val named = SheetTintKind.entries.firstOrNull { it.name.lowercase() == clean }
        return when {
            named != null && named != SheetTintKind.CUSTOM -> named
            // A colour he picked is stored as #RRGGBB, so a value that reads as a colour is his own.
            parseHex(stored) != null -> SheetTintKind.CUSTOM
            else -> SheetTintKind.AUTO
        }
    }

    /**
     * The colours to draw with. [themeGround] and [themeInk] are what the app is already using, so
     * the default look keeps following the app's theme instead of freezing a colour.
     */
    fun skin(stored: String?, themeGround: Long, themeInk: Long): SheetSkin {
        val kind = kindOf(stored)
        val ground = when (kind) {
            SheetTintKind.AUTO -> themeGround
            SheetTintKind.BLACK -> BLACK_GROUND
            SheetTintKind.SILVER -> SILVER_GROUND
            SheetTintKind.GOLD -> GOLD_GROUND
            SheetTintKind.CUSTOM -> parseHex(stored) ?: themeGround
        }
        val painted = kind != SheetTintKind.AUTO
        val ink = when (kind) {
            SheetTintKind.AUTO -> themeInk
            else -> Contrast.readable(ground)
        }
        val header = when (kind) {
            SheetTintKind.AUTO -> themeGround
            // A header a step away from the ground, so the first row does not melt into the table.
            else -> if (Contrast.luminance(ground) > 0.5) Contrast.blend(ground, Contrast.BLACK, 0.12f)
            else Contrast.blend(ground, Contrast.WHITE, 0.12f)
        }
        val line = if (Contrast.luminance(ground) > 0.5) Contrast.blend(ground, Contrast.BLACK, 0.25f)
        else Contrast.blend(ground, Contrast.WHITE, 0.25f)
        return SheetSkin(ground = ground, ink = ink, headerGround = header, line = line, painted = painted)
    }

    /**
     * The colours for a sheet: its own theme when it has one, otherwise the tint it was given
     * before themes existed, so no existing sheet changes appearance.
     */
    fun skinFor(theme: SheetTheme, tint: String?, themeGround: Long, themeInk: Long): SheetSkin {
        if (theme.blank) return skin(tint, themeGround, themeInk)
        val palette = SheetThemes.resolve(theme, themeGround, themeInk)
        return SheetSkin(
            ground = palette.ground,
            ink = palette.ink,
            headerGround = palette.header,
            line = palette.line,
            painted = palette.painted,
            computedGround = palette.computed
        )
    }

    /** Reads a colour he typed or picked, in #RRGGBB or #AARRGGBB, and refuses anything else. */
    fun parseHex(value: String?): Long? {
        val clean = value?.trim()?.removePrefix("#") ?: return null
        if (clean.length != 6 && clean.length != 8) return null
        val digits = clean.toLongOrNull(16) ?: return null
        return if (clean.length == 6) 0xFF000000L or digits else digits
    }

    fun toHex(argb: Long): String = "#%06X".format(argb and 0xFFFFFFL)
}
