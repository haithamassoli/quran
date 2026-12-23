package com.haithamassoli.aywabayan.ui.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.haithamassoli.aywabayan.ui.designsystem.shareFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
internal actual fun rememberBackupFiles(): BackupFiles {
    val context = LocalContext.current
    val files = remember(context) { AndroidBackupFiles(context) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { files.picked(it) }
    // Any type: a file saved from a chat or an e-mail often arrives as application/octet-stream, so a filter on
    // application/json would hide it. The content says whether it is a backup.
    SideEffect { files.launchPicker = { picker.launch(arrayOf("*/*")) } }
    return files
}

private class AndroidBackupFiles(
    private val context: Context,
) : BackupFiles {
    var launchPicker: () -> Unit = {}
    private var pending: CompletableDeferred<Uri?>? = null

    fun picked(uri: Uri?) {
        pending?.complete(uri)
        pending = null
    }

    override suspend fun share(
        content: ByteArray,
        fileName: String,
    ) {
        // Only the file being shared stays in cache/backup, which the FileProvider exposes: it holds the reader's
        // notes, so an older one is not kept around.
        context.shareFile(content, fileName, type = JSON, directory = BACKUP_DIRECTORY)
    }

    override suspend fun pick(): ByteArray? {
        val answer = CompletableDeferred<Uri?>()
        pending?.complete(null)
        pending = answer
        launchPicker()
        val uri = answer.await() ?: return null
        return withContext(Dispatchers.IO) { context.contentResolver.readBackup(uri) }
    }

    private companion object {
        const val JSON = "application/json"
        const val BACKUP_DIRECTORY = "backup"
    }
}

/** The picked file's bytes, refused past [MAX_BACKUP_BYTES] before or while it is read. */
private fun ContentResolver.readBackup(uri: Uri): ByteArray {
    val reported =
        query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
        }
    val bytes =
        if (reported != null && reported > MAX_BACKUP_BYTES) {
            null
        } else {
            val stream = openInputStream(uri) ?: throw IOException("No stream for $uri")
            // A provider that reports no size, or a wrong one, is still held to the limit while reading.
            stream.use { it.readNBytesCompat(MAX_BACKUP_BYTES.toInt() + 1) }
        }
    if (bytes == null || bytes.size > MAX_BACKUP_BYTES) throw BackupFileTooLarge()
    return bytes
}

/** At most [limit] bytes of the stream; `InputStream.readNBytes` needs API 33. */
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (out.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
