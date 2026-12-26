package com.haithamassoli.aywabayan.ui.designsystem

import kotlinx.coroutines.CompletableDeferred
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.darwin.NSObject

/** Shows the system's file picker over [viewController] and waits for the reader's answer. */
internal class DocumentPicker(
    private val viewController: UIViewController,
) {
    // The picker holds its delegate weakly: this keeps it alive until the reader answers.
    private var delegate: Delegate? = null

    /** The URLs chosen in [picker], or `null` when it was closed without any. A question still open ends with `null`. */
    suspend fun ask(picker: UIDocumentPickerViewController): List<*>? {
        val answer = CompletableDeferred<List<*>?>()
        delegate?.answer?.complete(null)
        val delegate = Delegate(answer).also { delegate = it }
        picker.delegate = delegate
        viewController.presentViewController(picker, animated = true, completion = null)
        return answer.await()
    }

    private class Delegate(
        val answer: CompletableDeferred<List<*>?>,
    ) : NSObject(),
        UIDocumentPickerDelegateProtocol {
        override fun documentPicker(
            controller: UIDocumentPickerViewController,
            didPickDocumentsAtURLs: List<*>,
        ) {
            answer.complete(didPickDocumentsAtURLs)
        }

        override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
            answer.complete(null)
        }
    }
}
