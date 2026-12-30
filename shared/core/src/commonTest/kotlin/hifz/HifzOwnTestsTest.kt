package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The tests a reader puts together, and those the record suggests. */
class HifzOwnTestsTest {
    private val texts = List(TOTAL_AYAHS) { "آية رقم $it من الآيات الكثيرة" }
    private val go = listOf(HifzQuestionKind.CONTINUE)

    private fun knowing(
        pages: IntRange,
        strength: HifzStrength = HifzStrength.UNTESTED,
    ) = HifzRecord().after(
        HifzCommand.Begin(HifzPlan(), pages.flatMap(MushafUnits::ofPage).map { HifzKnown(it.id, strength) }),
        TODAY,
    )

    private fun HifzRecord.suggested(
        kind: HifzSuggestionKind,
        day: Int = TODAY,
    ) = hifzSuggestions(this, day).find { it.kind == kind }

    private fun HifzRecord.recited(
        page: Int,
        grade: HifzStrength,
        day: Int,
        ayahs: List<Int> = emptyList(),
    ) = after(
        HifzCommand.Recite(
            MushafUnits.ofPage(page).map { HifzRecitation(it.id, day * 1000L, grade, ayahs.size, ayahs) },
        ),
        day,
    )

    @Test
    fun partsAreAskedAboutTogetherAndNothingBetweenThem() {
        val scope = HifzScope(juzs = listOf(30), surahs = listOf(36), pages = listOf(HifzPages(3, 12)))
        val questions = hifzDeck(knowing(1..604), scopeRequest(scope, go, 30), texts, Random(1))
        val surahs = questions.map { ayahAt(it.ayah).surah }.toSet()
        assertTrue(surahs.all { it in setOf(2, 36) || it >= 78 }, "$surahs")
        assertTrue(36 in surahs && surahs.any { it >= 78 } && 2 in surahs, "$surahs")
        // The answer to the last ayah of a part does not run into what was not chosen.
        assertTrue(questions.all { ayahAt(it.last).surah in surahs })
    }

    /** Asked for by its pages a stranger's juz is a test of reading; chosen from what they know it is a mistake. */
    @Test
    fun partsThatAreNotMemorizedAskNothing() {
        val scope = HifzScope(juzs = listOf(1))
        assertEquals(emptyList(), hifzDeck(knowing(582..604), scopeRequest(scope, go, 5), texts, Random(1)))
    }

    @Test
    fun aTestWithoutANumberOfQuestionsGoesOnWithOtherAyahsBeforeItRepeatsAny() {
        val record = knowing(600..604)
        val request = scopeRequest(HifzScope(), go, 5).copy(endless = true)
        val known = record.units.sumOf { it.to - it.from + 1 }
        var asked = emptyList<HifzQuestion>()
        while (asked.size < known) asked = asked + hifzDeck(record, request, texts, Random(asked.size), before = asked)
        assertEquals(known, asked.map { it.ayah }.distinct().size)
        assertTrue(asked.take(20).map { it.ayah } != asked.take(20).map { it.ayah }.sorted())
        val again = hifzDeck(record, request, texts, Random(9), before = asked)
        assertTrue(again.isNotEmpty() && asked.last().ayah !in again.map { it.ayah })
    }

    /** A similar question shows one ayah and asks for another: neither comes back while there are pairs unasked. */
    @Test
    fun similarAyahsTakeTurnsToo() {
        val request = scopeRequest(HifzScope(), listOf(HifzQuestionKind.SIMILAR), 5).copy(endless = true)
        val record = knowing(600..604)
        // Only the ayahs of these pages are alike: with the whole Quran alike each is compared with 6236 others, which
        // took JavaScript seconds, and on a busy machine longer than Mocha waits.
        val known = MushafUnits.ofPage(600).first().let { ayahIndex(it.surah, it.firstAyah) }
        val alike =
            List(TOTAL_AYAHS) {
                if (it < known) "آية$it" else "وقال الذين كفروا للذين آمنوا في السوق رقم ${it / 2} ${"أب"[it % 2]}"
            }
        for (seed in 1..20) {
            val first = hifzDeck(record, request, alike, Random(seed))
            val second = hifzDeck(record, request, alike, Random(-seed), before = first)
            val asked = first.flatMap { listOf(it.ayah, it.first) }.toSet()
            assertTrue(second.isNotEmpty() && second.none { it.first in asked }, "$first $second")
        }
    }

