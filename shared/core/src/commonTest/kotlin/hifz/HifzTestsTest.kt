package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.search.SimilarTable
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HifzTestsTest {
    /** Stand-ins, each different: which ayahs are asked depends on their places, not on their words. */
    private val texts = List(TOTAL_AYAHS) { "آية رقم $it من الآيات الكثيرة" }

    private fun deck(
        record: HifzRecord,
        request: HifzRequest,
    ) = hifzDeck(record, request, texts, Random(3))

    private fun knowing(pages: IntRange) =
        HifzRecord().after(
            HifzCommand.Begin(HifzPlan(), pages.flatMap(MushafUnits::ofPage).map { HifzKnown(it.id) }),
            20_000,
        )

    @Test
    fun aJuzIsAskedAboutFromEndToEnd() {
        val request = HifzRequest(22, 41, listOf(HifzQuestionKind.CONTINUE), 8)
        val pages = deck(knowing(22..41), request).map { MushafUnits.ofAyah(ayahAt(it.ayah)).page }
        assertEquals(8, pages.size)
        assertEquals(pages.sorted(), pages)
        assertTrue(pages.first() <= 26 && pages.last() >= 37, "$pages")
    }

    @Test
    fun onlyWhatIsMemorizedIsAskedAbout() {
        val request = HifzRequest(1, 604, HifzQuestionKind.entries - HifzQuestionKind.SIMILAR, 20)
        val questions = deck(knowing(582..604), request)
        assertEquals(20, questions.size)
        val first = ayahIndex(78, 1)
        assertTrue(questions.all { it.ayah >= first && it.first >= first })
    }

    /** The scholars' pair is asked, not the ayah that shares most words; without one in the table the wording decides. */
    @Test
    fun similarPairsComeFromTheTableFirst() {
        val (asked, tabled, closest) = listOf(ayahIndex(112, 1), ayahIndex(7, 161), ayahIndex(9, 9))
        val said = mapOf(asked to "قل هو الله أحد", tabled to "قل هذا أحد", closest to "قل هو الله الواحد")
        val quran = List(TOTAL_AYAHS) { said[it] ?: "آية$it" }
        val request = HifzRequest(604, 604, listOf(HifzQuestionKind.SIMILAR), 1)

        fun other(table: String) =
            hifzDeck(HifzRecord(), request, quran, Random(3), SimilarTable(table))
                .single()
                .also {
                    assertEquals(asked, it.first)
                }.ayah
        assertEquals(tabled, other("1\t112:1:1-4/2.3,7:161:1-3/2\tضابط"))
        assertEquals(closest, other("1\t2:58:1-5/2,7:161:1-6/2\tضابط"))
    }

    /** Surahs share pages: a test of one must not wander into its neighbours. */
    @Test
    fun aSurahIsAskedAboutAlone() {
        val questions = deck(knowing(582..604), ofSurah(112))
        assertTrue(questions.isNotEmpty())
        assertTrue(questions.all { ayahAt(it.first).surah == 112 && ayahAt(it.last).surah == 112 })
    }

    @Test
    fun aScoreIsSetBesideTheLastTestOfTheSameThing() {
        fun test(
            at: Long,
            request: HifzRequest,
            kind: HifzTestKind = HifzTestKind.JUZ,
        ) = hifzTest(kind, request, emptyList(), at, 20_000)
        val earlier = listOf(test(3, ofSurah(2)), test(2, juzRequest(30)), test(1, juzRequest(30)))
        assertEquals(2, earlier.previous(test(4, juzRequest(30)))?.at)
        assertNull(earlier.previous(test(2, ofSurah(2))))
        assertEquals(3, earlier.previous(test(4, ofSurah(2)))?.at)
        assertNull(earlier.previous(test(4, juzRequest(30), HifzTestKind.EXAM)))
        // An exam of five questions says little beside one of twenty.
        assertNull(earlier.previous(test(4, juzRequest(30)).copy(asked = 20)))
        val quick = test(1, quickRequest(), HifzTestKind.QUICK)
        assertNull(listOf(quick).previous(quick.copy(at = 2)))
    }

    /** A surah of forty-eight pages runs through whole ajza', but a few questions on it are no test of them. */
    @Test
    fun aTestOfASurahLeavesItsJuzToBeTested() {
        val learned = MushafUnits.ofJuz(2).map { HifzUnit(it.id, it.firstAyah, it.lastAyah, HifzState(since = 1)) }
        val record = HifzRecord(units = learned, started = true)

        fun after(request: HifzRequest) =
            hifzView(record.copy(tests = listOf(hifzTest(HifzTestKind.JUZ, request, emptyList(), 1, 20_000))), 20_000)
        assertEquals(2, after(ofSurah(2)).juzToTest)
        assertNull(after(juzRequest(2)).juzToTest)
    }

    @Test
    fun everyKindAsksWhatItSays() {
        val record = knowing(562..604)
        for (kind in HifzQuestionKind.entries - HifzQuestionKind.SIMILAR) {
            val questions = deck(record, HifzRequest(562, 604, listOf(kind), 5))
            assertTrue(questions.isNotEmpty(), "$kind")
            for (question in questions) {
                val asked = ayahAt(question.ayah)
                val answer = ayahAt(question.first)
                when (kind) {
                    HifzQuestionKind.PREVIOUS -> {
                        assertEquals(asked.ayah - 1, answer.ayah)
                    }

                    HifzQuestionKind.SURAHS -> {
                        assertEquals(1, answer.ayah)
                    }

                    HifzQuestionKind.JOIN -> {
                        assertEquals(MushafUnits.ofAyah(asked).page + 1, MushafUnits.ofAyah(answer).page)
                    }

                    HifzQuestionKind.ORDER -> {
                        assertEquals((question.first..question.last).toList(), question.options.sorted())
                        assertTrue(question.options != question.options.sorted())
                    }

                    HifzQuestionKind.PLACE -> {
                        assertEquals(4, question.options.distinct().size)
                        assertTrue(asked.surah in question.options)
                    }

                    else -> {
                        assertEquals(asked, answer)
                    }
                }
            }
        }
    }

    /** Marked otherwise, they are the same to a reader, and the surah of either is a right answer. */
    @Test
    fun theSurahOfAnAyahAnotherReadsLikeIsNotAsked() {
        val texts = List(TOTAL_AYAHS) { "آية$it بها كلمات تكفي لتعرف السورة" }.toMutableList()
        texts[ayahIndex(1, 1)] = "إن الأبرار لفي نعيم يوم الدين سَبِيلًا"
        for (ayah in 2..7) texts[ayahIndex(1, ayah)] = "قصيرة$ayah"
        val request = HifzRequest(1, 1, listOf(HifzQuestionKind.PLACE), 1)

        fun asked() = hifzDeck(knowing(1..1), request, texts, Random(3), null).map { it.ayah }
        assertEquals(listOf(0), asked())
        texts[ayahIndex(83, 22)] = "۞ إن الأبرار لفي نعيم يوم الدين سَبِيلٗا"
        assertEquals(emptyList(), asked())
    }

    @Test
    fun aMissedQuestionBringsTheUnitBackAndARightOneProvesNothing() {
        val record = knowing(1..3)
        val answers =
            deck(record, HifzRequest(2, 3, listOf(HifzQuestionKind.COMPLETE), 2)).mapIndexed { n, question ->
                HifzAnswer(question, if (n == 0) HifzStrength.LOST else HifzStrength.STRONG)
            }
        val request = HifzRequest(2, 3, listOf(HifzQuestionKind.COMPLETE), 2)
        val test = hifzTest(HifzTestKind.QUICK, request, answers, at = 9, today = 20_001)
        assertEquals(50, test.score)
        val units = record.after(HifzCommand.Test(test), 20_001).units
        val missed = MushafUnits.ofAyah(ayahAt(answers[0].question.ayah)).id
        val right = MushafUnits.ofAyah(ayahAt(answers[1].question.ayah)).id
        assertEquals(3, units.first { it.id == missed }.state.weak)
        assertEquals(HifzStrength.UNTESTED, units.first { it.id == right }.state.strength)
    }

    @Test
    fun anExamTakesMarksOff() {
        val question = HifzQuestion(HifzQuestionKind.CONTINUE, 0, 0, 0)
        val request = HifzRequest(1, 2, listOf(HifzQuestionKind.CONTINUE), 5)
        val answers =
            listOf(
                HifzAnswer(question, HifzStrength.STRONG),
                HifzAnswer(question, HifzStrength.FAIR, prompts = 1),
                HifzAnswer(question, HifzStrength.WEAK, prompts = 1, openings = 2),
                HifzAnswer(question, HifzStrength.STRONG),
                HifzAnswer(question, HifzStrength.LOST),
            )
        val test = hifzTest(HifzTestKind.EXAM, request, answers, 1, 1, HifzMarking())
        assertEquals(77, test.score)
        assertEquals(3, test.right)
    }

    @Test
    fun placementAsksMoreOnlyWhenFiveDoNotSettleIt() {
        assertNull(placement(4, 4))
        assertEquals(HifzStrength.STRONG, placement(5, 5))
        assertEquals(HifzStrength.WEAK, placement(2, 5))
        assertNull(placement(4, 5))
        assertEquals(HifzStrength.STRONG, placement(8, 10))
        assertEquals(HifzStrength.FAIR, placement(7, 10))
    }

    private fun ofSurah(surah: Int) =
        scopeRequest(HifzScope(surahs = listOf(surah)), listOf(HifzQuestionKind.CONTINUE, HifzQuestionKind.PREVIOUS), 5)
}
