package com.haithamassoli.aywabayan.ui.similar

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where the line under the similar passages runs, on the printed page and in the text of an ayah. */
class SimilarMarksTest {
    private val opened = mutableListOf<WordRef>()

    private fun marks(entry: String) =
        SimilarMarks(SimilarTable("1\t$entry").marked { true }) { _, word ->
            opened +=
                word
        }

    @Test
    fun neighbouringWordsShareALineAndTwoAyahsDoNot() {
        val marks = marks("2:62:18-24/20.21.23.24,2:63:1-2/1,5:69:1-3/2")
        val runs = page10Line3().markedRuns(marks)
        assertEquals(
            listOf(
                MarkedRun(3, 0.562561f, 0.802611f),
                MarkedRun(3, 0.285437f, 0.502317f),
                MarkedRun(3, 0.151973f, 0.213145f),
            ),
            runs,
        )
    }

    @Test
    fun onlyAMarkedWordTakesTheTap() {
        val marks = marks("2:62:18-24/20,5:69:1-3/2")
        val marked = WordRef(AyahKey(2, 62), 20)
        assertFalse(marks.tap(10, marked.copy(word = 19)), "a tap beside it still shows and hides the bars")
        assertTrue(marks.tap(10, marked))
        assertEquals(listOf(marked), opened)
    }

    @Test
    fun theTextMushafMarksTheWordsTheTableNumbersByThePage() {
        // «ومالي» is two words of the page and one of the text, so the numbers after it are not those of the text.
        val yasin = AyahKey(36, 22)
        val text = "وَمَالِيَ لَآ أَعۡبُدُ ٱلَّذِي فَطَرَنِي وَإِلَيۡهِ تُرۡجَعُونَ"
        val ranges = marks("36:22:3-8/3.4.8,43:27:1-3/2").rangesIn(yasin, text)
        assertEquals(listOf("لَآ أَعۡبُدُ", "تُرۡجَعُونَ"), ranges.map { text.substring(it) })
    }
}
