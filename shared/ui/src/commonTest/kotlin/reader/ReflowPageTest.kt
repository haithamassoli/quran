package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.AyahMarker
import com.haithamassoli.aywabayan.core.mushaf.LineType
import com.haithamassoli.aywabayan.core.mushaf.MushafLine
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.PageAyah
import com.haithamassoli.aywabayan.core.mushaf.SurahHeaderFrame
import com.haithamassoli.aywabayan.core.mushaf.WordBox
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class ReflowPageTest {
    private val basmala = "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ"

    @Test
    fun ayahsRunOnInOneTextEachEndingInItsNumberJoinedToItsLastWord() {
        val first = AyahKey(21, 1)
        val second = AyahKey(21, 2)
        // The first ayah runs over two printed lines; the second starts on the line where the first ends.
        val page =
            page(
                text(1, words(first, 1..2)),
                text(2, words(first, 3..3) + words(second, 1..2)),
                markers = listOf(first, second),
            )

        val reflow =
            reflowPage(page, mapOf(first to "ٱقۡتَرَبَ لِلنَّاسِ حِسَابُهُمۡ", second to "مَا يَأۡتِيهِم"), basmala)

        val block = reflow!!.blocks.single() as ReflowBlock.Text
        assertEquals("ٱقۡتَرَبَ لِلنَّاسِ حِسَابُهُمۡ\u00A0١ مَا يَأۡتِيهِم\u00A0٢", block.text)
        assertEquals(listOf("١", "٢"), block.ayahs.map { block.text.substring(it.numberStart, it.end) })
        assertEquals(
            listOf("ٱقۡتَرَبَ", "مَا"),
            block.ayahs.map { block.text.substring(it.start).substringBefore(' ') },
        )
        assertEquals(
            listOf("ٱقۡتَرَبَ", "لِلنَّاسِ", "حِسَابُهُمۡ", "مَا", "يَأۡتِيهِم"),
            block.words.map { block.text.substring(it.start, it.end) },
        )
        assertEquals(WordRef(second, 2), block.words.last().word)
    }

    @Test
    fun aSurahStartingOnThePageGetsItsTitleAndItsBasmalaWithTheWordsThePackGivesIt() {
        val ayah = AyahKey(2, 1)
        val page =
            page(
                MushafLine(1, LineType.SURAH_HEADER, isEmpty = false, words = emptyList()),
                // Al-Baqarah's basmala is words 1 to 4 of 2:1, and «الم» is word 5.
                MushafLine(2, LineType.BASMALA, isEmpty = false, words = boxes(words(ayah, 1..4))),
                text(3, words(ayah, 5..5)),
                markers = listOf(ayah),
                headers = listOf(SurahHeaderFrame(2, line = 1, centerY = 0f)),
            )

        val blocks = reflowPage(page, mapOf(ayah to "الٓمٓ"), basmala)!!.blocks

        assertEquals(ReflowBlock.SurahTitle(2), blocks[0])
        val opening = blocks[1] as ReflowBlock.Text
        assertEquals(basmala, opening.text)
        assertEquals(true, opening.centred)
        assertEquals((1..4).map { WordRef(ayah, it) }, opening.words.map { it.word })
        val text = blocks[2] as ReflowBlock.Text
        assertEquals("الٓمٓ\u00A0١", text.text)
        assertEquals(listOf(WordRef(ayah, 5)), text.words.map { it.word })
    }

    @Test
    fun alFatihasBasmalaIsItsFirstAyahAndRunsOnWithTheOthers() {
        val first = AyahKey(1, 1)
        val second = AyahKey(1, 2)
        val page =
            page(
                MushafLine(1, LineType.BASMALA, isEmpty = false, words = boxes(words(first, 1..4))),
                text(2, words(second, 1..2)),
                markers = listOf(first, second),
            )

        val reflow = reflowPage(page, mapOf(first to basmala, second to "ٱلۡحَمۡدُ لِلَّهِ"), basmala = null)

        val block = reflow!!.blocks.single() as ReflowBlock.Text
        assertEquals("$basmala\u00A0١ ٱلۡحَمۡدُ لِلَّهِ\u00A0٢", block.text)
        assertEquals(false, block.centred)
    }

    @Test
    fun anAyahWhoseSpacesDoNotGiveItsPrintedWordsOpensAsAWholeRatherThanAWrongWord() {
        // 36:22 prints «وَمَالِيَ» as two words.
        val ayah = AyahKey(36, 22)
        val page = page(text(1, words(ayah, 1..3)), markers = listOf(ayah))

        val block = reflowPage(page, mapOf(ayah to "وَمَالِيَ لَآ"), basmala)!!.blocks.single() as ReflowBlock.Text

        assertEquals(emptyList(), block.words)
        assertEquals(listOf(ayah), block.ayahs.map { it.key })
    }

    @Test
    fun aSignJoinedByANonBreakingSpaceStaysWithItsWord() {
        val ayah = AyahKey(2, 5)
        val page = page(text(1, words(ayah, 1..2)), markers = listOf(ayah))

        val block =
            reflowPage(page, mapOf(ayah to "أُوْلَٰٓئِكَ\u00A0ۖ عَلَىٰ"), basmala)!!.blocks.single() as ReflowBlock.Text

        assertEquals("أُوْلَٰٓئِكَ\u00A0ۖ", block.text.substring(block.words[0].start, block.words[0].end))
    }

    @Test
    fun aPageWithAnAyahWhoseTextIsMissingStaysPrinted() {
        val ayah = AyahKey(21, 1)
        assertNull(reflowPage(page(text(1, words(ayah, 1..2)), markers = listOf(ayah)), emptyMap(), basmala))
    }

    private fun words(
        ayah: AyahKey,
        numbers: IntRange,
    ): List<WordRef> = numbers.map { WordRef(ayah, it) }

    private fun boxes(words: List<WordRef>): List<WordBox> = words.map { WordBox(it, 0f, 1f) }

    private fun text(
        number: Int,
        words: List<WordRef>,
    ) = MushafLine(number, LineType.TEXT, isEmpty = false, words = boxes(words))

    private fun page(
        vararg lines: MushafLine,
        markers: List<AyahKey>,
        headers: List<SurahHeaderFrame> = emptyList(),
    ): MushafPage {
        val numbered = lines.associateBy { it.number }
        return MushafPage(
            number = 322,
            juz = 17,
            juzTitle = "الجزء السابع عشر",
            headerSurahs = listOf(21),
            startingQuarter = null,
            lines = (1..15).map { numbered[it] ?: MushafLine(it, LineType.TEXT, isEmpty = true, words = emptyList()) },
            ayahs =
                lines
                    .flatMap { line -> line.words.map { it.word.ayah } }
                    .distinct()
                    .map { PageAyah(it, section = 0, segments = emptyList()) },
            markers = markers.map { AyahMarker(it, line = 1, centerX = 0f, centerY = 0f) },
            surahHeaders = headers,
        )
    }
}
