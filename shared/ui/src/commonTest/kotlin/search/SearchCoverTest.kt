package com.haithamassoli.aywabayan.ui.search

import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.testing.verticalFold
import com.haithamassoli.aywabayan.ui.testing.window
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The reader stops drawing its page while the search covers it: on one pane, in every state but the idle scrim. On
 * two panes the search keeps to the right one and the page always shows beside it.
 */
internal class SearchCoverTest {
    private val phone = window(402, 874)
    private val duoOpen = window(951, 669, verticalFold(475, 669))

    private val covering =
        listOf(
            SearchUiState.Loading,
            SearchUiState.Failed,
            SearchUiState.Results(emptyList()),
            SearchUiState.Results(
                listOf(SearchSection(SearchSectionKind.PAGES, listOf(SearchHit.Page(5, emptyList())))),
            ),
        )

    @Test
    fun theIdleScrimLetsThePageShow() {
        assertFalse(SearchUiState.Idle.coversPage(phone))
        assertFalse(SearchUiState.Idle.coversPage(duoOpen))
    }

    @Test
    fun onOnePaneEveryOtherStateCoversThePage() {
        covering.forEach { assertTrue(it.coversPage(phone), "$it") }
        covering.forEach { assertTrue(it.coversPage(window(466, 678)), "$it") }
    }

    @Test
    fun onTwoPanesThePageShowsBesideEveryState() {
        covering.forEach { assertFalse(it.coversPage(duoOpen), "$it") }
        covering.forEach { assertFalse(it.coversPage(window(874, 402)), "$it") }
    }

    @Test
    fun theSearchPaneEndsAtTheFold() {
        assertNull(searchPaneWidth(phone))
        assertNull(searchPaneWidth(window(466, 678)))
        assertEquals(476.dp, searchPaneWidth(duoOpen))
        assertEquals(470.dp, searchPaneWidth(window(951, 669, verticalFold(470, 669, hinge = 11))))
        assertEquals(683.dp, searchPaneWidth(window(1366, 1024)))
    }
}
