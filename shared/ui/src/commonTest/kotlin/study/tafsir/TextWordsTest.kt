package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The recited word of the printed page, found in the text mushaf's line of the ayah. */
class TextWordsTest {
    private fun word(
        key: AyahKey,
        text: String,
        number: Int,
    ) = printedWordRange(key, text, number)?.let { text.substring(it.first, it.last + 1) }

    @Test
    fun wordsAreTheSpaceSeparatedPartsOfTheText() {
        val text = "ذَٰلِكَ ٱلۡكِتَٰبُ لَا رَيۡبَۛ فِيهِۛ هُدٗى لِّلۡمُتَّقِينَ"
        val key = AyahKey(2, 2)
        assertEquals("ذَٰلِكَ", word(key, text, 1))
        assertEquals("رَيۡبَۛ", word(key, text, 4))
        assertEquals("لِّلۡمُتَّقِينَ", word(key, text, 7))
        assertNull(word(key, text, 8))
        assertNull(word(key, text, 0))
    }

    @Test
    fun theQuarterSignBeforeTheFirstWordIsNotPartOfIt() {
        val text = "۞\u00A0إِنَّ ٱللَّهَ لَا يَسۡتَحۡيِۦٓ"
        assertEquals("إِنَّ", word(AyahKey(2, 26), text, 1))
        assertEquals("ٱللَّهَ", word(AyahKey(2, 26), text, 2))
    }

    @Test
    fun theTwoAyahsWhoseBoxesCountOtherwise() {
        // The basmala printed above «الٓمٓ» is counted by the boxes of 2:1, not by its text.
        assertNull(word(AyahKey(2, 1), "الٓمٓ", 4))
        assertEquals("الٓمٓ", word(AyahKey(2, 1), "الٓمٓ", 5))
        // The boxes of 36:22 cut «وَمَالِيَ» in two.
        val yasin = "وَمَالِيَ لَآ أَعۡبُدُ ٱلَّذِي فَطَرَنِي وَإِلَيۡهِ تُرۡجَعُونَ"
        assertEquals("وَمَالِيَ", word(AyahKey(36, 22), yasin, 1))
        assertEquals("وَمَالِيَ", word(AyahKey(36, 22), yasin, 2))
        assertEquals("لَآ", word(AyahKey(36, 22), yasin, 3))
        assertEquals("تُرۡجَعُونَ", word(AyahKey(36, 22), yasin, 8))
    }

    @Test
    fun aPressOnTheTextFindsTheWordItsRangeCameFrom() {
        val quarter = "۞\u00A0إِنَّ ٱللَّهَ لَا يَسۡتَحۡيِۦٓ"
        val yasin = "وَمَالِيَ لَآ أَعۡبُدُ ٱلَّذِي فَطَرَنِي وَإِلَيۡهِ تُرۡجَعُونَ"
        listOf(
            Triple(AyahKey(2, 26), quarter, 1..4),
            Triple(AyahKey(2, 1), "الٓمٓ", 5..5),
            Triple(AyahKey(36, 22), yasin, 3..8),
        ).forEach { (key, text, words) ->
            for (word in words) {
                val range = printedWordRange(key, text, word)!!
                assertEquals(word, printedWordAt(key, text, range.first), "$key:$word, first letter")
                assertEquals(word, printedWordAt(key, text, range.last), "$key:$word, last letter")
            }
        }
        // The sign that opens the quarter, and the space after a word, belong to the word beside them.
        assertEquals(1, printedWordAt(AyahKey(2, 26), quarter, 0))
        assertEquals(1, printedWordAt(AyahKey(2, 26), quarter, quarter.indexOf(' ')))
        // «وَمَالِيَ» is two words of the page: «وَمَا» and «لِيَ».
        assertEquals(1, printedWordAt(AyahKey(36, 22), yasin, 2))
        assertEquals(2, printedWordAt(AyahKey(36, 22), yasin, yasin.indexOf('ل')))
    }
}
