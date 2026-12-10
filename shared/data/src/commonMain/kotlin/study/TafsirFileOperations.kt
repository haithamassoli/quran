package com.haithamassoli.aywabayan.data.study

/**
 * Platform-level file operations for downloaded tafsir databases. Each function takes absolute paths.
 * Implementations live in `androidMain`, `iosMain` and `jvmMain`.
 */
internal expect class TafsirFileOperations() {
    /** Whether a file at [path] exists. */
    fun exists(path: String): Boolean

    /** Deletes [path]; does nothing if the file does not exist. */
    fun delete(path: String)

    /** Creates every directory in [path] that does not exist. */
    fun mkdirs(path: String)

    /**
     * Copies [sourcePath] to [destPath] atomically: writes to a temporary file, then renames. Reports
     * [onProgress] with the fraction copied so far. The parent directory of [destPath] must exist.
     */
    suspend fun copyFile(
        sourcePath: String,
        destPath: String,
        onProgress: (Float) -> Unit,
    )

    /** Lists the names (not paths) of files in [directoryPath], or an empty list when it does not exist. */
    fun listFiles(directoryPath: String): List<String>
}