    /** One ayah in hundreds ends a surah whose next one is known: chance must not decide whether it is found. */
    @Test
    fun theOnlyPlaceThatFitsIsFound() {
        val request = scopeRequest(HifzScope(surahs = listOf(2, 3)), listOf(HifzQuestionKind.SURAHS), 5)
        val record = knowing(1..76)
        for (seed in 1..20) {
            val questions = hifzDeck(record, request, texts, Random(seed))
            assertEquals(listOf(ayahIndex(2, 286)), questions.map { it.ayah })
        }
    }

    @Test
    fun aSavedTestIsKeptChangedAndTakenAway() {
        val test = HifzSavedTest(7, "الفجر", scopeRequest(HifzScope(juzs = listOf(30)), go, 5))
        val kept = knowing(582..604).after(HifzCommand.Save(test), TODAY)
        val changed = kept.after(HifzCommand.Save(test.copy(name = "العصر", at = 9)), TODAY)
        assertEquals(listOf("العصر"), changed.saved.map { it.name })
        // Setting the plan up again is no reason to lose it, and neither is storing it.
        val again = changed.after(HifzCommand.Begin(HifzPlan(), emptyList()), TODAY)
        assertEquals(changed.saved, decodeHifz(encodeHifz(again))?.saved)
        assertEquals(emptyList(), changed.after(HifzCommand.Unsave(7), TODAY).saved)
    }

    /** A test of two parts lies between pages it never asked about: it is no test of the ajza' in the middle. */
    @Test
    fun aTestOfPartsIsNoneOfWhatLiesBetweenThem() {
        val learned = MushafUnits.ofJuz(2).map { HifzUnit(it.id, it.firstAyah, it.lastAyah, HifzState(since = 1)) }
        val scope = HifzScope(juzs = listOf(1, 30))
        val test = hifzTest(HifzTestKind.EXAM, scopeRequest(scope, go, 5), emptyList(), 1, TODAY)
        val record = HifzRecord(units = learned, started = true, tests = listOf(test))
        assertEquals(2, hifzView(record, TODAY).juzToTest)
        // Chosen itself it is tested, whichever way it was chosen; everything is no juz.
        for ((parts, left) in listOf(
            HifzScope(juzs = listOf(2)) to null,
            HifzScope(pages = listOf(HifzPages(20, 45))) to null,
            HifzScope() to 2,
        )) {
            val exam = hifzTest(HifzTestKind.EXAM, scopeRequest(parts, go, 5), emptyList(), 1, TODAY)
            assertEquals(left, hifzView(record.copy(tests = listOf(exam)), TODAY).juzToTest, "$parts")
        }
    }

    @Test
    fun aTestIsSetBesideTheLastThatAskedTheSame() {
        fun test(
            at: Long,
            asked: Int,
            juz: Int = 30,
            kinds: List<HifzQuestionKind> = go,
            minutes: Int = 10,
            name: String = "الفجر",
        ) = hifzTest(
            HifzTestKind.PRACTICE,
            scopeRequest(HifzScope(juzs = listOf(juz)), kinds, 5).copy(minutes = minutes),
            emptyList(),
            at,
            TODAY,
            name = name,
        ).copy(asked = asked)
        // A clock leaves time for more questions on one day than on another.
        assertEquals(1, listOf(test(1, 9)).previous(test(2, 12))?.at)
        assertNull(listOf(test(1, 2)).previous(test(2, 12)))
        assertNull(listOf(test(1, 9, juz = 29)).previous(test(2, 9)))
        assertNull(listOf(test(1, 9, kinds = listOf(HifzQuestionKind.ORDER))).previous(test(2, 9)))
        assertNull(listOf(test(1, 9, minutes = 0)).previous(test(2, 12, minutes = 0)))
        val placed = test(1, 10, minutes = 0).copy(kind = HifzTestKind.PLACEMENT)
        assertNull(listOf(placed).previous(placed.copy(at = 2)))
        // Another name makes it no other test.
        assertEquals(1, listOf(test(1, 9)).previous(test(2, 9, name = "العصر"))?.at)
    }

    @Test
    fun partsAreTheSameInWhicheverOrderTheyWereChosen() {
        fun test(
            at: Long,
            vararg pages: HifzPages,
        ) = hifzTest(
            HifzTestKind.PRACTICE,
            scopeRequest(HifzScope(pages = pages.toList()), go, 5),
            emptyList(),
            at,
            TODAY,
        )
        val first = test(1, HifzPages(3, 5), HifzPages(10, 12))
        assertEquals(1, listOf(first).previous(test(2, HifzPages(11, 12), HifzPages(3, 5), HifzPages(10, 11)))?.at)
    }

