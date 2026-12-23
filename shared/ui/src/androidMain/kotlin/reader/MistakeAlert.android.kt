package com.haithamassoli.aywabayan.ui.reader

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService

/**
 * What a take says of a mistake over the open microphone. The tones are far from a voice, so it does not take them for
 * one, and the vibrations are short.
 */
internal class MistakeAlert(
    context: Context,
) {
    private var tones: ToneGenerator? = null

    private val vibrator = context.vibrator()

    /**
     * «وضع المعلّم» stops: two short tones, as loud as a recitation plays, and with [vibrate] two vibrations, which also
     * reach a phone in a pocket.
     */
    fun stop(vibrate: Boolean) {
        try {
            val generator = tones ?: ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME).also { tones = it }
            generator.startTone(ToneGenerator.TONE_PROP_BEEP2)
        } catch (_: RuntimeException) {
            // The system has no audio track left to give. The vibration and the bar still say it.
        }
        if (vibrate) vibrate(VibrationEffect.createWaveform(STOP, -1))
    }

    /** A mistake the take goes on after: one vibration, shorter than either of the teacher's. */
    fun nudge() = vibrate(VibrationEffect.createOneShot(NUDGE, VibrationEffect.DEFAULT_AMPLITUDE))

    /**
     * As an alarm: Android drops the vibrations of notifications on a silent phone and while it saves battery, and those
     * of touch when the reader has turned off touch feedback. Readers silence their phone to recite, and this has its
     * own switch.
     */
    private fun vibrate(effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator?.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            vibrator?.vibrate(effect)
        }
    }

    fun release() {
        tones?.release()
        tones = null
    }

    private companion object {
        const val VOLUME = 80
        const val NUDGE = 80L
        val STOP = longArrayOf(0, 120, 90, 120)
    }
}

@Composable
internal actual fun vibrationAvailable(): Boolean {
    val context = LocalContext.current
    return remember(context) { context.vibrator()?.hasVibrator() == true }
}

private fun Context.vibrator(): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService<VibratorManager>()?.defaultVibrator
    } else {
        getSystemService<Vibrator>()
    }
