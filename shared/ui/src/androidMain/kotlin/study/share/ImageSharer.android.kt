package com.haithamassoli.aywabayan.ui.study.share

import android.Manifest
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.haithamassoli.aywabayan.ui.designsystem.findActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

@Composable
internal actual fun rememberImageSharer(): ImageSharer {
    val context = LocalContext.current
    val sharer = remember(context) { AndroidImageSharer(context) }
    // Android 8 and 9 write to the shared Pictures folder only with the storage permission; later versions add to
    // the gallery through MediaStore without one.
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            sharer.permissionAnswered(granted)
        }
    SideEffect { sharer.askPermission = { permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) } }
    return sharer
}

private class AndroidImageSharer(
    private val context: Context,
) : ImageSharer {
    var askPermission: () -> Unit = {}
    private var pendingPermission: CompletableDeferred<Boolean>? = null

    fun permissionAnswered(granted: Boolean) {
        pendingPermission?.complete(granted)
        pendingPermission = null
    }

    override suspend fun share(
        png: ByteArray,
        name: String,
    ) {
        // The receiving app reads the file through this app's FileProvider, which exposes cache/shared alone. One
        // image at a time: the one shared before is no longer needed. A long range makes a PNG of several MB, so the
        // write stays off the main thread.
        val uri =
            withContext(Dispatchers.IO) {
                val directory = File(context.cacheDir, SHARED_DIRECTORY)
                if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create $directory")
                directory.listFiles()?.forEach { it.delete() }
                val file = File(directory, "$name.png").apply { writeBytes(png) }
                FileProvider.getUriForFile(context, "${context.packageName}$AUTHORITY_SUFFIX", file)
            }
        val send =
            Intent(Intent.ACTION_SEND)
                .setType(PNG)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The clip data carries the read grant to the chooser's preview and on to the app the reader picks.
        send.clipData = ClipData.newRawUri(name, uri)
        val chooser = Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (context.findActivity() == null) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    override suspend fun save(
        png: ByteArray,
        name: String,
    ): SaveResult {
        val legacy = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
        if (legacy && !hasStoragePermission() && !requestStoragePermission()) return SaveResult.DENIED
        return withContext(Dispatchers.IO) {
            try {
                if (legacy) writeToPictures(png, name) else insertIntoGallery(png, name)
                SaveResult.SAVED
            } catch (_: IOException) {
                SaveResult.FAILED
            } catch (_: SecurityException) {
                SaveResult.DENIED
            }
        }
    }

    private fun hasStoragePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED

    private suspend fun requestStoragePermission(): Boolean {
        val answer = CompletableDeferred<Boolean>()
        pendingPermission?.complete(false)
        pendingPermission = answer
        askPermission()
        return answer.await()
    }

    /** Android 10 and later: a pending MediaStore row, filled, then published, so the gallery never lists half a file. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun insertIntoGallery(
        png: ByteArray,
        name: String,
    ) {
        val resolver = context.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
                put(MediaStore.Images.Media.MIME_TYPE, PNG)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: throw IOException("MediaStore refused the image")
        // Whatever stops the write, the half-made row must not stay behind in the gallery.
        var published = false
        try {
            resolver.openOutputStream(uri)?.use { it.write(png) } ?: throw IOException("No stream for $uri")
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            published = true
        } finally {
            if (!published) resolver.delete(uri, null, null)
        }
    }

    /**
     * Android 8 and 9: the file in Pictures/آي وبيان, then a MediaStore row so the gallery lists it. A name already
     * taken gets a number, as MediaStore gives one on later versions, so a second save neither overwrites the first
     * nor lists one file twice.
     */
    @Suppress("DEPRECATION") // DATA and the public Pictures folder are how these versions add to the gallery.
    private fun writeToPictures(
        png: ByteArray,
        name: String,
    ) {
        val directory = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), ALBUM)
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create $directory")
        val file =
            generateSequence(0) { it + 1 }
                .map { n -> File(directory, if (n == 0) "$name.png" else "$name ($n).png") }
                .first { !it.exists() }
                .apply { writeBytes(png) }
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, PNG)
                put(MediaStore.Images.Media.DATA, file.absolutePath)
            }
        if (context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) == null) {
            file.delete()
            throw IOException("MediaStore refused the image")
        }
    }

    private companion object {
        const val PNG = "image/png"
        const val SHARED_DIRECTORY = "shared"

        /** The FileProvider is declared under the package name with this suffix in the app's manifest. */
        const val AUTHORITY_SUFFIX = ".share"
        const val ALBUM = "آي وبيان"
    }
}

internal actual fun ImageBitmap.encodeToPng(): ByteArray =
    ByteArrayOutputStream().use { out ->
        check(asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)) { "Could not encode the PNG" }
        out.toByteArray()
    }

/** Ignored for PNG, which is lossless. */
private const val PNG_QUALITY = 100
