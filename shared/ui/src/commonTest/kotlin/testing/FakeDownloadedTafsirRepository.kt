package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A no-op [DownloadedTafsirRepository] that always reports nothing downloaded. */
internal class FakeDownloadedTafsirRepository : DownloadedTafsirRepository {
    override val tafsirs: StateFlow<List<Pair<DownloadableTafsir, TafsirDownloadState>>> =
        MutableStateFlow(DownloadableTafsirs.all.map { it to TafsirDownloadState.NotDownloaded })

    override suspend fun download(slug: String) = Unit

    override suspend fun delete(slug: String) = Unit

    override suspend fun downloadedTafsirs(key: AyahKey): List<TafsirEntry> = emptyList()
}
