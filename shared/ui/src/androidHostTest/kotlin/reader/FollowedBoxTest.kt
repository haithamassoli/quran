package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.reader.rendering.HeaderSurah
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage
import com.haithamassoli.aywabayan.ui.testing.ComposedContent
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the page on screen does with a word of the voice: it scrolls to it, and is not composed again. */
internal class FollowedBoxTest {
    private val page = ReaderPage(page10Line3(), listOf(HeaderSurah(2, "البقرة")))
    private val geometry = PageGeometry.portrait(width = 1080, height = 2340)
    private var heard by mutableStateOf<WordRef?>(null)
    private var scrolls = 0

    @Test
    fun scrollsToEachWordButTheOneThatOpensTheNextPage() =
        runTest {
            val content =
                ComposedContent(this) {
                    rememberFollowedBox(page, { heard }, geometry, reveal = { true }) { scrolls++ }
                }

            fun scrollsTo(word: WordRef): Int {
                scrolls = 0
                assertEquals(emptyList(), content.ranDuring { heard = word })
                return scrolls
            }
            assertEquals(1, scrollsTo(WordRef(AyahKey(surah = 2, ayah = 62), word = 18)))
            assertEquals(1, scrollsTo(WordRef(AyahKey(surah = 2, ayah = 62), word = 19)))
            // The last word printed on the page, whose turn is not made while the pages move.
            assertEquals(0, scrollsTo(WordRef(AyahKey(surah = 2, ayah = 63), word = 2)))
        }
}
