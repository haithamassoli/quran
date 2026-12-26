package com.haithamassoli.aywabayan.ui.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import com.haithamassoli.aywabayan.ui.designsystem.DocumentPicker
import com.haithamassoli.aywabayan.ui.designsystem.presentShareSheet
import com.haithamassoli.aywabayan.ui.designsystem.toByteArray
import com.haithamassoli.aywabayan.ui.designsystem.toNSData
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToURL
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.UniformTypeIdentifiers.UTTypePlainText

@Composable
internal actual fun rememberBackupFiles(): BackupFiles {
    val viewController = LocalUIViewController.current
    return remember(viewController) { IosBackupFiles(viewController) }
}

@OptIn(ExperimentalForeignApi::class)
private class IosBackupFiles(
    private val viewController: UIViewController,
) : BackupFiles {
    private val picker = DocumentPicker(viewController)

    override suspend fun share(
        content: ByteArray,
        fileName: String,
    ) {
        // A file URL rather than the text: the share sheet then offers «حفظ في الملفات» and AirDrop, and the
        // receiving app keeps the name. Only the file being shared stays in the folder: it holds the reader's notes.
        val manager = NSFileManager.defaultManager
        val folder = NSTemporaryDirectory() + BACKUP_DIRECTORY
        manager.removeItemAtPath(folder, error = null)
        manager.createDirectoryAtPath(folder, withIntermediateDirectories = true, attributes = null, error = null)
        val url = NSURL.fileURLWithPath("$folder/$fileName")
        check(content.toNSData().writeToURL(url, atomically = true)) { "Could not write the backup" }
        viewController.presentShareSheet(url)
    }

    override suspend fun pick(): ByteArray? {
        // A copy in the app's own folder: no security-scoped access to keep open while the file is read. JSON, and
        // plain text for a file a chat app saved under .txt.
        val controller =
            UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeJSON, UTTypePlainText), asCopy = true)
        controller.allowsMultipleSelection = false
        val url = picker.ask(controller)?.firstOrNull() as? NSURL
        return url?.let(::readCopy)
    }

    private companion object {
        const val BACKUP_DIRECTORY = "backup"
    }
}

/** The picked copy's bytes, refused past [MAX_BACKUP_BYTES]. */
@OptIn(ExperimentalForeignApi::class)
private fun readCopy(url: NSURL): ByteArray =
    try {
        val size = url.path?.let(::fileSize)
        if (size != null && size > MAX_BACKUP_BYTES) throw BackupFileTooLarge()
        // An error, not a cancelled pick: the reader chose a file and must hear why nothing came of it.
        val data = NSData.dataWithContentsOfURL(url) ?: error("Could not read the chosen file")
        if (data.length.toLong() > MAX_BACKUP_BYTES) throw BackupFileTooLarge()
        data.toByteArray()
    } finally {
        // The copy is ours to remove; the original stays where the reader keeps it.
        NSFileManager.defaultManager.removeItemAtURL(url, error = null)
    }

@OptIn(ExperimentalForeignApi::class)
private fun fileSize(path: String): Long? =
    (NSFileManager.defaultManager.attributesOfItemAtPath(path, error = null)?.get(NSFileSize) as? NSNumber)
        ?.longLongValue
