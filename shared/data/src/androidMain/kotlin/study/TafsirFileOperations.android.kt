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
            FileInputStream(source).use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var copied = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        onProgress((copied.toFloat() / sourceLength).coerceIn(0f, 1f))
                    }
                    output.fd.sync()
                }
            }
            Files.move(temporary.toPath(), File(destPath).toPath(), StandardCopyOption.ATOMIC_MOVE)
        } finally {
            temporary.delete()
        }
    }

    actual fun listFiles(directoryPath: String): List<String> =
        File(directoryPath).listFiles()?.map { it.name }.orEmpty()

    private companion object {
        const val BUFFER_SIZE = 256 * 1024
    }
}
