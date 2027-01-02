package com.haithamassoli.aywabayan.ui.app

import com.haithamassoli.aywabayan.data.pack.DataPackState
import kotlin.test.Test
import kotlin.test.assertEquals

internal class FirstScreenTest {
    private val copying = DataPackState.Installing(0.5f)

    private fun first(
        pack: DataPackState,
        toured: Boolean?,
        cameByLink: Boolean = false,
    ) = firstScreen(pack, toured, cameByLink)

    @Test
    fun theTourDoesNotWaitForTheCopyAndStaysWhenItEnds() {
        assertEquals(FirstScreen.TOUR, first(copying, toured = false))
        assertEquals(FirstScreen.TOUR, first(DataPackState.Ready, toured = false))
    }

    @Test
    fun whatReadsThePackWaitsForTheWholeCopy() {
        // The app is behind the gate, which shows the progress of the copy.
        assertEquals(FirstScreen.APP, first(copying, toured = true))
        assertEquals(FirstScreen.APP, first(copying, toured = false, cameByLink = true))
    }

    @Test
    fun aPackThatIsMissingOrFailedIsSaidInPlaceOfTheTour() {
        for (pack in listOf(DataPackState.Missing, DataPackState.Failed("disk full"))) {
            assertEquals(FirstScreen.APP, first(pack, toured = false))
            assertEquals(FirstScreen.APP, first(pack, toured = null))
        }
    }

    @Test
    fun theProgressDoesNotFlashBeforeTheTour() {
        assertEquals(FirstScreen.NONE, first(copying, toured = null))
    }
}
