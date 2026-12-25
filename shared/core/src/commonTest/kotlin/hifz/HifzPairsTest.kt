package com.haithamassoli.aywabayan.core.hifz

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.practice.SimilarSlip
import com.haithamassoli.aywabayan.core.search.SimilarTable
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TODAY = 20_000
private val baqarah = AyahKey(2, 58)
private val araf = AyahKey(7, 161)
private val yusuf = AyahKey(12, 109)
private val PAIR = pairId(baqarah, araf)

class HifzPairsTest {
    private val table =
        SimilarTable(
            """
            1	2:58:1-4/2,7:161:1-4/2	ضابط
            2	2:58:5-6/5,7:161:5-6/5,12:109:1-2/1
            """.trimIndent(),
        )
    private val quran =
        List(TOTAL_AYAHS) { "آية$it" }.toMutableList().also {
            it[ayahIndex(2, 58)] = "وإذ قلنا ادخلوا هذه فكلوا منها"
            it[ayahIndex(7, 161)] = "وإذ قيل اسكنوا هذه وكلوا منها"
            it[ayahIndex(12, 109)] = "أفلم يسيروا"
        }

    private fun knowing(vararg surahs: Int) =
        HifzRecord().after(
            HifzCommand.Begin(HifzPlan(), MushafUnits.all.filter { it.surah in surahs }.map { HifzKnown(it.id) }),
            TODAY,
        )

    private fun HifzRecord.said(
        mixed: Boolean,
        day: Int,
        at: Long = day * 100L,
    ) = after(HifzCommand.Pairs(at, listOf(HifzPairResult(PAIR, mixed))), day)

    @Test
    fun aMixedPairComesBackAtWideningGapsAndThenRests() {
        var record = knowing(2, 7).said(mixed = true, TODAY)
        val asked =
            (TODAY..TODAY + 60).filter { day ->
                (PAIR in record.duePairs(day)).also { if (it) record = record.said(mixed = false, day) }
            }
        assertEquals(listOf(1, 4, 11, 25), asked.map { it - TODAY })
        assertEquals(listOf(PAIR), record.said(mixed = true, TODAY + 90).duePairs(TODAY + 91))
    }

    @Test
    fun tellingThemApartBeforeItsDayMovesNothing() {
        val mixed = knowing(2, 7).said(mixed = true, TODAY)
        val again = mixed.said(mixed = false, TODAY, at = 7)
        assertEquals(
            mixed.duePairs(TODAY + 1),
            again.said(mixed = false, TODAY, at = TODAY * 100L + 1).duePairs(TODAY + 1),
        )
    }

    /** «ليس خطأ» sends the take again without the slip, perhaps a day later. */
    @Test
    fun aTakeSentAgainCorrectsWhatItSaid() {
        val before = knowing(2, 7).said(mixed = true, TODAY).said(mixed = false, TODAY + 1)
        val slipped = before.said(mixed = true, TODAY + 2, at = 5_000_000)
        assertEquals(listOf(PAIR), slipped.duePairs(TODAY + 3))
        val taken = slipped.after(HifzCommand.Pairs(5_000_000, emptyList()), TODAY + 3)
        assertEquals(before.pairs.single().copy(before = null), taken.pairs.single())
        assertTrue(
            knowing(2, 7)
                .said(true, TODAY, at = 9)
                .after(HifzCommand.Pairs(9, emptyList()), TODAY)
                .pairs
                .isEmpty(),
        )
        assertEquals(slipped.pairs, slipped.said(mixed = true, TODAY + 5, at = 5_000_000).pairs)
    }

    @Test
    fun aDayAsksAboutAFewAndAWeekAwayAddsNothing() {
        val ids = (1..9).map { pairId(AyahKey(2, it), AyahKey(7, it)) }
        val results = ids.map { HifzPairResult(it, mixed = true) }
        val record = knowing(2, 7).after(HifzCommand.Pairs(1, results), TODAY)
        val due = record.duePairs(TODAY + 8)
        assertEquals(PAIRS_A_DAY, due.size)
        val told = record.after(HifzCommand.Pairs(2, due.map { HifzPairResult(it, mixed = false) }), TODAY + 8)
        assertTrue(told.duePairs(TODAY + 8).isEmpty())
        assertEquals(PAIRS_A_DAY, told.duePairs(TODAY + 9).size)
        // Mixed again they are looked at all the same, however often the reader goes over them that day.
        val mixedAgain = HifzCommand.Pairs(2, due.map { HifzPairResult(it, mixed = true) })
        val again = HifzCommand.Pairs(3, due.map { HifzPairResult(it, mixed = false) })
        val mixed = record.after(mixedAgain, TODAY + 8)
        assertTrue(mixed.duePairs(TODAY + 8).isEmpty())
        assertTrue(mixed.after(again, TODAY + 8).duePairs(TODAY + 8).isEmpty())
    }

