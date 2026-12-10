package com.haithamassoli.aywabayan.data.study

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Manages tafsirs that live outside the data pack, each in its own `.db` file. Provides the catalog of
 * downloadable tafsirs paired with their on-device state, and reads the texts of installed ones.
 */
interface DownloadedTafsirRepository {
    /**
     * Every downloadable tafsir paired with its current state; emits when a download is queued, starts,
     * progresses or ends. Until the installed books have been found on disk, every book reads as
     * [TafsirDownloadState.NotDownloaded].
     */
    val tafsirs: StateFlow<List<Pair<DownloadableTafsir, TafsirDownloadState>>>

    /**
     * The slugs of the installed tafsirs. Emits first once the installed books have been found on disk, then
     * only when a book is installed or deleted, never for progress updates.
     */
    val installed: Flow<Set<String>>

    /**
     * Installs a tafsir. Returns at once when it is installed, queued or downloading already. A book that is
     * installed stays installed and readable when a new attempt fails or is cancelled.
     *
     * @throws TafsirOperationException when the book cannot be installed.
     */
    suspend fun download(slug: String)

    /**
     * Deletes a downloaded tafsir, freeing its disk space. Does nothing when it is not installed.
     *
     * @throws TafsirOperationException when the file could not be removed; the book then stays installed.
     */
    suspend fun delete(slug: String)

    /**
     * The tafsir text for [key] from every installed tafsir that has it, in catalog order. A book whose file
     * cannot be read is left out; the others are still returned.
     */
    suspend fun downloadedTafsirs(key: AyahKey): List<TafsirEntry>
}

/** Why installing or deleting a downloadable tafsir failed, for a message the user can act on. */
class TafsirOperationException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    enum class Reason {
        /** No source on this device has the book (no download server yet, and the build did not bundle it). */
        SourceUnavailable,

        /** The file was copied but is not a tafsir database of the requested book. */
        InvalidFile,

        /** Reading, writing or deleting a file failed, e.g. the disk is full. */
        Storage,
    }
}
