package com.blife_os.bisto.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import com.blife_os.bisto.core.Look

/**
 * The look in force for everything under the theme: the colours come through MaterialTheme, and
 * the corners, the shadow depth and the speed of the small movements come from here, so a screen
 * that cares can ask instead of guessing.
 */
val LocalLook = staticCompositionLocalOf { Look.DEFAULT }
