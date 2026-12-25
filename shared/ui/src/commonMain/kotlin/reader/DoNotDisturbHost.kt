package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import org.koin.mp.KoinPlatform

/**
 * The phone's own «عدم الإزعاج», for «عدم الإزعاج أثناء القراءة». Android's app module registers it in Koin where the
 * phone lets an app do it. iOS registers nothing: no API lets an app turn a Focus on (iOS 27 included), so the setting
 * is not offered there. Called on main.
 */
interface DoNotDisturbHost {
    /** Whether the reader has let the app do this. They can take it back in the system settings at any time. */
    fun allowed(): Boolean

    /** Opens the system settings where it is allowed. */
    fun openAccess()

    /** The mushaf came on screen, with the setting on. Does nothing without access. */
    fun start()

    /** The mushaf left the screen. */
    fun stop()

    /** The setting was turned off: leaves nothing of it in the system settings. */
    fun remove()
}

internal fun doNotDisturbHost(): DoNotDisturbHost? = KoinPlatform.getKoinOrNull()?.getOrNull<DoNotDisturbHost>()

/**
 * Follows the reader's own place on the back stack, started rather than resumed: silence ends when another screen or
 * app covers the page or the phone is locked, and stays under a system dialog or beside another app in a split screen.
 */
@Composable
internal fun ReaderDoNotDisturb(setting: StateFlow<Boolean>) {
    val host = remember { doNotDisturbHost() } ?: return
    val enabled by setting.collectAsStateWithLifecycle()
    if (enabled) {
        LifecycleStartEffect(host) {
            host.start()
            onStopOrDispose { host.stop() }
        }
    }
}
