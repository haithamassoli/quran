package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.SimilarTable
import kotlin.test.Test
import kotlin.test.assertEquals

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

        fun order(request: ComparisonRequest?) =
            data.cards(here, request).map {
                it.card.notes
                    .single()
                    .rule
            }
        assertEquals(listOf("الأول", "الثاني"), order(null))
        assertEquals(listOf("الثاني", "الأول"), order(ComparisonRequest(1, here, WordRef(here, 4))))
        assertEquals(listOf("الثاني", "الأول"), order(ComparisonRequest(1, here, card = table.of(here).last())))
    }
}
