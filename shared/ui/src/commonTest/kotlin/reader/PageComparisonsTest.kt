package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzUnit
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.memorized
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.SimilarTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the sheet of the similar passages puts before the reader, and in which order. */
class PageComparisonsTest {
    private val here = AyahKey(2, 58)
    private val rows =
        listOf(
            here to "أول ثاني ثالث رابع",
            AyahKey(7, 161) to "أول ثاني ثالث خامس",
            AyahKey(3, 1) to "أول ثاني ثالث سادس",
        ).map { (key, text) -> SearchableAyah(key, 1, text, text) }
    private val table =
        SimilarTable(
            """
            1	2:58:1-2/2,7:161:1-2/2	الأول
            2	2:58:3-4/4,20:5:3-4/4,20:6:3-4/4	الثاني
            """.trimIndent(),
        )

    @Test
    fun theWordingSuggestsOnlyWhatTheScholarsDidNotMention() {
        fun suggested(table: SimilarTable?) =
            PageComparisons(rows, setOf(here), table)
                .groups
                .getValue(here)
                .suggestions
                .map { it.second.key }
        assertEquals(listOf(AyahKey(7, 161), AyahKey(3, 1)), suggested(null))
        assertEquals(listOf(AyahKey(3, 1)), suggested(table))
    }

    @Test
    fun theCardAskedForComesFirst() {
        val data = PageComparisons(rows, setOf(here), table)

        fun order(request: ComparisonRequest) =
            data.cards(here, request).map {
                it.card.notes
                    .single()
                    .rule
            }
        assertEquals(listOf("الأول", "الثاني"), order(ComparisonRequest(1, here)))
        assertEquals(listOf("الثاني", "الأول"), order(ComparisonRequest(1, here, WordRef(here, 4))))
        assertEquals(listOf("الثاني", "الأول"), order(ComparisonRequest(1, here, card = table.of(here).last())))
    }

    @Test
    fun whatIsMemorizedStandsBeforeTheOtherPlaces() {
        val texts = rows + SearchableAyah(AyahKey(20, 6), 1, TEXT, TEXT) + SearchableAyah(AyahKey(20, 5), 1, TEXT, TEXT)
        val cards = PageComparisons(texts, setOf(here), table).cards(here, ComparisonRequest(1, here))
        val unit = MushafUnits.ofAyah(AyahKey(20, 6))

        val none = cards.divided(here, HifzRecord().memorized)
        assertEquals(listOf(0, 2), listOf(none.mine.size, none.elsewhere.size))

        val divided = cards.divided(here, HifzRecord(units = listOf(HifzUnit(unit.id, 6, 6)), started = true).memorized)
        val mine = divided.mine.single()
        assertEquals(listOf(here, AyahKey(20, 6), AyahKey(20, 5)), mine.excerpts.map { it.place.ayah })
        assertEquals(2, mine.first)
        assertEquals(1, divided.places)
        assertEquals(
            "الأول",
            divided.elsewhere
                .single()
                .card.notes
                .single()
                .rule,
        )
    }

    /** What the reader touched is not left behind «مواضع أخرى», unless a memorized place answers for it. */
    @Test
    fun theFoldOpensForWhatWasAskedFor() {
        val data = PageComparisons(rows, setOf(here), table)
        val memorized =
            HifzRecord(units = listOf(HifzUnit(MushafUnits.ofAyah(AyahKey(20, 6)).id, 6, 6)), started = true)

        fun hides(request: ComparisonRequest) =
            data.cards(here, request).divided(here, memorized.memorized).hides(here, request)
        assertFalse(hides(ComparisonRequest(1, here)))
        assertTrue(hides(ComparisonRequest(1, here, card = table.of(here).last { it.placeOf(AyahKey(20, 6)) == null })))
        // The first two words are of the card that is folded, the others of the memorized one.
        val folded = (1..4).filter { hides(ComparisonRequest(1, here, WordRef(here, it))) }
        assertEquals(listOf(1, 2), folded)
    }

    private companion object {
        const val TEXT = "أول ثاني ثالث رابع"
    }
}
