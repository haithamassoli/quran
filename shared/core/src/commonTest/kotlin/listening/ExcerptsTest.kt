package com.haithamassoli.aywabayan.core.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.text.ArabicNormalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExcerptsTest {
    @Test
    fun everyExcerptHasItsOwnIdAndFileAndMarksThatCanBeFollowed() {
        val all = Excerpts.all
        assertEquals(all.size, all.map { it.id }.distinct().size)
        assertEquals(all.size, all.map { it.url }.distinct().size)
        for (excerpt in all) {
            assertTrue(Regex("[a-z0-9]+(-[a-z0-9]+)*").matches(excerpt.id), excerpt.id)
            assertNull(Reciters.find(excerpt.id))
            assertTrue(excerpt.url.startsWith("https://"), excerpt.id)
            for (mark in excerpt.marks) assertTrue(AyahKey.isValid(excerpt.surah, mark.ayah), "${excerpt.id} $mark")
            assertEquals(0, excerpt.marks.first().start, excerpt.id)
            val starts = excerpt.marks.map { it.start }
            assertEquals(starts.distinct().sorted(), starts, excerpt.id)
            assertTrue(starts.last() < excerpt.duration, excerpt.id)
            // A reciter goes back to repeat, and never leaves an ayah out on the way forward.
            val ayahs = excerpt.marks.map { it.ayah }
            assertTrue(ayahs.zipWithNext().all { (from, to) -> to <= from + 1 && to != from }, excerpt.id)
        }
    }

    @Test
    fun aRepeatedAyahHasAPlaceForEachTimeItIsHeard() {
        val repeated =
            Excerpt(
                "test",
                "قارئ",
                69,
                "https://example.org/a.mp3",
                40_000,
                listOf(ExcerptMark(19, 0), ExcerptMark(20, 10_000), ExcerptMark(19, 25_000)),
            )
        assertEquals(19..20, repeated.ayahs)
        assertEquals(listOf(AyahKey(69, 19), AyahKey(69, 20), AyahKey(69, 19)), (0..2).map(repeated::key))
        assertEquals(listOf(10_000L, 25_000L, null), (0..2).map(repeated::end))
    }

    @Test
    fun theListIsAPlaylistThatEnds() {
        val first = Excerpts.all.first()
        val second = Excerpts.all[1]
        assertEquals(second, Excerpts.after(first))
        assertEquals(first, Excerpts.before(second))
        assertNull(Excerpts.before(first))
        assertNull(Excerpts.after(Excerpts.all.last()))
    }

    @Test
    fun theRecitationsOfAPersonStandTogetherInTheOrderOfTheMushaf() {
        // The lists make one group of neighbours, and the playlist goes from one of them to the next.
        val persons = Excerpts.all.map { it.person }
        assertEquals(persons.distinct().size, 1 + persons.zipWithNext().count { (one, next) -> one != next })
        for ((person, own) in Excerpts.all.groupBy { it.person }) {
            val places = own.map { AyahKey(it.surah, it.ayahs.first) }
            assertEquals(places.sorted(), places, person)
        }
    }

    @Test
    fun aPersonIsSpelledAsAmongTheReciters() {
        // Otherwise one search would find only a part of what the person has here.
        val plain = { name: String -> ArabicNormalizer.normalize(name).replace(" ", "") }
        val reciters = Reciters.all.associate { plain(it.person) to it.person }
        for (excerpt in Excerpts.all) {
            assertEquals(reciters[plain(excerpt.person)] ?: excerpt.person, excerpt.person, excerpt.id)
        }
    }
}
