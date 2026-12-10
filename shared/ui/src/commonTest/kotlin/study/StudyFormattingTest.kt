package com.haithamassoli.aywabayan.ui.study

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.ui.designsystem.components.formatNumber
import com.haithamassoli.aywabayan.ui.designsystem.components.reference
import com.haithamassoli.aywabayan.ui.study.actions.ayahShareText
import com.haithamassoli.aywabayan.ui.study.panel.WordTab
import com.haithamassoli.aywabayan.ui.study.panel.availableTabs
import com.haithamassoli.aywabayan.ui.study.panel.presentQiraatNote
import com.haithamassoli.aywabayan.ui.study.panel.textOf
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirSectionKey
import com.haithamassoli.aywabayan.ui.study.tafsir.tafsirSections
import com.haithamassoli.aywabayan.ui.testing.TestTafsirBooks
import com.haithamassoli.aywabayan.ui.testing.testWordStudy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class StudyFormattingTest {
    private val ayah = AyahKey(2, 67)

    @Test
    fun namesAnAyahInTheUiLanguage() {
        assertEquals("البقرة: ٦٧", ayah.reference(arabic = true))
        assertEquals("Al-Baqarah: 67", ayah.reference(arabic = false))
    }

    @Test
    fun sharedTextCitesTheAyahInArabic() {
        assertEquals("﴿نص﴾ [البقرة: ٦٧]", ayahShareText("نص", ayah))
    }

    @Test
    fun countsUseTheDigitsOfTheUiLanguage() {
        assertEquals("١٧٢٢", formatNumber(1722, arabic = true))
        assertEquals("1722", formatNumber(1722, arabic = false))
    }

    @Test
    fun theStatsTabNeedsOnlyOneCount() {
        val word = testWordStudy(WordRef(ayah, 1))
        val noCounts =
            word.copy(
                wordFrequency = null,
                wordSurahCount = null,
                wordAyahCount = null,
                wordRank = null,
                rootFrequency = null,
                rootSurahCount = null,
                rootAyahCount = null,
            )

        assertEquals(WordTab.entries, noCounts.availableTabs())
        assertEquals(WordTab.entries - WordTab.STATS, noCounts.copy(rootRank = null).availableTabs())
    }

    @Test
    fun theQiraatTabShowsForANoteAlone() {
        val word = testWordStudy(WordRef(ayah, 1)).copy(qiraat = null)

        assertEquals(WordTab.entries, word.availableTabs())
        assertNull(word.textOf(WordTab.QIRAAT))
        assertEquals("note", word.presentQiraatNote)
        assertEquals(WordTab.entries - WordTab.QIRAAT, word.copy(qiraatNote = " - ").availableTabs())
    }

    @Test
    fun placeholdersAreNotContent() {
        assertNull("-".present())
        assertNull("  ".present())
        assertNull(null.present())
        assertEquals("x", "x".present())
    }

    @Test
    fun tafsirSectionsListEveryBookThenTheAyahSections() {
        val sections =
            tafsirSections(
                books = TestTafsirBooks,
                entries = listOf(TafsirEntry(TestTafsirBooks[2], "saadi")),
                ayah = AyahStudy(ayah, "text", irab = "-", nozool = "nozool", tajweedNotes = null),
            )

        assertEquals(
            listOf(
                TafsirSectionKey.Book(1),
                TafsirSectionKey.Book(2),
                TafsirSectionKey.Book(3),
                TafsirSectionKey.Nozool,
            ),
            sections.map { it.key },
        )
        assertEquals(listOf(null, null, "saadi", "nozool"), sections.map { it.text })
    }

    @Test
    fun aTafsirOfOnlyLineBreaksIsNoTafsir() {
        listOf("<br>", "<br/>", " <br> <br> ", "<BR />\n").forEach { text ->
            val sections =
                tafsirSections(
                    books = TestTafsirBooks.take(1),
                    entries = listOf(TafsirEntry(TestTafsirBooks[0], text)),
                    ayah = AyahStudy(ayah, "text", irab = "<br>", nozool = null, tajweedNotes = null),
                )

            assertEquals(listOf<TafsirSectionKey>(TafsirSectionKey.Book(1)), sections.map { it.key }, text)
            assertNull(sections.single().text, text)
        }
        assertEquals("a<br>b", "a<br>b".present())
    }
}
