package com.haithamassoli.aywabayan.core.study

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StudySegmentsTest {
    private fun segments(text: String) = studySegments(text).map { text.substring(it.first, it.last + 1) }

    @Test
    fun endsAtSentenceEndsAndLineBreaksWithoutTheWhitespaceAround() {
        assertEquals(
            listOf("قال الله لهم.", "ما الحكمة في خلقهم؟", "إني أعلم!", "عنوان"),
            segments(
                """  قال الله لهم.  ما الحكمة في خلقهم؟ إني أعلم!

  عنوان  
""",
            ),
        )
    }

    @Test
    fun endsAtACommaOrColonOnlyAfterAClause() {
        // From المختصر (البقرة ٣٠): «قائلين:» is too short to stand alone, and so is the clause after it.
        val text = "فسأل الملائكةُ ربَّهم عن الحكمة، قائلين: ونحن أهل طاعتك، ننزهك حامدين لك، لا نفتر عن ذلك."
        assertEquals(
            listOf("فسأل الملائكةُ ربَّهم عن الحكمة،", "قائلين: ونحن أهل طاعتك، ننزهك حامدين لك،", "لا نفتر عن ذلك."),
            segments(text),
        )
    }

    @Test
    fun neverEndsInsideAQuranQuotation() {
        val text = "فقالوا: {ونحن نسبح بحمدك. ونقدس\nلك}؛ أي: ننزهك. ﴿قال إني أعلم، ما لا تعلمون﴾ وبعد."
        assertEquals(
            listOf("فقالوا: {ونحن نسبح بحمدك. ونقدس\nلك}؛", "أي: ننزهك.", "﴿قال إني أعلم، ما لا تعلمون﴾ وبعد."),
            segments(text),
        )
    }

    @Test
    fun aStrayBracketIsPlainText() {
        assertEquals(listOf("أ { ب.", "ج {د. هـ} و.", "ز."), segments("أ { ب. ج {د. هـ} و. ز."))
    }

    @Test
    fun cutsAnUnpunctuatedRunAtTheNextWordPastTheCap() {
        // البغوي runs on for hundreds of characters without punctuation.
        val word = "وَقِيلَ"
        val text = List(100) { word }.joinToString(" ")
        val pieces = segments(text)
        assertEquals(text.replace(" ", ""), pieces.joinToString("").replace(" ", ""))
        pieces.dropLast(1).forEach { assertTrue(it.length in MAX_SEGMENT..MAX_SEGMENT + word.length, "${it.length}") }
    }

    @Test
    fun readsThePunctuationOfTheSourcesAsTheyMeanIt() {
        // The hemistichs of a verse in الطبري (١:١), a spaced ellipsis in the إعراب (٢٤:٤), a sentence end inside a
        // hadith's closing quote in السعدي (٩:٧٨), and a rule of underscores that is no text at all.
        assertEquals(
            listOf("فإذا وذلك لا مهاه لذكره ... والدهر يعقب صالحا بفساد", "ثم قال: ومعناها."),
            segments("فإذا وذلك لا مهاه لذكره ... والدهر يعقب صالحا بفساد\nثم قال: ومعناها."),
        )
        assertEquals(listOf("وجملة «يرمون. . .» صلة."), segments("وجملة «يرمون. . .» صلة."))
        assertEquals(listOf("قال: «اللهم اغفر لهم!»", "ثلاثًا."), segments("قال: «اللهم اغفر لهم!» ثلاثًا."))
        assertEquals(listOf("أول.", "آخر."), segments("أول.\n__________\nآخر."))
    }

    @Test
    fun keyIgnoresLayoutAndDigitForms() {
        assertEquals(segmentKey("ونحن نسبح (30) بحمدك"), segmentKey(" {ونحن  نسبـــح\n(٣٠) بحمدك} "))
    }

    @Test
    fun resolvesWhereTheTextStillReadsTheSame() {
        val keys = listOf("أ", "ب", "ج", "د")
        val bc = segmentKey("ب ج")
        assertEquals(1, resolveSegments(keys, start = 1, count = 2, key = bc, before = "أ", after = "د"))
        // Two segments were inserted before it: the one run that reads the same is it, whatever its neighbours.
        assertEquals(3, resolveSegments(listOf("س", "ص") + keys, 1, 2, bc, before = "?", after = "?"))
    }

    @Test
    fun aRepeatedPassageResolvesOnlyBetweenTheSameNeighbours() {
        val repeated = segmentKey("وبنحو الذي قلنا في ذلك قال أهل التأويل.")
        val keys = listOf("أ", repeated, "ب", repeated, "ج")
        // The entry gained a segment, so the ordinal is off by one: the neighbours tell the two apart.
        val moved = listOf("س") + keys
        assertEquals(4, resolveSegments(moved, start = 3, count = 1, key = repeated, before = "ب", after = "ج"))
        assertEquals(2, resolveSegments(moved, start = 1, count = 1, key = repeated, before = "أ", after = "ب"))
        // A copy inserted above brings the same text to the note's old ordinal: the neighbours still tell them apart.
        val inserted = listOf("أ", repeated, "س", repeated, "ب", repeated, "ج")
        assertEquals(5, resolveSegments(inserted, start = 3, count = 1, key = repeated, before = "ب", after = "ج"))
        // Copies between the same neighbours: the note stays on its own ordinal.
        val twins = listOf("أ", repeated, "ب", "أ", repeated, "ب")
        assertEquals(4, resolveSegments(twins, start = 4, count = 1, key = repeated, before = "أ", after = "ب"))
        // Neighbours that match none of the copies cannot tell which one the note was on.
        assertNull(resolveSegments(moved, start = 0, count = 1, key = repeated, before = "د", after = "ج"))
    }

    @Test
    fun aChangedPassageResolvesToNothing() {
        val keys = listOf("أ", "ب", "ج")
        assertNull(resolveSegments(keys, start = 1, count = 1, key = "د", before = "أ", after = "ج"))
        assertNull(resolveSegments(keys, start = 1, count = 2, key = "بد", before = "أ", after = ""))
        assertNull(resolveSegments(keys, start = 0, count = 4, key = "أبجد", before = "", after = ""))
        assertNull(resolveSegments(emptyList(), start = 0, count = 1, key = "أ", before = "", after = ""))
    }
}
