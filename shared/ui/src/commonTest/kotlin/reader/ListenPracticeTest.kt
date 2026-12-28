package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ListenPracticeTest {
    private val cave = Passage(18, 54, 56)

    private fun words(
        ayah: Int,
        numbers: IntRange,
    ) = numbers.map { WordRef(AyahKey(18, ayah), it) }

    @Test
    fun aTapBringsTheNearerEndToTheAyah() {
        assertEquals(Passage(18, 50, 56), cave.reaching(AyahKey(18, 50)))
        assertEquals(Passage(18, 54, 59), cave.reaching(AyahKey(18, 59)))
        // Between both, the last one moves, as on the web.
        assertEquals(Passage(18, 54, 55), cave.reaching(AyahKey(18, 55)))
        val long = Passage(18, 50, 60)
        assertEquals(Passage(18, 52, 60), long.reaching(AyahKey(18, 52)))
        assertEquals(Passage(18, 50, 58), long.reaching(AyahKey(18, 58)))
        // Another surah on the same page: a passage cannot run over both.
        assertEquals(Passage(19, 3, 3), cave.reaching(AyahKey(19, 3)))
    }

    @Test
    fun theHandlesNeverCrossNorLeaveTheSurah() {
        assertEquals(Passage(18, 56, 56), cave.moved(PassageEnd.FROM, AyahKey(18, 60)))
        assertEquals(Passage(18, 54, 54), cave.moved(PassageEnd.TO, AyahKey(18, 50)))
        assertEquals(Passage(18, 1, 56), cave.moved(PassageEnd.FROM, AyahKey(17, 111)))
        assertEquals(Passage(18, 54, 110), cave.moved(PassageEnd.TO, AyahKey(19, 1)))
    }

    @Test
    fun eachTimeHidesMoreOfTheHeardAyahAlone() {
        val page = words(54, 1..4) + words(55, 1..2)
        val listen = Memorization(1, page, MemorizationPreferences(), save = {}).listen
        listen.options = ListenOptions(Passage(18, 54, 55), each = 1, rounds = 3)
        listen.start()
        assertEquals(page, listen.shown(page))
        listen.session?.turn(forward = true)
        listen.session?.turn(forward = true)
        assertEquals(words(54, 1..2) + words(55, 1..2), listen.shown(page))
        // Four more of its words are on the next page: here all of it that is hidden there still shows.
        listen.count(AyahKey(18, 54), 8)
        assertEquals(page, listen.shown(page))
        listen.options = listen.options.copy(hide = false)
        listen.count(AyahKey(18, 54), 4)
        assertEquals(page, listen.shown(page))
    }

    /** البقرة 1 is one word after the four of the basmala printed with it, which is no part of what the reader learns. */
    @Test
    fun theBasmalaStaysAndDoesNotCount() {
        val opening = (1..5).map { WordRef(AyahKey(2, 1), it) }
        val listen = ListenPractice()
        listen.options = ListenOptions(Passage(2, 1, 1), each = 1, rounds = 3)
        listen.start()
        listen.session?.turn(forward = true)
        assertEquals(opening, listen.shown(opening))
        assertEquals("الٓمٓ", listen.prompt("الٓمٓ"))
        listen.session?.turn(forward = true)
        assertEquals(opening.take(4), listen.shown(opening))
    }

    @Test
    fun aScreenReaderIsToldOnlyTheWordsThatShow() {
        val listen = ListenPractice()
        listen.options = ListenOptions(Passage(18, 54, 54), each = 1, rounds = 3)
        listen.start()
        assertEquals("ا ب ج د", listen.prompt("ا ب ج د"))
        listen.session?.turn(forward = true)
        assertEquals("ا ب", listen.prompt("ا ب ج د"))
        listen.options = ListenOptions(Passage(36, 22, 22), each = 1, rounds = 5)
        listen.start()
        repeat(3) { listen.session?.turn(forward = true) }
        // The page prints «وَمَالِيَ» as two words, of which only the first shows.
        assertEquals("", listen.prompt("وَمَالِيَ لَآ أَعْبُدُ"))
    }

    @Test
    fun theExerciseIsAsItWasAfterAPassageThatLedToAnotherPage() {
        val sessions = PracticeSessions({ MemorizationPreferences() }) {}
        val here = words(54, 1..2)
        val next = words(55, 1..2)
        val exercise = sessions.of(299, here)
        exercise.reveal(here.first())
        exercise.listen.begin(exercise, lesson = null)
        val led = sessions.of(300, next)
        assertSame(exercise.listen, led.listen)
        led.listen.close(led)
        assertEquals(299, led.listen.returning)
        // The page is empty while it loads.
        sessions.of(299, emptyList())
        val back = sessions.of(299, here)
        assertSame(exercise, back)
        assertTrue(back.visible(here.first()))
        assertFalse(back.visible(here.last()))
        // Turned to later by the reader, it starts hidden as every page does.
        sessions.of(300, next)
        assertNotSame(exercise, sessions.of(299, here))
    }

    @Test
    fun aLineUnderTheDockComesIntoSight() {
        val clear = Stretch(50f, 400f)
        val range = pageShifts(clear, text = Stretch(20f, 700f))
        assertEquals(-300f..30f, range)
        assertEquals(-300f, shiftFor(clear, range, focus = Stretch(660f, 700f), now = 30f))
        // In sight already: the page stays where the reader left it.
        assertEquals(-100f, shiftFor(clear, range, focus = Stretch(200f, 240f), now = -100f))
        // An ayah higher than the room there is shows from its beginning.
        assertEquals(-50f, shiftFor(clear, range, focus = Stretch(100f, 600f), now = 0f))
        // Room for the whole page: it only clears the top.
        assertEquals(30f..30f, pageShifts(Stretch(50f, 900f), text = Stretch(20f, 700f)))
    }
}
