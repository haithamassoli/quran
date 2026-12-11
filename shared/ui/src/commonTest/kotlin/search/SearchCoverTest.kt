package com.haithamassoli.aywabayan.ui.search

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The reader stops drawing its page while the search covers it; only the idle scrim lets it show through. */
internal class SearchCoverTest {
    @Test
    fun theIdleScrimLetsThePageShow() {
        assertFalse(SearchUiState.Idle.coversPage)
    }

    @Test
    fun everyOtherStateCoversThePage() {
        val covering =
            listOf(
                SearchUiState.Loading,
                SearchUiState.Failed,
                SearchUiState.Results(emptyList()),
                SearchUiState.Results(
                    listOf(SearchSection(SearchSectionKind.PAGES, listOf(SearchHit.Page(5, emptyList())))),
                ),
            )
        covering.forEach { assertTrue(it.coversPage, "$it") }
    }
}
