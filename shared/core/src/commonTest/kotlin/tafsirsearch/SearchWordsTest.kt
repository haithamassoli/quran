package com.haithamassoli.aywabayan.core.tafsirsearch

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchWordsTest {
    /**
     * The stems are in every index on every phone. When a rule changes and this test with it, [TafsirIndex.FORMAT] must
     * change too, or the search looks up words the old indexes do not have.
     */
    @Test
    fun stemsStayAsTheIndexesHaveThem() {
        assertEquals(1, TafsirIndex.FORMAT)
        val stems =
            mapOf(
                "وَالصَّلَاةِ" to "صلا",
                "الصلوات" to "صلو",
                "المؤمنون" to "مومن",
                "بالمؤمنين" to "مومن",
                "مسؤولية" to "مسوول",
                "مسئولية" to "مسيول",
                "شيء" to "شي",
                "الربا" to "ربا",
                "أولادهم" to "اولاد",
                "وجل" to "وجل",
                "الوالدين" to "والد",
                "للذين" to "ذين",
                "كتابـــهم" to "كتاب",
            )
        assertEquals(stems, stems.mapValues { (word, _) -> searchWords(word).single().stem })
    }

    @Test
    fun aWordKeepsItsPlaceInAVocalisedText() {
        val text = "قال: ﴿وَأَقِيمُوا الصَّلَاةَ﴾، أي: أدُّوها."
        val words = searchWords(text)
        assertEquals(
            listOf("قال", "وَأَقِيمُوا", "الصَّلَاةَ", "أي", "أدُّوها"),
            words.map { text.substring(it.start, it.end) },
        )
        assertEquals("صلاه", words[2].base)
    }

    @Test
    fun aQuestionLeavesTheWordsItAsksAbout() {
        assertEquals(listOf("ربا"), meaningfulWords("ما هو حكم الربا؟").map { it.stem })
        assertEquals(listOf("ما", "هو"), meaningfulWords("ما هو").map { it.stem })
        assertEquals(emptyList(), meaningfulWords("page 12 ١٢"))
    }

    @Test
    fun aSlipIsOneLetterAwayAndNoMore() {
        assertTrue(isOneSlipAway("شيطن", "شيطان"))
        assertTrue(isOneSlipAway("صلاا", "صلا"))
        assertTrue(isOneSlipAway("زكاه", "ذكاه"))
        assertTrue(isOneSlipAway("قيمل", "قميل"))
        assertFalse(isOneSlipAway("صلا", "صلا"))
        assertFalse(isOneSlipAway("قيامه", "قوامين"))
        assertFalse(isOneSlipAway("اب", "با د"))
    }
}
