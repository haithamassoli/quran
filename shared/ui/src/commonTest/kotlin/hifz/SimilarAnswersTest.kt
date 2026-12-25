package com.haithamassoli.aywabayan.ui.hifz

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.ayahAt
import com.haithamassoli.aywabayan.core.hifz.ayahIndex
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a question of two similar ayahs has to show for one answer alone to be right. */
class SimilarAnswersTest {
    private val asked = AyahKey(68, 28)
    private val twin = AyahKey(56, 67)
    private val question = ayahIndex(68, 28).let { HifzQuestion(HifzQuestionKind.SIMILAR, ayahIndex(56, 67), it, it) }

    private fun rows(texts: Map<AyahKey, String>) =
        List(TOTAL_AYAHS) { index ->
            val key = ayahAt(index)
            val text = texts[key] ?: "آية$index"
            SearchableAyah(key, 1, text, text)
        }

    /** «بل نحن محرومون» is in al-Waqiah and, one ayah before the one asked about, in al-Qalam. */
    @Test
    fun theNameOfASurahThatHasBothIsNotEnough() {
        val texts = mapOf(asked to "قال أوسطهم", twin to "بل نحن محرومون")
        assertNull(question.before(rows(texts), null))
        val both = rows(texts + (AyahKey(68, 27) to "بل نحن محرومونۚ"))
        assertEquals(AyahKey(68, 27), question.before(both, null)?.key)
    }

    @Test
    fun everyOtherPlaceOfARepeatedAyahIsAnAnswer() {
        val again = AyahKey(37, 81)
        val texts = listOf(asked, twin, again).associateWith { "إنه من عبادنا" }
        assertEquals(setOf(asked, again), question.repeats(rows(texts)).map { it.key }.toSet())
        assertEquals(emptyList(), question.repeats(rows(texts - asked)))
    }
}