    /** A comparison saved to review is one of them, once something of it is memorized; told apart, it goes on. */
    @Test
    fun savedComparisonsAreAskedAboutToo() {
        assertEquals(listOf(PAIR), knowing(2).duePairs(TODAY, setOf(PAIR)))
        assertTrue(knowing(3).duePairs(TODAY, setOf(PAIR)).isEmpty())
        val told =
            knowing(
                2,
            ).after(HifzCommand.Pairs(1, listOf(HifzPairResult(PAIR, mixed = false, kept = true))), TODAY)
        assertTrue(told.duePairs(TODAY, setOf(PAIR)).isEmpty())
        assertEquals(listOf(PAIR), told.duePairs(TODAY + 3, setOf(PAIR)))
        assertTrue(told.duePairs(TODAY + 3).isEmpty(), "no longer saved, it rests")
    }

    /** The one question that found a pair known says nothing of a comparison the reader saves later. */
    @Test
    fun aPairFoundKnownIsAskedAboutOnceItsComparisonIsSaved() {
        val known = knowing(2, 7).said(mixed = false, TODAY)
        assertTrue(known.duePairs(TODAY + 1).isEmpty())
        assertEquals(listOf(PAIR), known.duePairs(TODAY + 1, setOf(PAIR)))
        val told = HifzCommand.Pairs(1 + TODAY * 100L, listOf(HifzPairResult(PAIR, mixed = false, kept = true)))
        val after = known.after(told, TODAY + 1)
        assertTrue(after.duePairs(TODAY + 1, setOf(PAIR)).isEmpty())
        assertEquals(listOf(PAIR), after.duePairs(TODAY + 4, setOf(PAIR)))
    }

    @Test
    fun thePairsSurviveANewStartAndAFileWithDamage() {
        val record = knowing(2, 7).said(mixed = true, TODAY)
        val again = record.after(HifzCommand.Begin(HifzPlan(), emptyList()), TODAY)
        assertEquals(record.pairs, decodeHifz(encodeHifz(again))?.pairs)
        val damaged = record.copy(pairs = record.pairs + HifzPair("7:161|2:58") + HifzPair("2:900|3:1") + HifzPair("x"))
        assertEquals(record.pairs, damaged.repaired().pairs)
        val past = record.copy(pairs = record.pairs.map { it.copy(before = HifzPair(PAIR, step = 9)) })
        assertEquals(
            PAIR_STEPS,
            past
                .repaired()
                .pairs
                .single()
                .before
                ?.step,
        )
    }

    @Test
    fun aSlipWithoutASecondPlaceCountsWhenItCanOnlyBeOne() {
        val (pair, three) = table.of(baqarah)

        fun ids(
            slip: SimilarSlip,
            vararg surahs: Int,
        ) = slipPairs(listOf(slip), knowing(*surahs).memorized).map { it.id }
        assertEquals(listOf(PAIR), ids(SimilarSlip(baqarah, araf, three), 2))
        assertEquals(listOf(PAIR), ids(SimilarSlip(baqarah, null, pair), 2))
        assertEquals(listOf(PAIR), ids(SimilarSlip(baqarah, null, three), 2, 7))
        assertTrue(ids(SimilarSlip(baqarah, null, three), 2, 7, 12).isEmpty(), "it could be either")
        assertTrue(ids(SimilarSlip(baqarah, araf, three), 3).isEmpty(), "nothing of it is memorized")
    }

