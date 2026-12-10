package com.haithamassoli.aywabayan.data.study

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal actual class TafsirFileOperations actual constructor() {
    actual fun exists(path: String): Boolean = File(path).isFile

    actual fun delete(path: String) {
        File(path).delete()
    }

    actual fun mkdirs(path: String) {
        File(path).mkdirs()
    }

    actual suspend fun copyFile(
        sourcePath: String,
        destPath: String,
        onProgress: (Float) -> Unit,
    ) {
        val source = File(sourcePath)
        val sourceLength = source.length().coerceAtLeast(1)
        val temporary = File("$destPath.tmp")
        try {
            streamCopy(source, temporary, sourceLength, onProgress)
            Files.move(temporary.toPath(), File(destPath).toPath(), StandardCopyOption.ATOMIC_MOVE)
        } finally {
            temporary.delete()
        }
    }

    actual fun listFiles(directoryPath: String): List<String> =
        File(directoryPath).listFiles()?.map { it.name }.orEmpty()

    /** Copies [source] to [temporary], reporting progress against [totalBytes]. */
    private suspend fun streamCopy(
        source: File,
        temporary: File,
        totalBytes: Long,
        onProgress: (Float) -> Unit,
    ) {
        FileInputStream(source).use { input ->
            FileOutputStream(temporary).use { output ->
                copyLoop(input, output, totalBytes, onProgress)
                output.fd.sync()
            }
        }
    }

    private suspend fun copyLoop(
        input: FileInputStream,
        output: FileOutputStream,
        totalBytes: Long,
        onProgress: (Float) -> Unit,
    ) {
        val buffer = ByteArray(BUFFER_SIZE)
        var copied = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read < 0) return
            output.write(buffer, 0, read)
            copied += read
            onProgress((copied.toFloat() / totalBytes).coerceIn(0f, 1f))
        }
    }

    private companion object {
        const val BUFFER_SIZE = 256 * 1024
    }
}
