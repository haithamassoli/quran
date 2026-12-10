package com.haithamassoli.aywabayan.ui.search

import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Koin bindings of the reader's search. */
val searchModule: Module =
    module {
        viewModel { SearchViewModel(search = get(), mushaf = get(), logger = get()) }
    }
