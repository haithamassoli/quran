package com.haithamassoli.aywabayan.ui.reader

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.getSystemService

/**
 * What «وضع المعلّم» says when it stops: two short tones, as loud as a recitation plays, and a vibration that also
 * reaches a phone in a pocket. The tones are far from a voice, so the open microphone does not take them for one.
 */
internal class TeacherAlert(
    context: Context,
) {
    private var tones: ToneGenerator? = null

    private val vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService<VibratorManager>()?.defaultVibrator
        } else {
            context.getSystemService<Vibrator>()
        }

    fun play() {
        try {
            val generator = tones ?: ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME).also { tones = it }
            generator.startTone(ToneGenerator.TONE_PROP_BEEP2)
        } catch (_: RuntimeException) {
            // The system has no audio track left to give. The vibration and the bar still say it.
        }
        val effect = VibrationEffect.createWaveform(PATTERN, -1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator?.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_NOTIFICATION))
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
        val PATTERN = longArrayOf(0, 120, 90, 120)
    }
}
