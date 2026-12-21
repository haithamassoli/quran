package com.haithamassoli.aywabayan.data.study

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirBook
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
     * The books whose file is on the device, each [TafsirDownloadState.Downloaded] or
     * [TafsirDownloadState.Damaged]. Emits first once the files have been found, then only when a book is
     * installed, found damaged or deleted, never for progress updates.
     */
    val onDevice: Flow<Map<String, TafsirDownloadState>>

    /**
     * Installs a tafsir, or reinstalls a [TafsirDownloadState.Damaged] one. Returns at once when it is installed,
     * queued or downloading already. When an attempt fails or is cancelled, the book is left as it was before
     * it: an installed or damaged file stays in place, and the book can be requested again.
     *
     * @throws TafsirOperationException when the book cannot be installed.
     */
    suspend fun download(slug: String)

    /**
     * Deletes a downloaded or damaged tafsir, freeing its disk space. Does nothing when it is not on the device.
     *
     * @throws TafsirOperationException when the file could not be removed; the book then stays installed.
     */
    suspend fun delete(slug: String)

    /**
     * The bytes the file of [slug] takes on the device, 0 when there is none: measured, where the catalog's
     * [DownloadableTafsir.sizeBytes] is approximate and says nothing of a damaged copy.
     */
    suspend fun bytes(slug: String): Long

    /**
     * What the installed tafsirs hold for [key]; see [DownloadedTafsirTexts]. With [slugs], only those books are
     * read: the tafsir mode reads a whole page of ayahs and needs the books the reader chose, not every one.
     */
    suspend fun downloadedTafsirs(
        key: AyahKey,
        slugs: Set<String>? = null,
    ): DownloadedTafsirTexts
}

/**
 * The book a downloaded tafsir's entries are filed under. Downloaded books use negative ids, apart from the bundled
 * ones (1..6); the catalog order keeps them stable.
 */
fun DownloadableTafsir.toTafsirBook(): TafsirBook =
    TafsirBook(
        id = -(DownloadableTafsirs.all.indexOf(this) + 1),
        slug = slug,
        nameArabic = nameArabic,
        authorArabic = authorArabic,
    )

/** What the installed tafsirs hold for one ayah. */
data class DownloadedTafsirTexts(
    /**
     * The text of every installed book that has one for the ayah, in catalog order. A sound book without an
     * entry for the ayah is simply not here: many books leave ayahs out or comment on several at once.
     */
    val entries: List<TafsirEntry>,
    /** Installed books that could not be read; the others are in [entries] all the same. */
    val issues: List<TafsirIssue> = emptyList(),
)

/** An installed book that could not be read for an ayah. */
data class TafsirIssue(
    val book: TafsirBook,
    /**
     * True when the book is [TafsirDownloadState.Damaged] and must be downloaded again; false when this read
     * failed for a reason that may pass (an I/O error, a file locked until the device is unlocked), so reading
     * again may work.
     */
    val damaged: Boolean,
    /** The error, for the log. Never tafsir text. */
    val detail: String,
)

/** Why installing or deleting a downloadable tafsir failed, for a message the user can act on. */
class TafsirOperationException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    enum class Reason {
        /** No configured source can provide the book. */
        SourceUnavailable,

        /** A request failed before the book was complete. */
        Network,

        /** The file was copied but is not a tafsir database of the requested book. */
        InvalidFile,

        /** Reading, writing or deleting a file failed, e.g. the disk is full. */
        Storage,
    }
}
