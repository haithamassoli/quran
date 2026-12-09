package io.github.haithamassoli44.quran.data.pack

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Installed copies of the pack databases in [directory] (on Android `noBackupFilesDir/quran-data`: SQLite cannot
 * open a file inside the APK, and the copy is re-creatable, so it is kept out of backups).
 *
 * Every file is written to a temporary name, synced, and renamed over the old one, so after a crash a database
 * is either the complete old or the complete new file; the manifest written last by [commit] says which.
 *
 * @param openBundled opens a file of the bundled pack by name, e.g. `quran-core.db`.
 */
internal class FileDatabaseStore(
    private val directory: File,
    private val openBundled: (fileName: String) -> InputStream,
) : WritableDatabaseStore {
    private val manifestFile get() = File(directory, MANIFEST_FILE_NAME)

    override fun path(file: PackDatabase): String = File(directory, file.fileName).absolutePath

    override suspend fun installedManifest(): String? = manifestFile.takeIf { it.isFile }?.readText()

    override suspend fun installedSize(file: PackDatabase): Long? =
        File(directory, file.fileName).takeIf { it.isFile }?.length()

    override suspend fun beginInstall() {
        if (!directory.isDirectory && !directory.mkdirs()) throw PackException("Cannot create $directory")
        if (manifestFile.exists() && !manifestFile.delete()) throw PackException("Cannot delete $manifestFile")
    }

    override suspend fun install(
        file: PackDatabase,
        onProgress: (bytesCopied: Long) -> Unit,
    ): Long =
        writeAtomically(File(directory, file.fileName)) { output ->
            openBundled(file.fileName).use { input -> copy(input, output, onProgress) }
        }

    override suspend fun commit(manifest: String) {
        writeAtomically(manifestFile) { output ->
            val bytes = manifest.encodeToByteArray()
            output.write(bytes)
            bytes.size.toLong()
        }
    }

    /** Writes [target] through a temporary file; returns what [write] returns. */
    private inline fun <T> writeAtomically(
        target: File,
        write: (FileOutputStream) -> T,
    ): T {
        val temporary = File(directory, "${target.name}.tmp")
        try {
            val result =
                FileOutputStream(temporary).use { output ->
                    write(output).also { output.fd.sync() }
                }
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
            return result
        } finally {
            temporary.delete()
        }
    }

    private suspend fun copy(
        input: InputStream,
        output: FileOutputStream,
        onProgress: (bytesCopied: Long) -> Unit,
    ): Long {
        val buffer = ByteArray(BUFFER_SIZE)
        var copied = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read < 0) return copied
            output.write(buffer, 0, read)
            copied += read
            onProgress(copied)
        }
    }

    private companion object {
        const val BUFFER_SIZE = 256 * 1024
    }
}