    /** The first versions kept an exam by its pages, and wrote no kinds. */
    @Test
    fun anExamIsSetBesideOneOfAnEarlierVersion() {
        val old = HifzTest(1, TODAY, HifzTestKind.EXAM, 582, 604, asked = 0, right = 0, score = 80)
        val now = hifzTest(HifzTestKind.EXAM, scopeRequest(HifzScope(juzs = listOf(30)), go, 5), emptyList(), 2, TODAY)
        assertEquals(old, listOf(old).previous(now))
    }

    @Test
    fun aLongTestWithoutAMistakeIsAHundred() {
        val request = scopeRequest(HifzScope(), go, 5).copy(endless = true)
        val question = HifzQuestion(HifzQuestionKind.CONTINUE, 0, 0, 0)

        fun score(
            grades: List<HifzStrength>,
            marking: HifzMarking? = null,
        ) = hifzTest(HifzTestKind.PRACTICE, request, grades.map { HifzAnswer(question, it) }, 1, TODAY, marking).score
        for (asked in listOf(3, 150, 501)) {
            assertEquals(100, score(List(asked) { HifzStrength.STRONG }))
            assertEquals(100, score(List(asked) { HifzStrength.STRONG }, HifzMarking()))
            assertEquals(50, score(List(asked) { HifzStrength.FAIR }))
        }
    }

    @Test
    fun eachReaderIsOfferedWhatTheirRecordCallsFor() {
        assertEquals(emptyList(), hifzSuggestions(HifzRecord(started = true), TODAY))
        assertNotNull(knowing(582..604).suggested(HifzSuggestionKind.UNTESTED))
        val record =
            knowing(582..604)
                .recited(590, HifzStrength.STRONG, TODAY - 40)
                .recited(591, HifzStrength.STRONG, TODAY - 2)
                .recited(592, HifzStrength.LOST, TODAY - 1)
        val pages = { kind: HifzSuggestionKind ->
            record
                .suggested(kind)
                ?.request
                ?.scope
                ?.units
                ?.map { MushafUnits.all[it].page }
                ?.distinct()
        }
        assertEquals(listOf(590), pages(HifzSuggestionKind.IDLE))
        assertEquals(40, record.suggested(HifzSuggestionKind.IDLE)?.count)
        assertEquals(listOf(592), pages(HifzSuggestionKind.WEAK))
        // Nobody is sent to what they do not know, whatever is suggested.
        val known = record.units.mapTo(mutableSetOf()) { it.id }
        val offered = hifzSuggestions(record, TODAY)
        assertTrue(
            offered.all { suggestion ->
                suggestion.request.scope
                    ?.units
                    .orEmpty()
                    .all { it in known }
            },
        )
        assertEquals(offered, hifzSuggestions(record, TODAY))
    }

    @Test
    fun aSlipIsAskedAgainUntilItIsRight() {
        val record = knowing(562..562).recited(562, HifzStrength.WEAK, TODAY, listOf(5, 9))
        val slips = assertNotNull(record.suggested(HifzSuggestionKind.SLIPS))
        val questions = hifzDeck(record, slips.request, texts, Random(1))
        assertEquals(setOf(ayahIndex(67, 5), ayahIndex(67, 9)), questions.map { it.ayah }.toSet())

        val answers =
            questions.map {
                HifzAnswer(it, if (it.ayah == ayahIndex(67, 5)) HifzStrength.STRONG else HifzStrength.WEAK)
            }
        val test = hifzTest(HifzTestKind.PRACTICE, slips.request, answers, TODAY * 1000L + 1, TODAY)
        val after = record.after(HifzCommand.Test(test), TODAY)
        assertEquals(listOf(HifzPlace(67, 9, 9)), after.suggested(HifzSuggestionKind.SLIPS)?.places)
    }

    /** «وَالضُّحَىٰ» has no rest to say: what comes after it is asked. */
    @Test
    fun aSlipInAnAyahOfOneWordIsAskedToo() {
        val duha = ayahIndex(93, 1)
        val record = knowing(596..596).recited(596, HifzStrength.WEAK, TODAY, listOf(1))
        val short = texts.mapIndexed { index, text -> if (index == duha) "والضحى" else text }
        val slips = assertNotNull(record.suggested(HifzSuggestionKind.SLIPS))
        val question = hifzDeck(record, slips.request, short, Random(1)).single { it.ayah == duha }
        assertTrue(question.last > duha)
    }

    @Test
    fun wordsThatWereToldLowerAnAnswerAndNeverRaiseIt() {
        assertEquals(HifzStrength.FAIR, hintedGrade(HifzStrength.STRONG, 1))
        assertEquals(HifzStrength.WEAK, hintedGrade(HifzStrength.STRONG, 2))
        assertEquals(HifzStrength.LOST, hintedGrade(HifzStrength.LOST, 1))
    }

    private companion object {
        const val TODAY = 20_000
    }
}
