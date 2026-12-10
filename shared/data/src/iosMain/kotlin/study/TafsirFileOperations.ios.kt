package com.haithamassoli.aywabayan.data.study

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import platform.Foundation.NSData
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.closeFile
import platform.Foundation.fileHandleForReadingAtPath
import platform.Foundation.fileHandleForWritingAtPath
import platform.Foundation.writeData
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class)
internal actual class TafsirFileOperations actual constructor() {
    private val manager = NSFileManager.defaultManager

    actual fun exists(path: String): Boolean = manager.fileExistsAtPath(path)

    actual fun delete(path: String) {
        if (manager.fileExistsAtPath(path)) manager.removeItemAtPath(path, null)
    }

    actual fun mkdirs(path: String) {
        manager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null)
    }

    actual suspend fun copyFile(
        sourcePath: String,
        destPath: String,
        onProgress: (Float) -> Unit,
    ) {
        val attrs = manager.attributesOfItemAtPath(sourcePath, error = null)
        val sourceLength =
            when (val size = attrs?.get(NSFileSize)) {
                is NSNumber -> size.longLongValue
                is Number -> size.toLong()
                else -> 1L
            }.coerceAtLeast(1L)

        val temporary = "$destPath.tmp"
        // Ensure the temporary file exists for writing.
        manager.createFileAtPath(temporary, contents = null, attributes = null)

        try {
            val input =
                NSFileHandle.fileHandleForReadingAtPath(sourcePath)
                    ?: throw IllegalStateException("Cannot open $sourcePath for reading")
            val output =
                NSFileHandle.fileHandleForWritingAtPath(temporary)
                    ?: throw IllegalStateException("Cannot open $temporary for writing")

            var copied = 0L
            try {
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val chunk = input.readDataOfLength(BUFFER_SIZE.toULong())
                    if (chunk.length == 0UL) break
                    output.writeData(chunk)
                    copied += chunk.length.toLong()
                    onProgress((copied.toFloat() / sourceLength).coerceIn(0f, 1f))
                }
            } finally {
                input.closeFile()
                output.closeFile()
            }

            // Atomic rename: remove old destination if it exists, then rename.
            if (manager.fileExistsAtPath(destPath)) manager.removeItemAtPath(destPath, null)
            manager.moveItemAtPath(temporary, toPath = destPath, error = null)
        } finally {
            if (manager.fileExistsAtPath(temporary)) manager.removeItemAtPath(temporary, null)
        }
    }

    actual fun listFiles(directoryPath: String): List<String> {
        @Suppress("UNCHECKED_CAST")
        val contents = manager.contentsOfDirectoryAtPath(directoryPath, error = null) as? List<String>
        return contents.orEmpty()
    }

    private companion object {
        const val BUFFER_SIZE = 256 * 1024
    }
}
