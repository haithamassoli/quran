package com.haithamassoli.aywabayan.core.tafsirsearch

import com.haithamassoli.aywabayan.core.study.segmentKey
import com.haithamassoli.aywabayan.core.study.studySegments
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TafsirPassagesTest {
    @Test
    fun plainTextLeavesOutTheMarkupAndTheFootnotes() {
        val raw =
            "*العنوان*\r\n_الربا_: {وَأَحَلَّ اللَّهُ الْبَيْعَ} ¬في (ن): البيوع.¥ أي: الزيادة<br>قال 3 منهم ___ ¥"
        assertEquals("العنوان\nالربا: ﴿وَأَحَلَّ اللَّهُ الْبَيْعَ﴾ أي: الزيادة\nقال ٣ منهم ___", tafsirPlainText(raw))
        // A sign that is never closed takes nothing with it.
        assertEquals("قبل بعد", tafsirPlainText("قبل ¬بعد"))
    }

    @Test
    fun passagesCoverTheTextAndEndWithItsSegments() {
        val text = List(80) { "وهذه جملة رقمها ${it + 1} من كلام المفسر في الآية." }.joinToString(" ")
        val passages = tafsirPassages(text)
        val segments = studySegments(text)
        assertTrue(passages.size > 1)
        assertEquals(segments.first().first, passages.first().first)
        assertEquals(segments.last().last, passages.last().last)
        assertTrue(passages.all { passage -> segments.any { it.first == passage.first } })
        assertTrue(passages.all { passage -> segments.any { it.last == passage.last } })
        assertTrue(passages.zipWithNext().all { (a, b) -> a.last < b.first })
    }

    @Test
    fun aSnippetShowsTheMatchAndNamesItsSegment() {
        val filler = List(30) { "كلام طويل قبل الموضع المقصود." }.joinToString(" ")
        val target = "حرم الله الرِّبَا على عباده."
        val raw = "$filler $target $filler"
        val writer = TafsirIndexWriter()
        writer.addPassage(1001, 0, "الربا")
        val query = search().search("ربا", emptyList()).query
        val passage = tafsirPassages(tafsirPlainText(raw)).indexOfFirst { target in tafsirPlainText(raw).substring(it) }
        val snippet = assertNotNull(tafsirSnippet(raw, passage, query))
        assertEquals(listOf("الرِّبَا"), snippet.highlights.map { snippet.text.substring(it) })
        assertEquals(segmentKey(target), snippet.segment)
        assertTrue(snippet.cutStart && snippet.cutEnd)
        assertTrue(snippet.text.length <= 260, "${snippet.text.length} characters")
    }

    @Test
    fun aPassageThatIsGoneHasNoSnippet() {
        assertNull(tafsirSnippet("نص قصير.", 3, search().search("نص", emptyList()).query))
    }

    private fun search() = TafsirTextSearch(SearchDictionary(""), QuranTopics(""), TafsirIndex(QuranTopics("").index()))
}
