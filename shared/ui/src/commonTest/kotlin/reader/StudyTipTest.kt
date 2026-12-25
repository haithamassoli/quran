package com.haithamassoli.aywabayan.ui.reader

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class StudyTipTest {
    @Test
    fun theTipShowsWhereAWordCanBeStudied() {
        for (mode in listOf(ReaderMode.READING, ReaderMode.TAJWEED, ReaderMode.TEXT)) {
            assertTrue(studyTipShown(pending = true, mode, obscured = false, scrolling = false), "$mode")
        }
    }

    @Test
    fun theTipWaitsForThePageAndNeverShowsElsewhere() {
        assertFalse(studyTipShown(pending = false, ReaderMode.READING, obscured = false, scrolling = false))
        assertFalse(studyTipShown(pending = true, ReaderMode.READING, obscured = true, scrolling = false))
        assertFalse(studyTipShown(pending = true, ReaderMode.READING, obscured = false, scrolling = true))
        // A shared link may be the first thing the app ever shows.
        assertFalse(
            studyTipShown(pending = true, ReaderMode.READING, obscured = false, scrolling = false, pointing = true),
        )
        for (mode in listOf(ReaderMode.TAFSIR, ReaderMode.PRACTICE, ReaderMode.LISTENING)) {
            assertFalse(studyTipShown(pending = true, mode, obscured = false, scrolling = false), "$mode")
        }
    }
}
