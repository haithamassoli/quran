package com.haithamassoli.aywabayan.data.study

/**
 * The file operations behind downloaded tafsirs, on absolute paths. An interface rather than an expect class so
 * tests can wrap the platform one ([platformTafsirFiles]) and inject failures that a real disk rarely produces.
 *
 * Every operation either does what it says or throws [TafsirFileException]; none reports success for something
 * the platform refused, so the repository never publishes a state the disk does not have.
 */
internal interface TafsirFiles {
    /** Whether a regular file exists at [path]. */
    fun exists(path: String): Boolean

    /** Deletes the file at [path]. Returns normally when it is gone, including when it never existed. */
    fun delete(path: String)

    /** Creates directory [path] and its missing parents. Returns normally when it exists already. */
    fun createDirectories(path: String)

    /**
     * Copies [sourcePath] to [targetPath], replacing what is there, and flushes it to disk. Checks for
     * cancellation between chunks and reports [onProgress] with the fraction copied, in `0f..1f`.
     */
    suspend fun copy(
        sourcePath: String,
        targetPath: String,
        onProgress: (Float) -> Unit,
    )

    /**
     * Renames [sourcePath] to [destinationPath], replacing it in one step: a reader sees the old file or the new
     * one, never neither. Both paths must be on the same file system (in practice, the same directory). When
     * this throws, [destinationPath] is unchanged.
     */
    fun replace(
        sourcePath: String,
        destinationPath: String,
    )
}

/** A file operation the platform refused; the message carries the platform's own error. */
internal class TafsirFileException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** The [TafsirFiles] of this platform. */
internal expect fun platformTafsirFiles(): TafsirFiles
