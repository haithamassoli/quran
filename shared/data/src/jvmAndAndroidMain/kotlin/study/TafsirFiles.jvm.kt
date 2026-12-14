// The Android baseline profile names this file's platformTafsirFiles entry point.
@file:JvmName("TafsirFiles_androidKt")

package com.haithamassoli.aywabayan.data.study

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption

internal actual fun platformTafsirFiles(): TafsirFiles = JavaTafsirFiles

/** [TafsirFiles] on java.nio, whose calls throw on failure instead of returning a flag that is easy to drop. */
internal object JavaTafsirFiles : TafsirFiles {
    override fun exists(path: String): Boolean = File(path).isFile

    override fun delete(path: String) {
        io("delete $path") { Files.deleteIfExists(Paths.get(path)) }
    }

    override fun createDirectories(path: String) {
        io("create directory $path") { Files.createDirectories(Paths.get(path)) }
    }

    override suspend fun copy(
        sourcePath: String,
        targetPath: String,
        onProgress: (Float) -> Unit,
    ) {
        val source = File(sourcePath)
        val input = io("open $sourcePath") { source.inputStream() }
        input.use { copyStream(it, source.length(), targetPath, onProgress) }
    }

    override fun replace(
        sourcePath: String,
        destinationPath: String,
    ) {
        // An atomic move is a rename(2), which replaces an existing destination in one step on the POSIX file
        // systems the app runs on; the other copy options are ignored with ATOMIC_MOVE.
        io("move $sourcePath to $destinationPath") {
            Files.move(Paths.get(sourcePath), Paths.get(destinationPath), StandardCopyOption.ATOMIC_MOVE)
        }
    }
}

/**
 * Writes [input] to [targetPath] in chunks, checking for cancellation between them, and syncs the file so a
 * later rename never publishes data still in the page cache. [totalBytes] is only used for [onProgress].
 */
internal suspend fun copyStream(
    input: InputStream,
    totalBytes: Long,
    targetPath: String,
    onProgress: (Float) -> Unit,
) {
    val total = totalBytes.coerceAtLeast(1)
    val output = io("create $targetPath") { FileOutputStream(targetPath) }
    output.use {
        val buffer = ByteArray(COPY_BUFFER_SIZE)
        var copied = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = io("read the source of $targetPath") { input.read(buffer) }
            if (read < 0) break
            io("write $targetPath") { output.write(buffer, 0, read) }
            copied += read
            onProgress((copied.toFloat() / total).coerceIn(0f, 1f))
        }
        io("flush $targetPath") { output.fd.sync() }
    }
}

/** Runs [block], turning the [IOException] or [SecurityException] it throws into a [TafsirFileException]. */
internal inline fun <T> io(
    action: String,
    block: () -> T,
): T =
    try {
        block()
    } catch (e: IOException) {
        throw TafsirFileException("Could not $action: ${e.message}", e)
    } catch (e: SecurityException) {
        throw TafsirFileException("Could not $action: ${e.message}", e)
    }

private const val COPY_BUFFER_SIZE = 256 * 1024
