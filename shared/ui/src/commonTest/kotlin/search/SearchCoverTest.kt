package com.haithamassoli.aywabayan.ui.search

import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.Fold
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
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
    private val phone = WindowShape(DpSize(402.dp, 874.dp))
    private val duoOpen =
        WindowShape(
            DpSize(951.dp, 669.dp),
            Fold(DpRect(475.dp, 0.dp, 475.dp, 669.dp), vertical = true, halfOpen = false),
        )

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
        covering.forEach { assertTrue(it.coversPage(WindowShape(DpSize(466.dp, 678.dp))), "$it") }
    }

    @Test
    fun onTwoPanesThePageShowsBesideEveryState() {
        covering.forEach { assertFalse(it.coversPage(duoOpen), "$it") }
        covering.forEach { assertFalse(it.coversPage(WindowShape(DpSize(874.dp, 402.dp))), "$it") }
    }

    @Test
    fun theSearchPaneEndsAtTheFold() {
        assertNull(searchPaneWidth(phone))
        assertNull(searchPaneWidth(WindowShape(DpSize(466.dp, 678.dp))))
        assertEquals(476.dp, searchPaneWidth(duoOpen))
        val hinge =
            WindowShape(
                DpSize(951.dp, 669.dp),
                Fold(DpRect(470.dp, 0.dp, 481.dp, 669.dp), vertical = true, halfOpen = false),
            )
        assertEquals(470.dp, searchPaneWidth(hinge))
        assertEquals(683.dp, searchPaneWidth(WindowShape(DpSize(1366.dp, 1024.dp))))
    }
}
