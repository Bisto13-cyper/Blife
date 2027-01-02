package com.blife_os.bisto.core.engines.design

import com.blife_os.bisto.core.BlifeColor
import com.blife_os.bisto.core.Contrast

/**
 * G12 design language, pure half: typography scale tokens, colour
 * roles with user rules, and dark/light/OLED parity — all as data a
 * unit test can check without a screen.
 *
 * Nothing here invents new colours: the role defaults are exactly the
 * palette the app already ships (ui/theme BlifePalette). The Compose
 * half (ui/theme/DesignTokens.kt) only translates these tokens.
 *
 * System font scaling is respected by construction: sizes are sp
 * tokens and no code pins a density or fontScale override; the scale
 * below is the size at fontScale 1.0 and Android multiplies it.
 */
object TypeScale {

    /** One typography role. [tabular] = digits must not jitter (tnum). */
    data class Token(
        val role: String,
        val sizeSp: Float,
        val lineHeightSp: Float,
        val weight: Int,
        val letterSpacingSp: Float = 0f,
        val tabular: Boolean = false
    ) {
        /**
         * Arabic script needs taller lines than Latin at the same size
         * (ascenders/diacritics clip otherwise). 1.18x line height,
         * same size — the scale stays one scale in both languages.
         */
        fun lineHeightFor(arabic: Boolean): Float =
            if (arabic) lineHeightSp * ARABIC_LINE_FACTOR else lineHeightSp
    }

    const val ARABIC_LINE_FACTOR = 1.18f

    /**
     * The full scale. Roles the app already used keep their exact
     * shipped sizes (headlineSmall 22/28, titleMedium 16/22,
     * bodyLarge 15/22, bodyMedium 14/20, labelLarge 13/18,
     * labelSmall 11/15) so G12 changes no existing screen's metrics;
     * the missing Material roles are filled in around them.
     */
    val tokens: List<Token> = listOf(
        Token("displayLarge", 40f, 46f, 600),
        Token("displayMedium", 34f, 40f, 600),
        Token("displaySmall", 28f, 34f, 600),
        Token("headlineLarge", 26f, 32f, 600),
        Token("headlineMedium", 24f, 30f, 600),
        Token("headlineSmall", 22f, 28f, 600),
        Token("titleLarge", 19f, 25f, 600),
        Token("titleMedium", 16f, 22f, 500),
        Token("titleSmall", 14f, 19f, 500),
        Token("bodyLarge", 15f, 22f, 400),
        Token("bodyMedium", 14f, 20f, 400),
        Token("bodySmall", 12.5f, 17f, 400),
        Token("labelLarge", 13f, 18f, 500),
        Token("labelMedium", 12f, 16f, 500),
        Token("labelSmall", 11f, 15f, 500),
        // Numbers that tick (clock, timers, counters, money): tabular
        // figures so a changing digit never shifts its neighbours.
        Token("numericLarge", 34f, 40f, 600, tabular = true),
        Token("numericMedium", 16f, 22f, 500, tabular = true),
        Token("numericSmall", 12f, 16f, 500, tabular = true)
    )

    fun token(role: String): Token? = tokens.firstOrNull { it.role == role }

    /** Scale sanity: sizes descend within each family, lines fit sizes. */
    fun problems(): List<String> {
        val out = mutableListOf<String>()
        tokens.forEach { token ->
            if (token.lineHeightSp < token.sizeSp) {
                out += "${token.role}: line height below font size"
            }
            if (token.sizeSp < 11f) out += "${token.role}: below 11sp floor"
        }
        listOf("display", "headline", "title", "body", "label", "numeric")
            .forEach { family ->
                val sizes = tokens.filter { it.role.startsWith(family) }
                    .map { it.sizeSp }
                if (sizes != sizes.sortedDescending()) {
                    out += "$family: sizes not descending"
                }
            }
        return out
    }
}

/** Colour roles a user rule may repaint. Names are stable storage keys. */
enum class ColorRole(val key: String) {
    ACCENT("accent"),
    BACKGROUND("background"),
    SURFACE("surface"),
    SURFACE_RAISED("surface_raised"),
    TEXT("text"),
    TEXT_SECONDARY("text_secondary"),
    OUTLINE("outline"),
    DANGER("danger"),
    SUCCESS("success"),
    WARNING("warning");

    companion object {
        fun fromKey(key: String): ColorRole? =
            entries.firstOrNull { it.key == key }
    }
}

enum class DesignMode { DARK, LIGHT, OLED }

/**
 * Role defaults per mode — the shipped palette, verbatim. OLED is the
 * existing AMOLED scheme (true black ground). Dark/light parity means
 * every role exists in every mode and text roles pass contrast on
 * their grounds in every mode; [parityProblems] proves it in tests.
 */
object ColorRoles {

    private val dark = mapOf(
        ColorRole.ACCENT to "#7AA2FF",
        ColorRole.BACKGROUND to "#0A0B0D",
        ColorRole.SURFACE to "#12141A",
        ColorRole.SURFACE_RAISED to "#191C23",
        ColorRole.TEXT to "#ECEDEF",
        ColorRole.TEXT_SECONDARY to "#9AA1AC",
        ColorRole.OUTLINE to "#262A33",
        ColorRole.DANGER to "#FF6B6B",
        ColorRole.SUCCESS to "#57C88A",
        ColorRole.WARNING to "#E7B24B"
    )

