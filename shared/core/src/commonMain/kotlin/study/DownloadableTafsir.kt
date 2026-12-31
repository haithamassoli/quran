package com.haithamassoli.aywabayan.core.study

import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaBook

/**
 * A tafsir available for download, independent of the bundled ones in quran-study.db.
 *
 * Each downloaded tafsir is stored as a standalone SQLite file. The catalog is hardcoded, the same way [Surahs]
 * holds the surah metadata: the list changes only with app updates.
 */
data class DownloadableTafsir(
    val slug: String,
    val nameArabic: String,
    val authorArabic: String,
    /**
     * The book's number in the web app, which saves choices and downloads by it, so it is as permanent as [slug].
     * For a book of Wahy it is Wahy's own identifier, and those of our own copies start at 20001.
     */
    val webId: Int,
    /** Approximate installed size in bytes. The source can receive corrections. */
    val sizeBytes: Long,
    /** How many of the 6236 ayahs have an entry in this tafsir. */
    val ayahCount: Int,
    /** Where to find the book in الموسوعة القرآنية; `null` for a book from elsewhere. */
    val quranpedia: QuranpediaBook? = null,
    /** Our own copy of the book, which is downloaded even when [quranpedia] has it. One with neither comes from Wahy. */
    val hosted: HostedTafsir? = null,
) {
    /** What the download takes when it is one file, or `null` for a book of Wahy, which sends about what is stored. */
    val downloadBytes: Long? get() = hosted?.downloadBytes ?: quranpedia?.downloadBytes
}

/**
 * Download and installation state of a downloadable tafsir on this device.
 *
 * Downloads run one at a time, so a requested book waits as [Queued] until the one before it finishes.
 */
sealed interface TafsirDownloadState {
    /** No configured source can install this book. */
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
