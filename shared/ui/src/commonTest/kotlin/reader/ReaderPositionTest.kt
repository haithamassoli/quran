package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReaderPositionTest {
    // The upper fragment belongs to the previous page. Only the vertical layout needs its offset.
    private val stopped = ReadingAnchor(page = 322, first = 321, offset = 600)

    @Test
    fun returningToVerticalReadingKeepsBothFragments() {
        val position = ReaderPosition(stopped, vertical = true)
        val list = assertNotNull(position.list)
        assertEquals(321, list.firstVisibleItemIndex)
        assertEquals(600, list.firstVisibleItemScrollOffset)
        assertEquals(322, position.settledPage)
    }

    @Test
    fun switchingToPageTurnsKeepsThePageAtTheCentre() {
        val position = ReaderPosition(stopped, vertical = false)
        assertEquals(322, position.currentPage)
        assertEquals(322, position.pager.settledPage)
    }

    @Test
    fun facingPagesOpenThePairOfTheExactPage() {
        // Index 321 is page 322, the left page beside 321.
        val left = ReaderPosition(ReadingAnchor(321), vertical = false, spread = true)
        assertEquals(160, left.pager.currentPage)
        assertEquals(321, left.currentPage)
        assertTrue(left.shows(320))
        assertTrue(left.shows(321))
        assertFalse(left.shows(322))
        assertEquals(302, left.pager.pageCount)
    }

    @Test
    fun thePagesAfterTheOneOnScreenAreWantedBeforeThoseBeforeIt() {
        fun ReaderPosition.wanted(pages: IntRange) = pages.sortedBy { order(it - 1) }
        for (vertical in listOf(false, true)) {
            val single = ReaderPosition(ReadingAnchor(page = 46), vertical)
            assertEquals(listOf(47, 48, 49, 46, 45), single.wanted(45..49))
        }
        // Page 48 was asked for, and 47 is as much on screen.
        val pair = ReaderPosition(ReadingAnchor(page = 47), vertical = false, spread = true)
        assertEquals(listOf(47, 48, 49, 50, 46, 45), pair.wanted(45..50))
        assertEquals(listOf(0, 0), listOf(pair.order(46), pair.order(47)))
    }

    @Test
    fun theTextMushafAndTheMushafShareThePageButNotTheRow() {
        val inText = ReadingAnchor(page = 322, first = 3700, offset = 40, inText = true)
        val text = ReaderPosition(inText, vertical = true, textPages = true)
        assertNull(text.list)
        assertEquals(322, text.currentPage)
        // Row 3700 of the text is no page of the mushaf.
        val mushaf = assertNotNull(ReaderPosition(inText, vertical = true).list)
        assertEquals(322, mushaf.firstVisibleItemIndex)
        assertEquals(0, mushaf.firstVisibleItemScrollOffset)
        // Nor is the mushaf's half-read page above a row of the text.
        assertEquals(
            322,
            assertNotNull(ReaderPosition(stopped, vertical = true, textPages = true).column).currentPage - 1,
        )
    }

    @Test
    fun aPlaceIsNotSavedBeforeTheTextIsLaidOut() {
        assertNull(ReaderPosition(stopped, vertical = true, textPages = true).anchor())
        assertEquals(ReadingAnchor(322), ReaderPosition(stopped, vertical = false, textPages = true).anchor())
    }

    @Test
    fun onlyARunningScrollTakesTheTapsOfTheSurahsNames() {
        val position = ReaderPosition(ReadingAnchor(4), vertical = false, textPages = true)
        position.textPage.pager = position.pager
        val scroll = assertNotNull(position.autoScroll)
        assertTrue(position.namesTakeTaps)
        scroll.start()
        assertFalse(position.namesTakeTaps)
        scroll.stop()
        assertTrue(position.namesTakeTaps, "paused, its bar still open")
    }

    @Test
    fun aPlaceSavedBeforeAnUpdateOpensAfterIt() {
        assertEquals(stopped, anchorSaver.restore(listOf(322, 321, 600)), "1.4.0")
        assertEquals(stopped.copy(inText = true), anchorSaver.restore(listOf(322, 321, 600, 1)), "1.5.0")
    }

    @Test
    fun aModeThatChangesWithAJumpOpensWhereTheJumpLeads() =
        runTest {
            // The text column has not read its rows yet, as on a cold start from a link.
            var anchor = ReadingAnchor(page = 4)
            ReaderPosition(
                anchor,
                vertical = true,
                textPages = true,
                onJump = { anchor = it },
            ).jump(41, AyahKey(2, 255))
            assertEquals(41, ReaderPosition(anchor, vertical = false).currentPage)

            // The page settled before the text took its place: the text still opens at the ayah.
            val settled = anchor.settledAt(ReadingAnchor(41))
            assertEquals(AyahKey(2, 255), settled.ayah)
            assertNull(anchor.settledAt(ReadingAnchor(42)).ayah)
        }
}