    @Test
    fun aSimilarQuestionIsBetweenMemorizedAyahs() {
        val page = MushafUnits.ofAyah(baqarah).page
        val request = HifzRequest(page, page, listOf(HifzQuestionKind.SIMILAR), 1)

        fun deck(record: HifzRecord) = hifzDeck(record, request, quran, Random(3), table)
        assertTrue(deck(knowing(2)).isEmpty())
        assertEquals(ayahIndex(7, 161), deck(knowing(2, 7)).single().ayah)
        // The one mixed is asked about before the one the table puts first.
        val other = HifzCommand.Pairs(1, listOf(HifzPairResult(pairId(baqarah, yusuf), mixed = true)))
        assertEquals(ayahIndex(12, 109), deck(knowing(2, 7, 12).after(other, TODAY)).single().ayah)
        // One only saved to compare was never mixed, and goes before nothing.
        val saved = HifzPairResult(pairId(baqarah, yusuf), mixed = false, kept = true)
        val told = knowing(2, 7, 12).after(HifzCommand.Pairs(1, listOf(saved)), TODAY)
        assertEquals(ayahIndex(7, 161), deck(told).single().ayah)
    }

    @Test
    fun aTestOfPairsAsksOneQuestionAboutEach() {
        val request = HifzRequest(1, 604, listOf(HifzQuestionKind.SIMILAR), 1, pairs = listOf(PAIR, "x"))
        val question = hifzDeck(knowing(7), request, quran, Random(3), table).single()
        assertEquals(ayahIndex(7, 161), question.first, "the memorized one is asked for")
        assertEquals(ayahIndex(2, 58), question.ayah)
        val answers = listOf(HifzAnswer(question, HifzStrength.WEAK))
        assertEquals(listOf(HifzPairResult(PAIR, mixed = true)), answeredPairs(answers))
    }

    @Test
    fun theListHasWhatIsMemorizedTwiceBySurah() {
        val record = knowing(2, 7).said(mixed = true, TODAY)
        val similar = hifzSimilar(record, table, quran, TODAY)
        assertEquals(listOf(2, 7), similar.surahs.map { it.surah })
        assertEquals(
            listOf("وإذ قلنا ادخلوا هذه", "فكلوا منها"),
            similar.surahs[0]
                .places
                .map {
                    it.phrase
                }.sorted()
                .reversed(),
        )
        assertTrue(similar.surahs.flatMap { it.places }.all { it.state == HifzPairState.MIXING && it.others.size == 1 })
        assertEquals(1, similar.mixing.single().days)
        assertTrue(hifzSimilar(knowing(2), table, quran, TODAY).surahs.isEmpty())
    }

    @Test
    fun theSamePassageStandsInTheListOnce() {
        val twice =
            SimilarTable(
                """
                1	2:58:1-2/2,7:161:1-2/2
                2	2:58:1-2/2,7:161:1-2/2,12:109:1-2/1
                """.trimIndent(),
            )
        val places = hifzSimilar(knowing(2, 7), twice, quran, TODAY).surahs.map { it.places.size }
        assertEquals(listOf(1, 1), places)
    }

    @Test
    fun whatRecitationsAloneLeftInARecordIsNotMemorized() {
        val guessed = knowing(2, 7).copy(started = false)
        assertTrue(guessed.memorized.isEmpty)
        assertTrue(hifzSimilar(guessed, table, quran, TODAY).surahs.isEmpty())
    }

    @Test
    fun aTestOfASurahBeginsWithWhatIsMixed() {
        val mixed = HifzCommand.Pairs(1, listOf(HifzPairResult(pairId(baqarah, yusuf), mixed = true)))
        val similar = hifzSimilar(knowing(2, 7, 12).after(mixed, TODAY), table, quran, TODAY)
        for (seed in 1..5) {
            val pairs = similar.pairsToAsk(2, 5, Random(seed))
            assertEquals(pairId(baqarah, yusuf), pairs.first())
            assertEquals(pairs.distinct(), pairs)
            assertTrue(PAIR in pairs)
        }
        assertEquals(1, similar.pairsToAsk(2, 1).size)
        assertTrue(similar.pairsToAsk(3, 5).isEmpty())
    }

    @Test
    fun aLessonTellsWhatItResembles() {
        val unit = MushafUnits.ofAyah(araf)
        val item = HifzItem(unit.id, unit.firstAyah, unit.lastAyah, HifzPart.NEW, HifzReason.LESSON)
        assertEquals(listOf(LessonTwin(araf, listOf(baqarah))), lessonTwins(knowing(2), table, listOf(item)))
        assertTrue(lessonTwins(knowing(3), table, listOf(item)).isEmpty())
    }
}
