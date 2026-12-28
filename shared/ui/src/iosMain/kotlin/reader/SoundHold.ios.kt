package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.haithamassoli.aywabayan.ui.listening.observeHeadphonesGone
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.setActive
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.darwin.NSObjectProtocol

@Composable
internal actual fun rememberSoundHold(): SoundHold = remember { IosSoundHold() }

@OptIn(ExperimentalForeignApi::class)
private class IosSoundHold : SoundHold {
    private val session = AVAudioSession.sharedInstance()
    private var observers = emptyList<NSObjectProtocol>()

    override fun take(lost: () -> Unit): Boolean {
        release()
        val ready =
            session.setCategory(AVAudioSessionCategoryPlayback, error = null) && session.setActive(true, error = null)
        if (!ready) return false
        val interrupted =
            NSNotificationCenter.defaultCenter.addObserverForName(
                AVAudioSessionInterruptionNotification,
                session,
                NSOperationQueue.mainQueue,
            ) {
                val type = (it?.userInfo?.get(AVAudioSessionInterruptionTypeKey) as? NSNumber)?.unsignedLongLongValue
                if (type == AVAudioSessionInterruptionTypeBegan) lost()
            }
        observers = listOf(interrupted, observeHeadphonesGone(lost))
        return true
    }

    // The app's one audio session stays active: the recitation of the reader may be what plays now.
    override fun release() {
        observers.forEach { NSNotificationCenter.defaultCenter.removeObserver(it) }
        observers = emptyList()
    }
}
