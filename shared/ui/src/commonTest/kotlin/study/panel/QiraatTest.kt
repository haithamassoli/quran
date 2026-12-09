package io.github.haithamassoli44.quran.ui.study.panel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class QiraatTest {
    @Test
    fun splitsSectionsAndReaders() {
        val sections =
            parseQiraat(
                "لا خلاف بين القراء في هذا الموضع\r\n---{عند الوصل}---\n" +
                    "@السوسي عن أبي عمرو/قرأ بالإدغام الكبير.@باقي الرواة/قرؤوا بالإظهار.",
            )

        assertEquals(
            listOf(
                QiraatSection(null, listOf(QiraatEntry(null, "لا خلاف بين القراء في هذا الموضع"))),
                QiraatSection(
                    "عند الوصل",
                    listOf(
                        QiraatEntry("السوسي عن أبي عمرو", "قرأ بالإدغام الكبير."),
                        QiraatEntry("باقي الرواة", "قرؤوا بالإظهار."),
                    ),
                ),
            ),
            sections,
        )
        assertTrue(hasQiraatDifference(sections))
    }

    @Test
    fun onlyTheFirstSlashSeparatesTheReaders() {
        assertEquals(
            listOf(QiraatSection(null, listOf(QiraatEntry("يعقوب", "قرأ (مَالِكِ) / بإثبات الألف")))),
            parseQiraat("@يعقوب/قرأ (مَالِكِ) / بإثبات الألف"),
        )
    }

    @Test
    fun agreementEverywhereIsNoDifference() {
        val sections = parseQiraat("لا خلاف\n---{عند الوصل}---\nلا خلاف")

        assertEquals(2, sections.size)
        assertFalse(hasQiraatDifference(sections))
    }

    @Test
    fun emptySectionsAreDropped() {
        assertEquals(emptyList(), parseQiraat("  \n---{عند الوصل}---\n "))
    }
}