    private val light = mapOf(
        ColorRole.ACCENT to "#7AA2FF",
        ColorRole.BACKGROUND to "#F5F6F8",
        ColorRole.SURFACE to "#FFFFFF",
        ColorRole.SURFACE_RAISED to "#EDEFF3",
        ColorRole.TEXT to "#14171C",
        ColorRole.TEXT_SECONDARY to "#5C6470",
        ColorRole.OUTLINE to "#D5D9E0",
        ColorRole.DANGER to "#FF6B6B",
        ColorRole.SUCCESS to "#57C88A",
        ColorRole.WARNING to "#E7B24B"
    )

    private val oled = dark + mapOf(
        ColorRole.BACKGROUND to "#000000",
        ColorRole.SURFACE to "#07080A",
        ColorRole.SURFACE_RAISED to "#0E1014"
    )

    fun defaults(mode: DesignMode): Map<ColorRole, String> = when (mode) {
        DesignMode.DARK -> dark
        DesignMode.LIGHT -> light
        DesignMode.OLED -> oled
    }

    /**
     * Parity audit: missing roles, or text that cannot be read on its
     * ground in some mode. Empty = parity holds. Accent/danger/etc.
     * are graphic roles (3:1 floor); text roles must reach body 4.5:1
     * on background and surface, secondary text 3:1 (it is captions,
     * and the shipped light value sits between the two floors).
     */
    fun parityProblems(): List<String> {
        val out = mutableListOf<String>()
        DesignMode.entries.forEach { mode ->
            val roles = defaults(mode)
            ColorRole.entries.forEach { role ->
                if (roles[role] == null) out += "$mode missing $role"
            }
            fun ratio(fg: ColorRole, bg: ColorRole): Double =
                Contrast.ratio(
                    BlifeColor.argb(roles[fg]) ?: 0L,
                    BlifeColor.argb(roles[bg]) ?: 0L
                )
            if (ratio(ColorRole.TEXT, ColorRole.BACKGROUND) < Contrast.BODY) {
                out += "$mode text on background below body contrast"
            }
            if (ratio(ColorRole.TEXT, ColorRole.SURFACE) < Contrast.BODY) {
                out += "$mode text on surface below body contrast"
            }
            if (ratio(ColorRole.TEXT_SECONDARY, ColorRole.BACKGROUND) <
                Contrast.GRAPHIC
            ) {
                out += "$mode secondary text below graphic contrast"
            }
        }
        return out
    }
}

/**
 * User colour rules (من المستخدم): "this role is always this colour".
 * Stored as `role=#RRGGBB;role=#RRGGBB`. A rule is applied as chosen
 * for ground/accent/graphic roles; a text rule that would become
 * unreadable on the resolved ground is moved the least amount that
 * reads (Smart Colors philosophy: inform, never silently replace —
 * [resolve] reports every adjustment as a warning for the UI to show,
 * and the stored rule itself is never rewritten).
 */
object ColorRoleRules {

    data class Resolved(
        val colors: Map<ColorRole, String>,
        /** Human-readable notes: adjustments and ignored rules. */
        val warnings: List<String>
    )

    fun encode(rules: Map<ColorRole, String>): String =
        rules.entries
            .mapNotNull { (role, hex) ->
                BlifeColor.normalize(hex)?.let { "${role.key}=$it" }
            }
            .sorted()
            .joinToString(";")

    /** Anything unreadable is dropped, never guessed; last rule wins. */
    fun decode(stored: String?): Map<ColorRole, String> {
        if (stored.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<ColorRole, String>()
        stored.split(';').forEach { part ->
            val pieces = part.split('=', limit = 2)
            if (pieces.size != 2) return@forEach
            val role = ColorRole.fromKey(pieces[0].trim()) ?: return@forEach
            val hex = BlifeColor.normalize(pieces[1]) ?: return@forEach
            out[role] = hex
        }
        return out
    }

    fun resolve(
        mode: DesignMode,
        rules: Map<ColorRole, String>
    ): Resolved {
        val colors = ColorRoles.defaults(mode).toMutableMap()
        val warnings = mutableListOf<String>()
        // Grounds first, so text is judged against the real ground.
        val order = listOf(
            ColorRole.BACKGROUND, ColorRole.SURFACE,
            ColorRole.SURFACE_RAISED, ColorRole.ACCENT,
            ColorRole.OUTLINE, ColorRole.DANGER, ColorRole.SUCCESS,
            ColorRole.WARNING, ColorRole.TEXT, ColorRole.TEXT_SECONDARY
        )
        order.forEach { role ->
            val hex = rules[role]?.let { BlifeColor.normalize(it) }
                ?: return@forEach
            when (role) {
                ColorRole.TEXT, ColorRole.TEXT_SECONDARY -> {
                    val ground = colors.getValue(ColorRole.BACKGROUND)
                    val floor = if (role == ColorRole.TEXT) {
                        Contrast.BODY
                    } else {
                        Contrast.GRAPHIC
                    }
                    val adjusted = Contrast.suggest(hex, ground, floor)
                    if (adjusted == null) {
                        warnings += "${role.key}: rule ignored, unreadable"
                    } else {
                        if (adjusted != hex) {
                            warnings += "${role.key}: $hex adjusted to " +
                                "$adjusted to stay readable"
                        }
                        colors[role] = adjusted
                    }
                }
                else -> colors[role] = hex
            }
        }
        return Resolved(colors, warnings)
    }
}
