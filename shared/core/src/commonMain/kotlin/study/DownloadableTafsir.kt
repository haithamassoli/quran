package com.haithamassoli.aywabayan.core.study

/**
 * A tafsir available for download, independent of the bundled ones in quran-study.db.
 *
 * Each downloadable tafsir ships as a standalone SQLite file. The catalog is hardcoded, the same way [Surahs]
 * holds the surah metadata: the data changes only with app updates.
 */
data class DownloadableTafsir(
    val slug: String,
    val nameArabic: String,
    val authorArabic: String,
    /** Size of the .db file in bytes, for the management screen's size labels. */
    val sizeBytes: Long,
    /** How many of the 6236 ayahs have an entry in this tafsir. */
    val ayahCount: Int,
)

/**
 * Download and installation state of a downloadable tafsir on this device.
 *
 * Downloads run one at a time, so a requested book waits as [Queued] until the one before it finishes.
 */
sealed interface TafsirDownloadState {
    /**
     * No source on this device has the book: there is no download server yet, and this build did not bundle
     * the file. The book cannot be installed, so the screen shows it without an action.
     */
    data object Unavailable : TafsirDownloadState

    data object NotDownloaded : TafsirDownloadState

    /** Requested, waiting for an earlier download to finish. */
    data object Queued : TafsirDownloadState

    /** [progress] in `0f..1f`. */
    data class Downloading(
        val progress: Float,
    ) : TafsirDownloadState

    data object Downloaded : TafsirDownloadState

    /**
     * The book's file is on the device but is definitely not a usable database of it: damaged, of another book,
     * or of an older schema. It is not read, and it is kept until the reader acts: downloading again replaces
     * it, deleting removes it. A file that merely could not be read once is not damaged; it stays [Downloaded].
     */
    data object Damaged : TafsirDownloadState
}
