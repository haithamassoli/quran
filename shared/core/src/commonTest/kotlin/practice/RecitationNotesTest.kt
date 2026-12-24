package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecitationNotesTest {
    @Test
    fun namesTheOneSoundThatChanged() {
        assertEquals(Slip("ق", "ك"), Slip.of("consonant_qaf_kaf", "قuل", "كuل"))
        val kasra = Slip.of("short_vowel", "ʀaبi", "رiبi")
        assertEquals("fatha" to "kasra", kasra?.let { vowelId(it.expected) to vowelId(it.heard.orEmpty()) })
        // A long alif is a vowel, never the letter ا the reader would take for a hamza's seat.
        assertEquals("alif", Slip.of("vowel_length", "مāل", "مaل")?.let { vowelId(it.expected) })
        assertNull(vowelId("ق"))
    }

    @Test
    fun namesTheLetterAReaderKnowsForEachOfItsForms() {
        assertEquals(Slip("ق", "ك"), Slip.of("consonant_qaf_kaf", "خaلaQ", "خaلaك"))
        assertEquals(Slip("ط", "ت"), Slip.of("consonant_ta_ta", "ʀaهT", "ʀaهت"))
        // Two forms of one letter are not two letters, and a concealed nasal has no letter of its own.
        assertNull(Slip.of("consonant_other", "لāه", "ɫāه"))
        assertNull(Slip.of("consonant_other", "مiɱ", "مiŋ"))
    }

    @Test
    fun saysNothingWhenOnlyTheFormAtAStopDiffers() {
        // «هُدًى» is heard as at a stop, «هuدā», with its alif as a ya: the tanween's fatha was not what changed.
        assertNull(Slip.of("long_vowel", "هuدa", "هuدī"))
        assertNull(Slip.of("short_vowel", "مi", "من"))
    }

    @Test
    fun namesAShortVowelLeftOutInsideTheWordOnly() {
        val damma = Slip.of("short_vowel", "نaعبuدu", "نaعبدu")
        assertEquals(null to "damma", damma?.let { it.heard to vowelId(it.expected) })
        // Stopping on a sukun drops the last vowel rightly.
        assertNull(Slip.of("short_vowel", "نaعبuدu", "نaعبuد"))
        assertNull(Slip.of("consonant_qaf_kaf", "نaعبuدu", "نaعبدu"))
    }

    @Test
    fun saysNothingOfPhonemesTheReaderCannotRead() {
        assertNull(Slip.of("consonant_qaf_kaf", "قuل", "كaل"))
        assertNull(Slip.of("consonant_qaf_kaf", "قuل§", "قuلx"))
        assertNull(Slip.of("ghunna", "ن", "م"))
        assertNull(Slip.of("short_vowel", null, "a"))
        assertFalse(Slip.isSign("<b>"))
        assertFalse(Slip.isSign("a"))
        assertTrue(listOf("ق", "\u064E", "\u0670").all(Slip::isSign), "notes saved by earlier versions")
    }

    @Test
    fun aMaddIsWholeCountsAndOnlyWhenItWasTooShort() {
        assertEquals(Madd(MaddRule.MUTTASIL, 3), Madd.of("muttasil", 2.7))
        assertEquals(Madd(MaddRule.LAZIM, 5), Madd.of("lazim", 4.9))
        // Rounding must not say that a stop held 1.6 counts had the two it needs.
        assertEquals(Madd(MaddRule.ARID, Madd.UNDER_TWO), Madd.of("aarid", 1.6))
        assertNull(Madd.of("muttasil", 5.0))
        assertNull(Madd.of("a_later_rule", 1.0))
        assertNull(Madd.of("lazim", -1.0))
        assertNull(Madd.of("lazim", null))
        assertNull(Madd.of("lazim", 2.0, AyahKey(3, 1)), "read on into «ٱللَّهُ» it may be two counts")
    }

    @Test
    fun aLevelIsItsGroups() {
        assertEquals(CheckLevel.EASY, CheckLevel.of(emptySet()))
        assertEquals(CheckLevel.STRICT, CheckLevel.of(CheckGroup.entries.toSet()))
        assertNull(CheckLevel.of(setOf(CheckGroup.MADD)))
        assertEquals(setOf(CheckGroup.LETTERS, CheckGroup.GHUNNA), CheckGroup.of(listOf("ghunna", "later", "letters")))
        assertTrue(isMemorizationNote("omitted_word"))
        assertFalse(isMemorizationNote("ghunna"))
    }

    @Test
    fun aPageIsJudgedByItsShareOfMissedWords() {
        assertEquals(PageStanding.CLEAN, PageStanding.of(100, 0, 0))
        assertEquals(PageStanding.FEW, PageStanding.of(100, 1, 1))
        assertEquals(PageStanding.MANY, PageStanding.of(100, 2, 1))
        // Two of the Fatiha's 29 words are more than a slip.
        assertEquals(PageStanding.MANY, PageStanding.of(29, 2, 0))
    }

    @Test
    fun aPageCountsOnceBothItsEndsAndMostOfItAreReached() {
        assertTrue(coversPage(List(100) { it !in 40..55 }))
        assertFalse(coversPage(List(100) { it !in 40..65 }), "a third was not heard")
        assertFalse(coversPage(List(100) { it < 94 }), "stopped before the end")
        assertFalse(coversPage(List(100) { it > 5 }), "began after the start")
        assertFalse(coversPage(emptyList()))
    }
}
