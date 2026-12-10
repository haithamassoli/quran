package com.haithamassoli.aywabayan.data.study

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import platform.posix.EEXIST
import platform.posix.ENOENT
import platform.posix.S_IFDIR
import platform.posix.S_IFMT
import platform.posix.S_IFREG
import platform.posix.errno
import platform.posix.fclose
import platform.posix.ferror
import platform.posix.fflush
import platform.posix.fileno
import platform.posix.fopen
import platform.posix.fread
import platform.posix.fsync
import platform.posix.fwrite
import platform.posix.mkdir
import platform.posix.rename
import platform.posix.stat
import platform.posix.strerror
import platform.posix.unlink

internal actual fun platformTafsirFiles(): TafsirFiles = PosixTafsirFiles

/**
 * [TafsirFiles] on POSIX calls, which Foundation's file manager is built on too. POSIX gives what the contract
 * needs directly: rename(2) replaces the destination atomically (NSFileManager's move refuses an existing
 * destination, so it needs a delete first and loses the old file when the move then fails), and a chunked copy
 * can check for cancellation and report progress.
 */
@OptIn(ExperimentalForeignApi::class)
internal object PosixTafsirFiles : TafsirFiles {
    override fun exists(path: String): Boolean = fileType(path) == S_IFREG

    override fun delete(path: String) {
        if (unlink(path) != 0 && errno != ENOENT) fail("delete $path")
    }

    override fun createDirectories(path: String) {
        // Walk down from the root, creating each missing component. Existing folders are skipped without a
        // mkdir, as the sandbox may refuse even a mkdir that would fail anyway on the container's parents.
        var current = if (path.startsWith('/')) "" else "."
        for (part in path.split('/').filter { it.isNotEmpty() }) {
            current = "$current/$part"
            if (fileType(current) == S_IFDIR) continue
            val created = mkdir(current, DIRECTORY_MODE.convert()) == 0
            if (!created && !(errno == EEXIST && fileType(current) == S_IFDIR)) fail("create directory $current")
        }
    }

    override suspend fun copy(
        sourcePath: String,
        targetPath: String,
        onProgress: (Float) -> Unit,
    ) {
        val total = fileSize(sourcePath).coerceAtLeast(1)
        val input = fopen(sourcePath, "rb") ?: fail("open $sourcePath")
        try {
            val output = fopen(targetPath, "wb") ?: fail("create $targetPath")
            try {
                val buffer = ByteArray(COPY_BUFFER_SIZE)
                var copied = 0L
                buffer.usePinned { pinned ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = fread(pinned.addressOf(0), 1u, COPY_BUFFER_SIZE.convert(), input)
                        if (read == 0uL) {
                            if (ferror(input) != 0) fail("read $sourcePath")
                            break
                        }
                        if (fwrite(pinned.addressOf(0), 1u, read, output) != read) fail("write $targetPath")
                        copied += read.toLong()
                        onProgress((copied.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
                if (fflush(output) != 0 || fsync(fileno(output)) != 0) fail("flush $targetPath")
            } finally {
                fclose(output)
            }
        } finally {
            fclose(input)
        }
    }

    override fun replace(
        sourcePath: String,
        destinationPath: String,
    ) {
        if (rename(sourcePath, destinationPath) != 0) fail("move $sourcePath to $destinationPath")
    }

    /** The `S_IFMT` bits of [path], or `null` when it does not exist. */
    private fun fileType(path: String): Int? =
        memScoped {
            val info = alloc<stat>()
            if (stat(path, info.ptr) != 0) null else info.st_mode.toInt() and S_IFMT
        }

    private fun fileSize(path: String): Long =
        memScoped {
            val info = alloc<stat>()
            if (stat(path, info.ptr) != 0) fail("read the size of $path")
            info.st_size
        }

    /** Throws with the message of the current `errno`. */
    private fun fail(action: String): Nothing {
        val code = errno
        throw TafsirFileException("Could not $action: ${strerror(code)?.toKString()} (errno $code)")
    }

    private const val COPY_BUFFER_SIZE = 256 * 1024

    // rwxr-xr-x as an octal literal would read 0755; the app sandbox keeps other apps out regardless.
    private const val DIRECTORY_MODE = 0b111_101_101
}
