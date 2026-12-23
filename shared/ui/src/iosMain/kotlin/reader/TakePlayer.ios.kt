package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CompletableDeferred
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionRouteChangeNotification
import platform.AVFAudio.AVAudioSessionRouteChangeReasonKey
import platform.AVFAudio.AVAudioSessionRouteChangeReasonOldDeviceUnavailable
import platform.Foundation.NSFileManager
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.darwin.NSObject

@Composable
internal actual fun rememberTakePlayer(path: String): TakePlayer {
    val player = remember(path) { IosTakePlayer(path) }
    DisposableEffect(player) { onDispose(player::release) }
    return player
}

@OptIn(ExperimentalForeignApi::class)
private class IosTakePlayer(
    path: String,
) : TakePlayer {
    /** `null` when the file does not play. */
    private val player =
        AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(path), error = null).takeIf {
            it.duration > 0
        }

    /** The reader's own voice must not move to the speaker when the headphones go. A call pauses the player itself. */
    private val headphones =
        NSNotificationCenter.defaultCenter.addObserverForName(
            AVAudioSessionRouteChangeNotification,
            AVAudioSession.sharedInstance(),
            NSOperationQueue.mainQueue,
        ) {
            val reason = (it?.userInfo?.get(AVAudioSessionRouteChangeReasonKey) as? NSNumber)?.unsignedLongLongValue
            if (reason == AVAudioSessionRouteChangeReasonOldDeviceUnavailable) pause()
        }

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

    fun release() {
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
    private val viewController: UIViewController,
) {
    // The picker holds its delegate weakly: this keeps it alive until the reader answers.
    private var delegate: ExportDelegate? = null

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
            val answer = CompletableDeferred<Boolean?>()
            delegate?.answer?.complete(null)
            val delegate = ExportDelegate(answer).also { delegate = it }
            val picker =
                UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(copy)), asCopy = true)
            picker.delegate = delegate
            viewController.presentViewController(picker, animated = true, completion = null)
            return answer.await()
        } finally {
            manager.removeItemAtPath(folder, error = null)
        }
    }
}

private class ExportDelegate(
    val answer: CompletableDeferred<Boolean?>,
) : NSObject(),
    UIDocumentPickerDelegateProtocol {
    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>,
    ) {
        answer.complete(true)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        answer.complete(null)
    }
}
