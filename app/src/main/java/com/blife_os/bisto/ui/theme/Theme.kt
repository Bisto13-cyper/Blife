package com.blife_os.bisto.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.blife_os.bisto.core.AccentChoice
import com.blife_os.bisto.core.Look
import com.blife_os.bisto.core.Looks
import com.blife_os.bisto.core.ThemeMode

/**
 * The whole look of Blife lives in this file: near-black surfaces, one accent, no gradients.
 * Change these values to re-skin every screen.
 */
object BlifePalette {
    val Background = Color(0xFF0A0B0D)
    val Surface = Color(0xFF12141A)
    val SurfaceRaised = Color(0xFF191C23)
    val Outline = Color(0xFF262A33)
    val TextPrimary = Color(0xFFECEDEF)
    val TextSecondary = Color(0xFF9AA1AC)
    val Accent = Color(0xFF7AA2FF)
    val AccentMuted = Color(0xFF24304F)
    val Danger = Color(0xFFFF6B6B)
    val Success = Color(0xFF57C88A)
    val Warning = Color(0xFFE7B24B)

    // Light grounds, for the day slots. Same structure, inverted weight.
    val LightBackground = Color(0xFFF5F6F8)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceRaised = Color(0xFFEDEFF3)
    val LightOutline = Color(0xFFD5D9E0)
    val LightTextPrimary = Color(0xFF14171C)
    val LightTextSecondary = Color(0xFF5C6470)

    /** The accents offered in the theme settings. Silver is the one the mark is drawn in. */
    fun accent(choice: AccentChoice): Color = when (choice) {
        AccentChoice.SILVER -> Color(0xFFC9D1DC)
        AccentChoice.BLUE -> Color(0xFF7AA2FF)
        AccentChoice.GREEN -> Color(0xFF57C88A)
        AccentChoice.AMBER -> Color(0xFFE7B24B)
        AccentChoice.RED -> Color(0xFFFF6B6B)
        // The four he asked for as pinned themes, kept at their own value rather than tinted:
        // a navy ground reads as navy, not as blue with the light turned down.
        AccentChoice.NAVY -> Color(0xFF2E5AA8)
        AccentChoice.CRIMSON -> Color(0xFFB60C26)
        AccentChoice.EMERALD -> Color(0xFF006A4E)
        AccentChoice.ROSE -> Color(0xFFCD9575)
    }

    /**
     * The app's colours are not flat any more: a surface is a wash of its own colour that fades
     * out, so a screen has depth without a picture behind it. It is built from the theme's own
     * colours, so dark, AMOLED and light each keep their own ground.
     */
    fun wash(color: Color, dark: Boolean): Brush = Brush.verticalGradient(
        listOf(
            color.copy(alpha = if (dark) 0.34f else 0.22f),
            color.copy(alpha = if (dark) 0.04f else 0.03f)
        )
    )

    /** The page behind everything: the accent at the top fading into the background colour. */
    fun page(dark: Boolean, amoled: Boolean, accent: Color): Brush {
        val ground = groundColor(dark, amoled)
        // The wash is mixed into the ground rather than laid over it with alpha: a see-through
        // stop would show whatever colour the window happens to be, which is what turned the light
        // theme into grey-on-grey.
        val top = androidx.compose.ui.graphics.lerp(ground, accent, if (dark) 0.18f else 0.10f)
        return Brush.verticalGradient(listOf(top, ground, ground))
    }

    fun groundColor(dark: Boolean, amoled: Boolean): Color = when {
        amoled -> Color(0xFF000000)
        dark -> Background
        else -> LightBackground
    }

    fun accentContainer(choice: AccentChoice, dark: Boolean): Color {
        val base = accent(choice)
        return if (dark) base.copy(alpha = 0.18f) else base.copy(alpha = 0.22f)
    }
}

private fun darkScheme(accent: Color, accentContainer: Color, background: Color, surface: Color, surfaceRaised: Color) = darkColorScheme(
    primary = accent,
    onPrimary = BlifePalette.Background,
    primaryContainer = accentContainer,
    onPrimaryContainer = BlifePalette.TextPrimary,
    secondary = BlifePalette.TextSecondary,
    onSecondary = BlifePalette.Background,
    background = background,
    onBackground = BlifePalette.TextPrimary,
    surface = surface,
    onSurface = BlifePalette.TextPrimary,
    surfaceVariant = surfaceRaised,
    onSurfaceVariant = BlifePalette.TextSecondary,
    surfaceContainer = surface,
    surfaceContainerHigh = surfaceRaised,
    outline = BlifePalette.Outline,
    outlineVariant = BlifePalette.Outline,
    error = BlifePalette.Danger,
    onError = BlifePalette.Background,
    scrim = Color(0xCC000000)
)

