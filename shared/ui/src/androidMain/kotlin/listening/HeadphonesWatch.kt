package com.haithamassoli.aywabayan.ui.listening

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat

/** Between [start] and [stop], calls [onGone] when the headphones go and the voice would move to the speaker. */
internal class HeadphonesWatch(
    private val context: Context,
    private val onGone: () -> Unit,
) : BroadcastReceiver() {
    fun start() {
        val gone = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        ContextCompat.registerReceiver(context, this, gone, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun stop() = context.unregisterReceiver(this)

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) onGone()
    }
}
