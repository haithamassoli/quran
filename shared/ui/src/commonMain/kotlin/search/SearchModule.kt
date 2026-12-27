package com.haithamassoli.aywabayan.ui.search

import com.haithamassoli.aywabayan.data.tafsirsearch.TafsirSearchTexts
import com.haithamassoli.aywabayan.ui.resources.Res
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** The dictionary and the topics, among the app's resources (docs/internals/tafsir-search.md). */
private object BundledTafsirSearchTexts : TafsirSearchTexts {
    override suspend fun dictionary(): String = Res.readBytes("files/search/dictionary.txt").decodeToString()

    override suspend fun topics(): String = Res.readBytes("files/search/topics.tsv").decodeToString()
}

/** Koin bindings of the reader's search. */
val searchModule: Module =
    module {
        viewModel { SearchViewModel(search = get(), mushaf = get(), tafsirSearch = get(), logger = get()) }
        single<TafsirSearchTexts> { BundledTafsirSearchTexts }
    }