private fun lightScheme(accent: Color, accentContainer: Color) = lightColorScheme(
    primary = accent,
    onPrimary = Color(0xFF0A0B0D),
    primaryContainer = accentContainer,
    onPrimaryContainer = BlifePalette.LightTextPrimary,
    secondary = BlifePalette.LightTextSecondary,
    onSecondary = Color(0xFFFFFFFF),
    background = BlifePalette.LightBackground,
    onBackground = BlifePalette.LightTextPrimary,
    surface = BlifePalette.LightSurface,
    onSurface = BlifePalette.LightTextPrimary,
    surfaceVariant = BlifePalette.LightSurfaceRaised,
    onSurfaceVariant = BlifePalette.LightTextSecondary,
    surfaceContainer = BlifePalette.LightSurface,
    surfaceContainerHigh = BlifePalette.LightSurfaceRaised,
    outline = BlifePalette.LightOutline,
    outlineVariant = BlifePalette.LightOutline,
    error = BlifePalette.Danger,
    onError = Color(0xFFFFFFFF),
    scrim = Color(0xCC000000)
)

private val BlifeColorScheme = darkColorScheme(
    primary = BlifePalette.Accent,
    onPrimary = BlifePalette.Background,
    primaryContainer = BlifePalette.AccentMuted,
    onPrimaryContainer = BlifePalette.TextPrimary,
    secondary = BlifePalette.TextSecondary,
    onSecondary = BlifePalette.Background,
    background = BlifePalette.Background,
    onBackground = BlifePalette.TextPrimary,
    surface = BlifePalette.Surface,
    onSurface = BlifePalette.TextPrimary,
    surfaceVariant = BlifePalette.SurfaceRaised,
    onSurfaceVariant = BlifePalette.TextSecondary,
    surfaceContainer = BlifePalette.Surface,
    surfaceContainerHigh = BlifePalette.SurfaceRaised,
    outline = BlifePalette.Outline,
    outlineVariant = BlifePalette.Outline,
    error = BlifePalette.Danger,
    onError = BlifePalette.Background,
    scrim = Color(0xCC000000)
)

/**
 * G12: typography comes from the design-language tokens
 * (core/engines/design/TypeScale via [BlifeType]). Roles the app
 * already used keep their exact shipped sizes; Arabic line heights
 * are taller; system font scaling multiplies the sp scale untouched.
 */
@Composable
private fun blifeTypography(): Typography {
    // isArabicLocale() is @Composable, so read it here — the remember
    // calculation lambda is not a composable context.
    val arabic = isArabicLocale()
    return androidx.compose.runtime.remember(arabic) {
        BlifeType.typography(arabic)
    }
}

/**
 * User colour rules (G12) laid over a scheme. With no rules the
 * scheme is returned untouched — current colours are kept exactly.
 * Success/warning have no Material slot; they stay available as role
 * colours via [resolvedRoleColors] for components that paint them.
 */
private fun applyRoleRules(
    scheme: ColorScheme,
    mode: com.blife_os.bisto.core.engines.design.DesignMode,
    rules: Map<com.blife_os.bisto.core.engines.design.ColorRole, String>
): ColorScheme {
    if (rules.isEmpty()) return scheme
    val colors = resolvedRoleColors(mode, rules)
    fun role(
        role: com.blife_os.bisto.core.engines.design.ColorRole,
        fallback: Color
    ): Color = if (role in rules) colors[role] ?: fallback else fallback
    val text = role(
        com.blife_os.bisto.core.engines.design.ColorRole.TEXT, scheme.onSurface
    )
    val secondary = role(
        com.blife_os.bisto.core.engines.design.ColorRole.TEXT_SECONDARY,
        scheme.onSurfaceVariant
    )
    val surface = role(
        com.blife_os.bisto.core.engines.design.ColorRole.SURFACE, scheme.surface
    )
    val raised = role(
        com.blife_os.bisto.core.engines.design.ColorRole.SURFACE_RAISED,
        scheme.surfaceVariant
    )
    val outline = role(
        com.blife_os.bisto.core.engines.design.ColorRole.OUTLINE, scheme.outline
    )
    return scheme.copy(
        primary = role(
            com.blife_os.bisto.core.engines.design.ColorRole.ACCENT, scheme.primary
        ),
        background = role(
            com.blife_os.bisto.core.engines.design.ColorRole.BACKGROUND,
            scheme.background
        ),
        surface = surface,
        surfaceContainer = surface,
        surfaceVariant = raised,
        surfaceContainerHigh = raised,
        onBackground = text,
        onSurface = text,
        onPrimaryContainer = text,
        secondary = secondary,
        onSurfaceVariant = secondary,
        outline = outline,
        outlineVariant = outline,
        error = role(
            com.blife_os.bisto.core.engines.design.ColorRole.DANGER, scheme.error
        )
    )
}

private val BlifeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

/**
 * The default look, unchanged: the same near-black ground and blue accent the app has always had.
 * Every call site that does not care about themes keeps calling BlifeTheme() and gets exactly this.
 */
@Composable
fun BlifeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BlifeColorScheme,
        typography = blifeTypography(),
        shapes = BlifeShapes,
        content = content
    )
}

/**
 * The look-driven variant: every colour, the corners, the shadows and the speed of the small
 * movements come from one [Look]. The original look is the app exactly as it shipped, so choosing
 * it changes nothing at all.
 */
