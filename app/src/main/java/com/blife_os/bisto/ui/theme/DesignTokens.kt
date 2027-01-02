package com.blife_os.bisto.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.core.BlifeColor
import com.blife_os.bisto.core.engines.design.ColorRole
import com.blife_os.bisto.core.engines.design.ColorRoleRules
import com.blife_os.bisto.core.engines.design.DesignMode
import com.blife_os.bisto.core.engines.design.TypeScale

/**
 * G12 Compose half of the design language: translates the pure tokens
 * (core/engines/design) into Material typography and colours.
 *
 * System scaling: every size is sp and nothing overrides density or
 * fontScale, so the user's system font size multiplies the whole
 * scale. Arabic gets the taller line heights from the token table.
 * Numeric styles carry tabular figures (tnum) so ticking digits —
 * clock, timers, counters — never shift their neighbours.
 */
object BlifeType {

    private fun style(role: String, arabic: Boolean): TextStyle {
        val token = TypeScale.token(role)
            ?: error("unknown type role $role")
        return TextStyle(
            fontSize = token.sizeSp.sp,
            lineHeight = token.lineHeightFor(arabic).sp,
            fontWeight = when (token.weight) {
                600 -> FontWeight.SemiBold
                500 -> FontWeight.Medium
                else -> FontWeight.Normal
            },
            letterSpacing = token.letterSpacingSp.sp,
            fontFeatureSettings = if (token.tabular) "tnum" else null
        )
    }

    fun typography(arabic: Boolean): Typography = Typography(
        displayLarge = style("displayLarge", arabic),
        displayMedium = style("displayMedium", arabic),
        displaySmall = style("displaySmall", arabic),
        headlineLarge = style("headlineLarge", arabic),
        headlineMedium = style("headlineMedium", arabic),
        headlineSmall = style("headlineSmall", arabic),
        titleLarge = style("titleLarge", arabic),
        titleMedium = style("titleMedium", arabic),
        titleSmall = style("titleSmall", arabic),
        bodyLarge = style("bodyLarge", arabic),
        bodyMedium = style("bodyMedium", arabic),
        bodySmall = style("bodySmall", arabic),
        labelLarge = style("labelLarge", arabic),
        labelMedium = style("labelMedium", arabic),
        labelSmall = style("labelSmall", arabic)
    )

    /** Tabular number styles for ticking values. */
    fun numericLarge(arabic: Boolean): TextStyle = style("numericLarge", arabic)
    fun numericMedium(arabic: Boolean): TextStyle = style("numericMedium", arabic)
    fun numericSmall(arabic: Boolean): TextStyle = style("numericSmall", arabic)
}

/** True when the current locale is Arabic (taller line heights). */
@Composable
@ReadOnlyComposable
fun isArabicLocale(): Boolean =
    LocalConfiguration.current.locales[0]?.language == "ar"

/** Resolved role colours for a mode with the user's rules applied. */
fun resolvedRoleColors(
    mode: DesignMode,
    rules: Map<ColorRole, String>
): Map<ColorRole, Color> =
    ColorRoleRules.resolve(mode, rules).colors.mapValues { (_, hex) ->
        Color(BlifeColor.argb(hex) ?: 0xFF000000L)
    }
