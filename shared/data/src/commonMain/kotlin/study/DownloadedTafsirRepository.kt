package com.haithamassoli.aywabayan.data.study

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import kotlinx.coroutines.flow.StateFlow

/**
 * Manages tafsirs that live outside the data pack, each in its own `.db` file. Provides the catalog of
 * downloadable tafsirs paired with their on-device state, and reads the texts of installed ones.
 */
interface DownloadedTafsirRepository {
    /** Every downloadable tafsir paired with its current state; emits when a download starts, progresses or ends. */
    val tafsirs: StateFlow<List<Pair<DownloadableTafsir, TafsirDownloadState>>>

    /** Install a tafsir by copying it from the source directory. */
    suspend fun download(slug: String)

    /** Delete a downloaded tafsir, freeing its disk space. */
    suspend fun delete(slug: String)

    /** The tafsir text for [key] from every downloaded tafsir that has it, in catalog order. */
    suspend fun downloadedTafsirs(key: AyahKey): List<TafsirEntry>
}
