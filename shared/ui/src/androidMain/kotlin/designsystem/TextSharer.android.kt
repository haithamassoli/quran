package com.haithamassoli.aywabayan.ui.designsystem

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

@Composable
internal actual fun rememberTextSharer(): (text: String) -> Unit {
    val context = LocalContext.current
    return remember(context) { { text -> context.shareText(text) } }
}

/** Opens the system chooser with an `ACTION_SEND` of [text]. */
private fun Context.shareText(text: String) {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
    startFromHere(Intent.createChooser(send, null))
}

/**
 * Opens the system chooser with an `ACTION_SEND` of [content] as [fileName], which the receiving app reads through
 * this app's FileProvider. The file is written to [directory] in the cache, in a folder of its own: an app that opens
 * the one before late still finds it, and not another in its place. What is older than a day goes.
 * [label] names it in the clip data, and [text] goes with it, as the caption of an image.
 */
internal suspend fun Context.shareFile(
    content: ByteArray,
    fileName: String,
    type: String,
    directory: String,
    label: String = fileName,
    text: String? = null,
) {
    val uri =
        withContext(Dispatchers.IO) {
            val folder = File(cacheDir, directory)
            if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Cannot create $folder")
            val now = System.currentTimeMillis()
            folder.listFiles()?.filter { it.lastModified() < now - KEPT_MILLIS }?.forEach { it.deleteRecursively() }
            val own = File(folder, UUID.randomUUID().toString())
            if (!own.mkdir()) throw IOException("Cannot create $own")
            val file = File(own, fileName).apply { writeBytes(content) }
            FileProvider.getUriForFile(this@shareFile, "$packageName$AUTHORITY_SUFFIX", file)
        }
    val send =
        Intent(Intent.ACTION_SEND)
            .setType(type)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (text != null) send.putExtra(Intent.EXTRA_TEXT, text)
    // The clip data carries the read grant to the chooser's preview and on to the app the reader picks.
    send.clipData = ClipData.newRawUri(label, uri)
    startFromHere(Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}

private const val KEPT_MILLIS = 24 * 60 * 60 * 1000L

/** The FileProvider is declared under the package name with this suffix in the app's manifest. */
private const val AUTHORITY_SUFFIX = ".share"

/** Starts [intent], in a task of its own when this is not an activity's context, as Android asks for. */
internal fun Context.startFromHere(intent: Intent) {
    if (findActivity() == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}

internal tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
