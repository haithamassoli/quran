package com.haithamassoli.aywabayan.ui.backup

import androidx.compose.runtime.Composable

/**
 * Moves a backup file between the app and the rest of the device. Exporting hands the file to the system's share
 * sheet (the Android chooser, the iOS share sheet), which reaches the places a reader moves a file to another phone
 * through: Drive or iCloud Drive, «حفظ في الملفات», AirDrop or Quick Share, a chat or an e-mail. Importing opens
 * the system's file picker. Both need the current activity or view controller, which only the composition knows.
 *
 * The file never passes through a server of the app.
 */
internal interface BackupFiles {
    /** Opens the share UI for [content], named [fileName] (with its extension) where the receiving app shows one. */
    suspend fun share(
        content: ByteArray,
        fileName: String,
    )

    /**
     * Lets the reader choose a file and returns its bytes, or `null` when the picker was closed without one.
     * Throws [BackupFileTooLarge] for a file over [MAX_BACKUP_BYTES], before reading it whole.
     */
    suspend fun pick(): ByteArray?
}

/** The picked file is larger than any backup the app writes: it is not one, and reading it would waste memory. */
internal class BackupFileTooLarge : Exception()

/**
 * Far above any real backup: a reader with thousands of notes writes a few MB at most, the downloads themselves are
 * never in the file.
 */
internal const val MAX_BACKUP_BYTES: Long = 32L * 1024 * 1024

@Composable
internal expect fun rememberBackupFiles(): BackupFiles
