package com.haithamassoli.aywabayan.ui.reader

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class StudyTipTest {
    @Test
    fun theTipShowsOverTheMushafPageOfTheReadingAndTajweedModes() {
        assertTrue(studyTipShown(pending = true, ReaderMode.READING, obscured = false, scrolling = false))
        assertTrue(studyTipShown(pending = true, ReaderMode.TAJWEED, obscured = false, scrolling = false))
    }

    @Test
    fun theTipWaitsForThePageAndNeverShowsElsewhere() {
        assertFalse(studyTipShown(pending = false, ReaderMode.READING, obscured = false, scrolling = false))
        assertFalse(studyTipShown(pending = true, ReaderMode.READING, obscured = true, scrolling = false))
        assertFalse(studyTipShown(pending = true, ReaderMode.READING, obscured = false, scrolling = true))
        assertFalse(
            studyTipShown(pending = true, ReaderMode.READING, obscured = false, scrolling = false, zoomed = true),
        )
        for (mode in listOf(ReaderMode.TEXT, ReaderMode.TAFSIR, ReaderMode.PRACTICE, ReaderMode.LISTENING)) {
            assertFalse(studyTipShown(pending = true, mode, obscured = false, scrolling = false), "$mode")
        }
    }
}
