package com.blife_os.bisto.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.MainActivity
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.clock.GentleWake
import com.blife_os.bisto.core.engines.clock.SnoozeRules
import com.blife_os.bisto.data.entity.ClockAlarmEntity
import com.blife_os.bisto.data.repository.toSpec
import com.blife_os.bisto.ui.theme.BlifeThemeHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * The ringing screen (G11): purpose front and centre, gentle wake
 * ramping sound + vibration + screen light, snooze with its rules,
 * dismiss opening the linked target. No microphone, no sleep
 * tracking — only a ramp. Auto-dismisses (without opening the
 * target) after ten minutes so it never rings forever.
 */
class AlarmRingActivity : ComponentActivity() {

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var alarmId: String = ""
    @Volatile private var ringing = false

    private val stopReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alarmId = intent.getStringExtra(ClockScheduler.EXTRA_ID).orEmpty()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ContextCompat.registerReceiver(
            this, stopReceiver,
            IntentFilter(ClockScheduler.ACTION_STOP_RING),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val app = application as BlifeApplication
        setContent {
            BlifeThemeHost(preferences = app.preferences, preview = null) {
                var alarm by remember { mutableStateOf<ClockAlarmEntity?>(null) }
                LaunchedEffect(alarmId) {
                    alarm = app.database.clockDao().alarmById(alarmId)
                    val loaded = alarm
                    if (loaded == null) {
                        finish()
                    } else {
                        startRinging(loaded)
                    }
                }
                // Ten-minute ceiling: stop ringing, keep the alarm's
                // after-ring state correct, open nothing.
                LaunchedEffect(Unit) {
                    delay(10 * 60 * 1000L)
                    sendAction(ClockScheduler.ACTION_DISMISS, openTarget = false)
                    finish()
                }
                Surface(Modifier.fillMaxSize()) {
                    alarm?.let { current ->
                        RingContent(
                            alarm = current,
                            onDismiss = {
                                // Open the target from here (a live
                                // activity) and let the receiver do
                                // the state work without re-opening.
                                openTarget(current)
                                sendAction(
                                    ClockScheduler.ACTION_DISMISS,
                                    openTarget = false
                                )
                                finish()
                            },
                            onSnooze = {
                                sendAction(
                                    ClockScheduler.ACTION_SNOOZE,
                                    openTarget = false
                                )
                                finish()
                            }
                        )
                    }
                }
            }
        }
    }

    private fun openTarget(alarm: ClockAlarmEntity) {
        val route = AlarmReceiver.routeForTarget(alarm.targetKind, alarm.targetId)
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                putExtra(ClockScheduler.EXTRA_ROUTE, route)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        )
    }

    private fun sendAction(action: String, openTarget: Boolean) {
        sendBroadcast(
            Intent(this, AlarmReceiver::class.java).apply {
                putExtra(ClockScheduler.EXTRA_KIND, ClockScheduler.KIND_ALARM)
                putExtra(ClockScheduler.EXTRA_ID, alarmId)
                putExtra(ClockScheduler.EXTRA_ACTION, action)
                putExtra(ClockScheduler.EXTRA_OPEN_TARGET, openTarget)
            }
        )
    }

    private fun startRinging(alarm: ClockAlarmEntity) {
        val app = application as BlifeApplication
        val settings = app.preferences.clockSettings.value
        val rampSeconds = settings.gentleRampSeconds
        val gentle = alarm.gentleWake

        val uri: Uri = if (settings.alarmSound == "default") {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } else {
            Uri.parse(settings.alarmSound)
        }
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmRingActivity, uri)
                isLooping = true
                val startVolume = GentleWake.volume(0.0, rampSeconds, gentle)
                setVolume(startVolume, startVolume)
                prepare()
                start()
            }
        }.getOrNull()

        if (alarm.vibrate) {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)
            }
        }

        // One ramp loop drives volume, vibration amplitude and light.
        val scope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.Dispatchers.Main
        )
        ringing = true
        scope.launch {
            val startedAt = System.currentTimeMillis()
            while (ringing) {
                val elapsed = (System.currentTimeMillis() - startedAt) / 1000.0
                val volume = GentleWake.volume(elapsed, rampSeconds, gentle)
                runCatching { player?.setVolume(volume, volume) }
                val attrs = window.attributes
                attrs.screenBrightness =
                    GentleWake.lightBrightness(elapsed, rampSeconds, gentle)
                window.attributes = attrs
                vibrator?.let { vib ->
                    val amplitude = GentleWake.vibrationAmplitude(
                        elapsed, rampSeconds, gentle
                    )
                    runCatching {
                        vib.vibrate(
                            VibrationEffect.createWaveform(
                                longArrayOf(0, 600, 400),
                                intArrayOf(0, amplitude, 0),
                                -1
                            )
                        )
                    }
                }
                if (elapsed >= rampSeconds && !gentle) break
                if (elapsed >= rampSeconds + 2) {
                    // At full: keep a steady vibration pulse going.
                    delay(1000)
                    if (elapsed > 10 * 60) break
                } else {
                    delay(250)
                }
            }
        }
    }

    override fun onDestroy() {
        ringing = false
        runCatching { unregisterReceiver(stopReceiver) }
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        runCatching { vibrator?.cancel() }
        super.onDestroy()
    }
}

@Composable
private fun RingContent(
    alarm: ClockAlarmEntity,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit
) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = LocalTime.now()
        }
    }
    val canSnooze = SnoozeRules.canSnooze(alarm.toSpec(), alarm.snoozesUsed)
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            now.format(DateTimeFormatter.ofPattern("HH:mm")),
            style = MaterialTheme.typography.displayLarge
        )
        Spacer(Modifier.height(12.dp))
        Text(
            alarm.label.ifBlank { stringResource(R.string.clock_alarm_ringing) },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        if (alarm.purpose.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                alarm.purpose,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
        if (alarm.targetTitle.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                alarm.targetTitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(40.dp))
        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().height(64.dp)
        ) {
            Text(
                if (alarm.targetTitle.isNotBlank()) {
                    stringResource(R.string.clock_dismiss_open, alarm.targetTitle)
                } else {
                    stringResource(R.string.clock_dismiss)
                }
            )
        }
        if (canSnooze) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onSnooze,
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Text(
                    stringResource(
                        R.string.clock_snooze_left,
                        alarm.snoozeMinutes,
                        SnoozeRules.remaining(alarm.toSpec(), alarm.snoozesUsed)
                    )
                )
            }
        }
    }
}
