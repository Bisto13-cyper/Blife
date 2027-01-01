package com.blife_os.bisto.ui.theme

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.core.AccentChoice
import com.blife_os.bisto.core.SunTimes
import com.blife_os.bisto.core.ThemeMode
import com.blife_os.bisto.core.ThemeResolution
import com.blife_os.bisto.core.ThemeSchedule
import com.blife_os.bisto.core.ThemeSlot
import com.blife_os.bisto.data.prefs.Preferences
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private fun nowMinute(): Int {
    val now = LocalTime.now()
    return now.hour * 60 + now.minute
}

/** The slot list in force right now: the user's slots, moved to the sun if he asked for that. */
fun effectiveSlots(settings: Preferences.ThemeSettings): List<ThemeSlot> {
    if (!settings.followSun) return settings.slots
    val sun = SunTimes.of(LocalDate.now(), settings.latitude, settings.longitude, ZoneId.systemDefault())
        ?: return settings.slots
    val sunrise = sun.sunrise.hour * 60 + sun.sunrise.minute
    val sunset = sun.sunset.hour * 60 + sun.sunset.minute
    return ThemeSchedule.withSunAnchors(settings.slots, sunrise, sunset)
}

/**
 * Wraps the app in the theme that is in force now.
 *
 * Three things recompute it: the clock at the next slot boundary, the app coming back to the
 * foreground, and any change he makes in settings. A preview from the settings screen wins until
 * it is cleared, which is how he can judge a 22:00 slot at noon.
 */
@Composable
fun BlifeThemeHost(
    preferences: Preferences,
    preview: ThemeResolution?,
    content: @Composable () -> Unit
) {
    val settings by preferences.theme.collectAsStateWithLifecycle()
    val look by preferences.look.collectAsStateWithLifecycle()
    val roleRules by preferences.colorRoleRules.collectAsStateWithLifecycle()
    var minute by remember { mutableIntStateOf(nowMinute()) }

    val context = LocalContext.current
    var day by remember { mutableStateOf(LocalDate.now()) }

    // A clock set by hand, a timezone change, or a phone that slept past midnight: the system says
    // so here, and the schedule is recomputed against the new wall clock instead of waiting.
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                minute = nowMinute()
                day = LocalDate.now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            // A phone that slept through a boundary, or a clock or timezone change, lands here.
            if (event == Lifecycle.Event.ON_RESUME) minute = nowMinute()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val slots = remember(settings.slots, settings.followSun, settings.latitude, day) {
        effectiveSlots(settings)
    }

    LaunchedEffect(slots, minute) {
        val wait = ThemeSchedule.minutesUntilNextBoundary(slots, minute) ?: return@LaunchedEffect
        delay(wait * 60_000L + 500L)
        minute = nowMinute()
    }

    val resolved: ThemeResolution = when {
        preview != null -> preview
        !settings.scheduleEnabled -> ThemeResolution(
            mode = settings.pinnedMode,
            accent = settings.pinnedAccent
        )
        else -> ThemeSchedule.resolution(slots, minute)
            ?: ThemeResolution(ThemeMode.DARK, AccentChoice.SILVER)
    }

    // The status bar icons follow the ground, or they vanish in the light theme.
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = resolved.mode == ThemeMode.LIGHT
            isAppearanceLightNavigationBars = resolved.mode == ThemeMode.LIGHT
        }
    }

    // A look he chose wins over the schedule: it names its own ground, cards, accent and text.
    // The original look is not a choice, it is the app, so the schedule and the accent stay in
    // charge exactly as before when nothing else has been picked.
    val body: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
            // My idea: a night slot can dim rather than recolour, for reading in bed.
            if (settings.nightDim && resolved.mode == ThemeMode.AMOLED) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
            }
        }
    }
    if (look.isBlife) {
        BlifeTheme(
            mode = resolved.mode, accent = resolved.accent, roleRules = roleRules
        ) { body() }
    } else {
        BlifeTheme(look = look, roleRules = roleRules) { body() }
    }
}
