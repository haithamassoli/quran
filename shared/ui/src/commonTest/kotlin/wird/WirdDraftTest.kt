package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaPlan
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdTemplate
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.offers
import kotlin.test.Test
import kotlin.test.assertEquals

/** A Sunday: 2026-12-20. */
private const val TODAY = 20_807

class WirdDraftTest {
    private fun shown(record: WirdRecord = WirdRecord()) = WirdShown(record, TODAY, hifz = null)

    @Test
    fun aTemplateLeftAsItIsSavesWhatItOffers() {
        val now = shown()
        for (offer in now.record.offers(TODAY)) {
            val saved = draftOf(now, null, offer.template).command(now)
            assertEquals(
                now.record.after(offer.command, TODAY),
                now.record.after(saved, TODAY),
                offer.template.name,
            )
        }
    }

    /** «تخصيص» keeps the page chosen in the preview, and a khatma under way its own. */
    @Test
    fun aNewKhatmaBeginsOnThePageChosen() {
        val now = shown()
        val saved = draftOf(now, null, WirdTemplate.MONTH, at = 50).command(now)
        val offer = now.record.offers(TODAY).first { it.template == WirdTemplate.MONTH }
        assertEquals((offer.command as WirdCommand.Khatma).copy(at = 50), saved)
        assertEquals(
            50,
            now.record
                .after(saved, TODAY)
                .khatma
                ?.next,
        )
    }

    /** Another device began one while «تخصيص» was open: saving must not take it back to the page of the preview. */
    @Test
    fun aKhatmaBegunElsewhereKeepsItsPage() {
        val draft = draftOf(shown(), null, WirdTemplate.MONTH, at = 50)
        val record =
            WirdRecord().after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), TODAY, at = 100), TODAY)
        assertEquals(100, draft.khatma.page(record.khatma))
        assertEquals(100, record.after(draft.command(shown(record)), TODAY).khatma?.next)
        val said = draft.copy(khatma = draft.khatma.copy(at = 120))
        assertEquals(120, record.after(said.command(shown(record)), TODAY).khatma?.next)
    }

    @Test
    fun lookingAtAnotherPartOfTheMushafDoesNotMoveTheKhatma() {
        val record =
            WirdRecord()
                .after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), TODAY, at = 100), TODAY)
        val now = shown(record)
        val draft = draftOf(now, WirdOne(WirdKind.KHATMA), null)
        val back = draft.copy(khatma = draft.khatma.over(KhatmaScope.JUZ, 30).over(KhatmaScope.WHOLE))
        assertEquals(100, back.khatma.page(record.khatma))
        assertEquals(record, record.after(back.command(now), TODAY))
    }

    @Test
    fun aSurahTheReaderHasIsShownOnItsOwnDays() {
        val now = shown(WirdRecord().after(WirdCommand.Surah(67, (0..6).toSet()), TODAY))
        val chosen = draftOf(now, null, WirdTemplate.KAHF).surah.of(67, now)
        assertEquals((0..6).toSet(), chosen.weekdays)
    }

    @Test
    fun ramadanIsWaitedForByANewKhatmaAloneWhicheverIsChosenFirst() {
        val now = shown(WirdRecord().after(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), TODAY), TODAY))
        val khatma = draftOf(now, WirdOne(WirdKind.KHATMA), null).khatma.copy(dated = true, ramadan = true)
        assertEquals(false, khatma.waits(now))
        assertEquals(true, khatma.startOf(KhatmaScope.JUZ).waits(now))
        assertEquals(false, khatma.startOf(KhatmaScope.JUZ).startOf(KhatmaScope.WHOLE).waits(now))
    }

    @Test
    fun surahsThatShareAPageAreAllNamed() {
        val draft = draftOf(shown(), null, WirdTemplate.MONTH).khatma.over(KhatmaScope.SURAH, 113)
        assertEquals(112 to 114, draft.over(draft.first..draft.last).run { from to to })
    }

    @Test
    fun aPartOfTheMushafIsFoundAgainAsItWasChosen() {
        val now = shown()
        val draft = draftOf(now, null, WirdTemplate.MONTH)
        for (scope in listOf(KhatmaScope.JUZ to 2..3, KhatmaScope.SURAH to 2..4)) {
            val khatma = draft.khatma.over(scope.first, scope.second.first, scope.second.last)
            val saved = shown(now.record.after(draft.copy(khatma = khatma).command(now), TODAY))
            val again = draftOf(saved, WirdOne(WirdKind.KHATMA), null).khatma
            assertEquals(khatma.run { listOf(from, to, first, last) }, again.run { listOf(from, to, first, last) })
            assertEquals(scope.first, again.scope)
        }
    }

    /** The record keeps quarters alone, so the unit is found again; a khatma saved as it was found stays as it is. */
    @Test
    fun aKhatmaInQuartersOpensInItsLargestUnitAndSavesTheSame() {
        val portions =
            mapOf(
                3 to KhatmaPortion(KhatmaUnit.QUARTERS, 3),
                12 to KhatmaPortion(KhatmaUnit.AHZAB, 3),
                16 to KhatmaPortion(KhatmaUnit.AJZA, 2),
            )
        for ((quarters, portion) in portions) {
            val record = WirdRecord().after(WirdCommand.Khatma(WirdKhatmaPlan(quarters = quarters), TODAY), TODAY)
            val draft = draftOf(shown(record), WirdOne(WirdKind.KHATMA), null)
            assertEquals(portion, draft.khatma.asked)
            assertEquals(record, record.after(draft.command(shown(record)), TODAY))
        }
    }

    @Test
    fun anotherUnitAsksForAboutAsMuchAndSavesIt() {
        val now = shown()
        val draft = draftOf(now, null, WirdTemplate.MONTH).run { copy(khatma = khatma.copy(dated = false)) }
        val counts = mapOf(KhatmaUnit.QUARTERS to 8, KhatmaUnit.AHZAB to 2, KhatmaUnit.AJZA to 1)
        for ((unit, count) in counts) {
            val khatma = draft.khatma.countedIn(unit)
            assertEquals(KhatmaPortion(unit, count), khatma.asked)
            assertEquals(8, khatma.plan.quarters, unit.name)
            assertEquals(20, khatma.countedIn(KhatmaUnit.PAGES).plan.rate, unit.name)
            assertEquals(null, khatma.countedIn(KhatmaUnit.PAGES).plan.quarters)
            // By a day, the amount is worked out from it.
            assertEquals(null, khatma.copy(dated = true).plan.quarters)
        }
    }

    @Test
    fun noPortionIsLongerThanThePartOfTheMushafAndTheChoiceComesBackWithTheWhole() {
        val two = KhatmaPortion(KhatmaUnit.AJZA, 2)
        val khatma = draftOf(shown(), null, WirdTemplate.MONTH).khatma.copy(dated = false, portion = two)
        for (juz in 1..30) {
            val one = khatma.over(KhatmaScope.JUZ, juz)
            assertEquals(KhatmaPortion(KhatmaUnit.AJZA, 1), one.asked, "$juz")
            assertEquals(8, one.most(KhatmaUnit.QUARTERS), "$juz")
        }
        // «الملك» is shorter than a hizb.
        val mulk = khatma.over(KhatmaScope.SURAH, 67)
        assertEquals(KhatmaPortion(KhatmaUnit.PAGES, mulk.last - mulk.first + 1), mulk.asked)
        assertEquals(false, KhatmaUnit.AHZAB in mulk.units)
        assertEquals(two, mulk.over(KhatmaScope.WHOLE).asked)
    }
}
