package com.blife_os.bisto.core

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** The little companion that sits in a corner of every screen. */
enum class PetChoice { NONE, BEAR, DUCK }

/** Which corner it stands in. */
enum class PetCorner { BOTTOM_END, BOTTOM_START, TOP_END, TOP_START }

/**
 * The pet's voice, made here rather than recorded: a short duck quack and a low bear rumble,
 * synthesised into samples at run time. Nothing is downloaded and no audio file ships in the app.
 */
object PetSound {

    const val SAMPLE_RATE = 22050

    fun durationMs(pet: PetChoice): Int = when (pet) {
        PetChoice.DUCK -> 300
        PetChoice.BEAR -> 520
        PetChoice.NONE -> 0
    }

    fun samples(pet: PetChoice): ShortArray {
        val length = SAMPLE_RATE * durationMs(pet) / 1000
        if (length <= 0) return ShortArray(0)
        val out = ShortArray(length)
        var noiseState = 12345
        for (i in 0 until length) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / length
            val envelope = exp(-3.2 * progress)
            val value = when (pet) {
                // A quack: a fast downward sweep with a wobble, plus a little breath.
                PetChoice.DUCK -> {
                    val sweep = 640.0 - 320.0 * progress
                    val wobble = 1.0 + 0.06 * sin(2 * PI * 28 * t)
                    noiseState = noiseState * 1103515245 + 12345
                    val noise = ((noiseState shr 16) and 0x7FFF) / 32768.0 - 0.5
                    (0.55 * sin(2 * PI * sweep * wobble * t) + 0.12 * noise) * envelope
                }
                // A rumble: two low tones beating against each other.
                PetChoice.BEAR -> {
                    val low = sin(2 * PI * 92.0 * t)
                    val high = sin(2 * PI * 138.0 * t)
                    val breathe = 0.85 + 0.15 * sin(2 * PI * 5.5 * t)
                    (0.5 * low + 0.22 * high) * breathe * envelope
                }
                PetChoice.NONE -> 0.0
            }
            out[i] = (value.coerceIn(-1.0, 1.0) * 26000).toInt().toShort()
        }
        return out
    }
}
