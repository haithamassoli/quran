package com.haithamassoli.aywabayan.ui.listening

/** One surah of a reciter's download, as its row shows it. */
internal sealed interface SurahDownload {
    /** Not on the device, or not all of it. */
    data class Missing(
        val failed: Boolean = false,
    ) : SurahDownload

    /** Asked for, behind the surahs asked for before it. */
    data object Waiting : SurahDownload

    data class Running(
        val progress: Float,
    ) : SurahDownload

    data object Saved : SurahDownload
}

/**
 * A surah that only waits for its turn in a whole recitation is [SurahDownload.Missing]: a hundred rows that wait
 * would say nothing, and its button brings it forward.
 */
internal fun DownloadState.surah(number: Int): SurahDownload =
    when {
        number == queue.firstOrNull() -> SurahDownload.Running(progress)
        number in queue && number in picked -> SurahDownload.Waiting
        has(number) -> SurahDownload.Saved
        else -> SurahDownload.Missing(failed = number in failedSurahs)
    }
