package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import com.haithamassoli.aywabayan.ui.designsystem.DocumentPicker
import com.haithamassoli.aywabayan.ui.listening.observeHeadphonesGone
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.Foundation.NSFileManager
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController

@Composable
internal actual fun rememberTakeOpener(): TakeOpener = ::openTake

internal suspend fun openTake(path: String): TakePlayer = IosTakePlayer(playerOf(path))

/** A player of the file at [path], `null` when it does not play. The system reads the file within the call. */
@OptIn(ExperimentalForeignApi::class)
private suspend fun playerOf(path: String): AVAudioPlayer? =
    withContext(Dispatchers.IO) {
        try {
            AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(path), error = null).takeIf { it.duration > 0 }
        } catch (_: NullPointerException) {
            // The initializer gives `nil` for a file it cannot read, and Kotlin has no constructor that gives none.
            null
        }
    }

@OptIn(ExperimentalForeignApi::class)
private class IosTakePlayer(
    private val player: AVAudioPlayer?,
) : TakePlayer {
    /** The reader's own voice must not move to the speaker when the headphones go. A call pauses the player itself. */
    private val headphones = observeHeadphonesGone(::pause)

    override val duration = player?.duration?.toMillis() ?: 0
    override val position get() = player?.currentTime?.toMillis() ?: 0
    override val playing get() = player?.playing == true

    // After its end AVAudioPlayer starts over by itself.
    override fun play() {
        // The take left the category of a recording; this one is also heard with the ring/silent switch on silent.
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, error = null)
        player?.play()
    }

    override fun pause() {
        player?.pause()
    }

    override fun seek(position: Long) {
        player?.currentTime = position / MILLIS
    }

    override fun release() {
        NSNotificationCenter.defaultCenter.removeObserver(headphones)
        pause()
    }
}

private fun Double.toMillis() = (this * MILLIS).toLong()

private const val MILLIS = 1000.0

@Composable
internal actual fun rememberTakeSaver(): TakeSaver {
    val viewController = LocalUIViewController.current
    val saver = remember(viewController) { IosTakeSaver(viewController) }
    return remember(saver) { saver::save }
}

/** «حفظ في الملفات»: the system's picker of a folder, on the device or in iCloud Drive. */
@OptIn(ExperimentalForeignApi::class)
private class IosTakeSaver(
    viewController: UIViewController,
) {
    private val picker = DocumentPicker(viewController)

    suspend fun save(
        path: String,
        fileName: String,
    ): Boolean? {
        // The picker offers the file under its own name, so it gets a copy with the one the reader should see.
        val manager = NSFileManager.defaultManager
        // Beside the recording, so that the sweep at the next start finds it if the app is closed under the picker.
        val folder = path.substringBeforeLast('/') + "/export"
        val copy = "$folder/$fileName"
        manager.removeItemAtPath(folder, error = null)
        manager.createDirectoryAtPath(folder, withIntermediateDirectories = true, attributes = null, error = null)
        try {
            if (!manager.copyItemAtPath(path, toPath = copy, error = null)) return false
            val controller =
                UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(copy)), asCopy = true)
            return picker.ask(controller)?.let { true }
        } finally {
            manager.removeItemAtPath(folder, error = null)
        }
    }
}
