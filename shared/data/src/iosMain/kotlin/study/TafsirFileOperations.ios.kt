package com.haithamassoli.aywabayan.data.study

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager

/**
 * iOS file operations for downloaded tafsirs. Uses [NSFileManager] for all I/O; the "download" is currently a
 * local file copy from the app bundle so a single [copyItemAtPath] call is both fast and atomic.
 */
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
        val temporary = "$destPath.tmp"
        try {
            // Remove a leftover temp file from a previous failed attempt.
            if (manager.fileExistsAtPath(temporary)) manager.removeItemAtPath(temporary, null)

            onProgress(0f)
            val ok = manager.copyItemAtPath(sourcePath, toPath = temporary, error = null)
            if (!ok) throw IllegalStateException("NSFileManager.copyItemAtPath failed: $sourcePath -> $temporary")

            // Atomic rename: remove old destination if it exists, then rename.
            if (manager.fileExistsAtPath(destPath)) manager.removeItemAtPath(destPath, null)
            val moved = manager.moveItemAtPath(temporary, toPath = destPath, error = null)
            if (!moved) throw IllegalStateException("NSFileManager.moveItemAtPath failed: $temporary -> $destPath")
            onProgress(1f)
        } finally {
            if (manager.fileExistsAtPath(temporary)) manager.removeItemAtPath(temporary, null)
        }
    }

    actual fun listFiles(directoryPath: String): List<String> {
        @Suppress("UNCHECKED_CAST")
        val contents = manager.contentsOfDirectoryAtPath(directoryPath, error = null) as? List<String>
        return contents.orEmpty()
    }
}
