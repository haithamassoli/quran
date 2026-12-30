package com.haithamassoli.aywabayan.ui.listening

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AyahFollowTest {
    private val follow = AyahFollow().apply { enter("2") }

    private fun leave() {
        follow.scrolls()
        follow.rests(inSight = false, part = 0f)
    }

    @Test
    fun theVoiceNeverPullsTheReaderBack() {
        leave()
        assertFalse(follow.moves(inSight = false, scrolling = false))
        // Nor after any time: only an ayah in sight, or the reader, ends it.
        follow.settle()
        assertTrue(follow.away)
        assertTrue(follow.browsing)
        assertTrue(follow.moves(inSight = true, scrolling = false))
        assertFalse(follow.away)
        follow.settle()
        assertFalse(follow.browsing)
    }

    @Test
    fun aScrollUnderWayIsNotCutShortByTheNextAyah() {
        follow.scrolls()
        assertFalse(follow.moves(inSight = true, scrolling = true))
        follow.rests(inSight = true, part = 0f)
        assertTrue(follow.moves(inSight = false, scrolling = false))
    }

    @Test
    fun askingForTheAyahAndAnotherSurahBringTheListBack() {
        leave()
        follow.ask()
        assertFalse(follow.away || follow.browsing)
        assertEquals(1, follow.asked)
        leave()
        // The screen opens again on the same surah, turned or back from the tafsir.
        assertFalse(follow.enter("2"))
        assertTrue(follow.away)
        // Even if none of its ayahs can be read, and no list enters it.
        follow.hears("3", 1)
        assertFalse(follow.away || follow.browsing)
        assertTrue(follow.enter("3"))
        assertFalse(follow.away || follow.browsing)
    }

    @Test
    fun theNextAyahStartsAtItsBeginning() {
        follow.hears("2", 282)
        follow.scrolls()
        follow.rests(inSight = true, part = 0.7f)
        // Drawn again, turned, or back from the tafsir.
        follow.hears("2", 282)
        assertEquals(0.7f, follow.part)
        follow.hears("2", 283)
        assertEquals(0f, follow.part)
    }
}