@Composable
fun BlifeTheme(
    look: Look,
    roleRules: Map<com.blife_os.bisto.core.engines.design.ColorRole, String> =
        emptyMap(),
    content: @Composable () -> Unit
) {
    val safe = Looks.withReadableInk(look)
    val base = remember(safe) { if (safe.isBlife) BlifeColorScheme else schemeFor(safe) }
    val scheme = remember(base, safe.dark, roleRules) {
        applyRoleRules(
            base,
            if (safe.dark) {
                com.blife_os.bisto.core.engines.design.DesignMode.DARK
            } else {
                com.blife_os.bisto.core.engines.design.DesignMode.LIGHT
            },
            roleRules
        )
    }
    val shapes = remember(safe) { shapesFor(safe) }
    CompositionLocalProvider(LocalLook provides safe) {
        MaterialTheme(colorScheme = scheme, typography = blifeTypography(), shapes = shapes, content = content)
    }
}

private fun schemeFor(look: Look): ColorScheme {
    val ground = Color(Looks.argb(look.background) ?: 0xFF0A0B0DL)
    val surface = Color(Looks.argb(look.surface) ?: 0xFF12141AL)
    val raised = Color(Looks.argb(Looks.raised(look)) ?: 0xFF191C23L)
    val accent = Color(Looks.argb(look.accent) ?: 0xFF7AA2FFL)
    val ink = Color(Looks.argb(look.ink) ?: 0xFFECEDEFL)
    val muted = Color(Looks.argb(Looks.muted(look)) ?: 0xFF9AA1ACL)
    val container = accent.copy(alpha = if (look.dark) 0.18f else 0.22f)
    return if (look.dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = ground,
            primaryContainer = container,
            onPrimaryContainer = ink,
            secondary = muted,
            onSecondary = ground,
            background = ground,
            onBackground = ink,
            surface = surface,
            onSurface = ink,
            surfaceVariant = raised,
            onSurfaceVariant = muted,
            surfaceContainer = surface,
            surfaceContainerHigh = raised,
            outline = raised,
            outlineVariant = raised,
            error = BlifePalette.Danger,
            onError = ground,
            scrim = Color(0xCC000000)
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = container,
            onPrimaryContainer = ink,
            secondary = muted,
            onSecondary = Color.White,
            background = ground,
            onBackground = ink,
            surface = surface,
            onSurface = ink,
            surfaceVariant = raised,
            onSurfaceVariant = muted,
            surfaceContainer = surface,
            surfaceContainerHigh = raised,
            outline = raised,
            outlineVariant = raised,
            error = BlifePalette.Danger,
            onError = Color.White,
            scrim = Color(0xCC000000)
        )
    }
}

private fun shapesFor(look: Look): Shapes {
    val corner = Looks.cornerDp(look)
    return Shapes(
        extraSmall = RoundedCornerShape((corner / 2).dp),
        small = RoundedCornerShape((corner * 3 / 4).dp),
        medium = RoundedCornerShape(corner.dp),
        large = RoundedCornerShape((corner * 5 / 4).dp)
    )
}

/** The themed variant, used by the shell once the schedule or a pinned theme is in play. */
@Composable
fun BlifeTheme(
    mode: ThemeMode,
    accent: AccentChoice,
    roleRules: Map<com.blife_os.bisto.core.engines.design.ColorRole, String> =
        emptyMap(),
    content: @Composable () -> Unit
) {
    val accentColor = BlifePalette.accent(accent)
    val container = BlifePalette.accentContainer(accent, dark = mode != ThemeMode.LIGHT)
    val scheme = when {
        // The exact scheme the app shipped with, so "schedule off, dark, blue" is byte-for-byte
        // the look of 0.8.0 and nothing about today's screens moves.
        mode == ThemeMode.DARK && accent == AccentChoice.BLUE -> BlifeColorScheme
        mode == ThemeMode.DARK -> darkScheme(
            accent = accentColor,
            accentContainer = container,
            background = BlifePalette.Background,
            surface = BlifePalette.Surface,
            surfaceRaised = BlifePalette.SurfaceRaised
        )
        mode == ThemeMode.AMOLED -> darkScheme(
            accent = accentColor,
            accentContainer = container,
            background = Color(0xFF000000),
            surface = Color(0xFF07080A),
            surfaceRaised = Color(0xFF0E1014)
        )
        else -> lightScheme(accent = accentColor, accentContainer = container)
    }
    val designMode = when (mode) {
        ThemeMode.DARK ->
            com.blife_os.bisto.core.engines.design.DesignMode.DARK
        ThemeMode.LIGHT ->
            com.blife_os.bisto.core.engines.design.DesignMode.LIGHT
        ThemeMode.AMOLED ->
            com.blife_os.bisto.core.engines.design.DesignMode.OLED
    }
    MaterialTheme(
        colorScheme = remember(scheme, designMode, roleRules) {
            applyRoleRules(scheme, designMode, roleRules)
        },
        typography = blifeTypography(),
        shapes = BlifeShapes,
        content = content
    )
}
