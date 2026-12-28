package com.haithamassoli.aywabayan.core.search

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SimilarTableTest {
    private val table =
        SimilarTable(
            """
            # المصدر
            1	2:58:1-5/2.3,7:161:1-6/2.3.4	ضابط الأمر	توجيه الأمر	كشف المعاني
            2	7:161:7-10/7,2:58:6-10/6.10	ضابط الأكل
            3	2:58:1-2,2:34:1-2,2:35:1-2,7:11:1-2,17:61:1-2	عبارة تتكرر
            4	21:7,16:43/4	ضابط الآية كلها
            """.trimIndent(),
        )
    private val baqarah = AyahKey(2, 58)
    private val araf = AyahKey(7, 161)

    @Test
    fun entriesOfTheSameAyahsAreOneCardThatComesBeforeWiderOnes() {
        val (pair, phrase) = table.of(baqarah)
        assertEquals(listOf("ضابط الأمر", "ضابط الأكل"), pair.notes.map { it.rule })
        assertEquals(SimilarPlace(baqarah, 1..10, setOf(2, 3, 6, 10)), pair.placeOf(baqarah))
        assertEquals(5, phrase.places.size)
        assertEquals(pair.pair(araf, baqarah), table.pair(araf, baqarah) { null })
    }

    @Test
    fun aRuleThatEntriesOfOneCardShareIsSaidOnce() {
        val card = SimilarTable("1	2:58,7:161	ضابط	أول\n2	7:161,2:58	ضابط	ثان\n3	2:58,7:161	ضابط").of(araf).single()
        assertEquals(listOf("ضابط" to "أول", "" to "ثان"), card.notes.map { it.rule to it.reason })
    }

    @Test
    fun aPairComesFromTheCardThatTellsItApart() {
        val table = SimilarTable("1	2:58:1-2,7:161:1-2	يتفقان\n2	2:58:3-4/4,7:161:3-4/4,2:34:1-2	يختلفان")
        val texts = mapOf(baqarah to "وإذ قلنا هذه القرية", araf to "وإذ قلنا هذه المدينة", AyahKey(2, 34) to "أ ب")
        assertEquals(
            "يختلفان",
            table
                .pair(baqarah, araf, texts::get)
                ?.notes
                ?.single()
                ?.rule,
        )
        assertEquals(
            "يتفقان",
            table
                .pair(baqarah, araf) { null }
                ?.notes
                ?.single()
                ?.rule,
        )
    }

    @Test
    fun onlyWhatTellsAFewPlacesApartIsMarked() {
        assertEquals(setOf(2, 3, 6, 10), table.marks(baqarah))
        assertTrue(table.marks(AyahKey(2, 34)).isEmpty())
        assertNull(table.confused(WordRef(baqarah, 1)))
        assertEquals(
            araf,
            table
                .confused(WordRef(baqarah, 6))
                ?.places
                ?.last()
                ?.ayah,
        )
    }

    /** «ادخلوا هذه القرية» is of no use to one who memorized one of its two places. */
    @Test
    fun theMarksOfAReaderAreBetweenPlacesTheyMemorized() {
        assertEquals(table.marks(baqarah), table.marked { true }[baqarah])
        assertEquals(setOf(2, 3, 6, 10), table.marked { it.surah in setOf(2, 7) }[baqarah])
        assertTrue(table.marked { it.surah == 2 }.isEmpty())
        // Of three alike, two memorized are enough, and the third has no marks.
        val three = SimilarTable("1\t2:58:1-4/2,7:161:1-4/2,20:1/1").marked { it.surah != 20 }
        assertEquals(setOf(baqarah, araf), three.keys)
    }

    @Test
    fun aQuestionGoesOnFromWhatTwoPlacesShare() {
        val card = SimilarTable("9\t2:58:2-5,7:161:1-4\tضابط").of(baqarah).single()

        fun cue(
            here: String,
            there: String,
            vararg around: Pair<Int, String>,
        ) = card.cue(
            baqarah,
            (mapOf(baqarah to here, araf to there) + around.map { AyahKey(2, it.first) to it.second })::get,
        )
        val (here, there) = "ثم إن الذين آمنوا والنصارى" to "إن الذين آمنوا والصابئون"
        assertEquals(SimilarCue("ثم إن الذين آمنوا", null), cue(here, there), "from the start of its ayah")
        assertEquals("ثم وما جعله", cue("ثم وما جعله إلا بشرى", "وما جعله لكم إلا")?.text, "a word only the other has")
        assertNull(cue("ثم إن الذين آمنوا والنصارى", "إن الذين آمنوا"), "the other place ends there")
        // The surah has these words twice: the ayah before says which are meant, unless it is there twice too.
        val twice = arrayOf(57 to "وظللنا", 90 to "كلا ثم إن الذين آمنوا")
        assertEquals(AyahKey(2, 57), cue(here, there, *twice)?.before)
        assertNull(cue(here, there, *twice, 89 to "وظللنا"))
        // Far into a long ayah it is not begun from its start, and says so.
        val far = SimilarTable("9\t2:58:14-17,7:161:1-4").of(baqarah).single()
        val long = (1..13).joinToString(" ") { "كلمة$it" } + " إن الذين آمنوا والنصارى"
        assertEquals(
            "… كلمة10 كلمة11 كلمة12 كلمة13 إن الذين آمنوا",
            far.cue(baqarah, mapOf(baqarah to long, araf to there)::get)?.text,
        )
        assertNull(cue("ثم إن الله غفور رحيم", "إن ربك عزيز حكيم"), "one shared word asks nothing")
        assertNull(cue("ثم إن الذين آمنوا والنصارى", "إن الذين آمنوا والنصارى"), "nothing tells them apart")
    }

    /** سبيلا with either form of its tanween, and an ayah a hizb begins with, are the same to a reader. */
    @Test
    fun whatReadsTheSameIsFoundWhateverItsMarks() {
        val texts = listOf("إلى ربه سَبِيلًا", "۞ إلى ربه سَبِيلٗا", "إلى ربه دليلا", "إلى ربه سَبِيلٌ")
        assertTrue(readsLike(texts[0], texts[1]))
        assertEquals(listOf(1), repeatsOf(0, texts))
        assertTrue(repeatsOf(2, texts).isEmpty())
    }

    /** البقرة ١١٩ and فاطر ٢٤ begin alike but for a pause mark, البقرة ٢٢٥ and المائدة ٨٩ but for a joined letter. */
    @Test
    fun anAyahThatBeginsLikeAnotherIsFoundWhateverItsMarks() {
        val sent = "بَشِيرٗا وَنَذِيرٗا"
        val texts =
            listOf(
                "$sent\u06D6 ولا تسأل",
                "$sent\u06DA وإن من",
                "لَّا يُؤَاخِذُكُمُ في",
                "لَا يُؤَاخِذُكُمُ ولكن",
                sent.dropLast(3),
            )
        assertTrue(alsoBegins(0, "$sent\u06D6", texts))
        assertTrue(alsoBegins(2, "لَّا يُؤَاخِذُكُمُ", texts))
        assertFalse(alsoBegins(0, texts[0], texts))
    }

    @Test
    fun anExcerptKeepsAFewWordsAroundThePassageAndMarksWhatDiffers() {
        val card = SimilarTable("9\t2:58:8-9/9,7:161:3-4/4\tضابط").of(baqarah).single()
        val texts = mapOf(baqarah to "١ ٢ ٣ ٤ ٥ ٦ ٧ قل هنا ١٠ ١١ ١٢ ١٣ ١٤ ١٥ ١٦", araf to "١ ٢ قل هناك ٥")
        val (first, second) = card.excerpts(araf, texts::get)
        assertEquals("١ ٢ قل هناك ٥", first.words.joinToString(" ") { it.text })
        assertEquals("٤ ٥ ٦ ٧ قل هنا ١٠ ١١ ١٢ ١٣", second.words.joinToString(" ") { it.text })
        assertEquals(listOf("هناك"), first.words.filter { it.different }.map { it.text })
        assertEquals(listOf("قل", "هنا"), second.words.filter { it.inside }.map { it.text })
        assertTrue(second.cutBefore && second.cutAfter && !first.cutBefore && !first.cutAfter)
    }

    /** The page counts the basmala in the first ayah of البقرة, and prints «ومالي» of يس 22 as two words. */
    @Test
    fun wordsOfThePageFindTheirWordsInTheText() {
        fun inside(
            entry: String,
            text: String,
        ) = SimilarTable("1\t$entry").of(AyahKey.parse(entry.substringBeforeLast(':'))!!).single().let { card ->
            card
                .excerpts(null) { text }
                .single()
                .words
                .filter { it.inside }
                .map { it.text }
        }
        assertEquals(listOf("الٓمٓ"), inside("2:1:5-5", "الٓمٓ"))
        assertEquals(listOf("لا", "أعبد"), inside("36:22:3-4", "ومالي لا أعبد الذي"))
    }
}
