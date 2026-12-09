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
 * An install first forgets the manifest and deletes the databases it replaces ([beginInstall]), so an update
 * needs room for one copy of each database only. Every file is then written to a temporary name, synced, and
 * renamed into place, so a database file is never partial; the manifest written last by [commit] says whether
 * the set is complete.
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

    override suspend fun beginInstall(stale: List<PackDatabase>) {
        if (!directory.isDirectory && !directory.mkdirs()) throw PackException("Cannot create $directory")
        deleteIfPresent(manifestFile)
        for (file in stale) {
            deleteIfPresent(File(directory, file.fileName))
            // Left behind only by a process killed in the middle of a copy.
            deleteIfPresent(File(directory, "${file.fileName}$TEMPORARY_SUFFIX"))
        }
    }

    private fun deleteIfPresent(file: File) {
        if (file.exists() && !file.delete()) throw PackException("Cannot delete $file")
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
        val temporary = File(directory, "${target.name}$TEMPORARY_SUFFIX")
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
        const val TEMPORARY_SUFFIX = ".tmp"
    }
}
