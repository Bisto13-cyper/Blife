package com.blife_os.bisto.ui.pets

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.PetChoice
import com.blife_os.bisto.core.PetCorner
import com.blife_os.bisto.core.PetSound

/** Plays the pet's generated voice. Built per tap and released right after it. */
private fun playPetSound(pet: PetChoice) {
    val samples = PetSound.samples(pet)
    if (samples.isEmpty()) return
    Thread {
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(PetSound.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return@Thread
        runCatching {
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(PetSound.durationMs(pet).toLong() + 120L)
        }
        runCatching { track.stop() }
        runCatching { track.release() }
    }.start()
}

/**
 * The pet itself: a small sticker standing in a corner, breathing gently, that squeaks when tapped.
 * It never takes a tap meant for the app, because it is only as big as the sticker.
 */
@Composable
fun PetOverlay(
    pet: PetChoice,
    corner: PetCorner,
    modifier: Modifier = Modifier
) {
    if (pet == PetChoice.NONE) return
    val bob = rememberInfiniteTransition(label = "pet")
    val lift by bob.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lift"
    )
    val interaction = remember { MutableInteractionSource() }
    val alignment = when (corner) {
        PetCorner.BOTTOM_END -> Alignment.BottomEnd
        PetCorner.BOTTOM_START -> Alignment.BottomStart
        PetCorner.TOP_END -> Alignment.TopEnd
        PetCorner.TOP_START -> Alignment.TopStart
    }
    Box(modifier = modifier, contentAlignment = alignment) {
        Image(
            painter = painterResource(
                if (pet == PetChoice.DUCK) R.drawable.ic_pet_duck else R.drawable.ic_pet_bear
            ),
            contentDescription = null,
            modifier = Modifier
                .padding(12.dp)
                .offset(y = (-6 * lift).dp)
                .size(72.dp)
                .scale(1f + 0.04f * lift)
                .clickable(interactionSource = interaction, indication = null) {
                    playPetSound(pet)
                }
        )
    }
}
