package com.haithamassoli.aywabayan.ui.reader

import android.view.KeyEvent
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/** Intercept at the activity so the page needs no keyboard focus. Own repeats and release only for a handled down. */
class ReaderVolumeButtons {
    interface Host {
        val volumeButtons: ReaderVolumeButtons
    }

    internal var onPress: ((Boolean) -> Unit)? = null
    private val pressed = mutableSetOf<Int>()

    fun dispatch(event: KeyEvent): Boolean = dispatch(event.keyCode, event.action, event.repeatCount)

    internal fun dispatch(
        key: Int,
        action: Int,
        repeatCount: Int,
    ): Boolean =
        when {
            key != KeyEvent.KEYCODE_VOLUME_UP && key != KeyEvent.KEYCODE_VOLUME_DOWN -> false
            action == KeyEvent.ACTION_UP -> pressed.remove(key)
            action != KeyEvent.ACTION_DOWN -> false
            repeatCount > 0 -> key in pressed
            else -> press(key)
        }

    private fun press(key: Int): Boolean {
        pressed.remove(key)
        val action = onPress ?: return false
        pressed.add(key)
        action(key == KeyEvent.KEYCODE_VOLUME_UP)
        return true
    }
}

@Composable
internal actual fun volumeButtonsAvailable(): Boolean = LocalActivity.current is ReaderVolumeButtons.Host

/** A reader can stay composed under another destination during its transition. */
@Composable
internal actual fun VolumeButtonEffect(onPress: (Boolean) -> Unit) {
    val buttons = (LocalActivity.current as? ReaderVolumeButtons.Host)?.volumeButtons ?: return
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val latest by rememberUpdatedState(onPress)
    if (lifecycle == Lifecycle.State.RESUMED) {
        DisposableEffect(buttons) {
            buttons.onPress = { latest(it) }
            onDispose { buttons.onPress = null }
        }
    }
}
