package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.designsystem.TextZoom
import com.haithamassoli.aywabayan.ui.testing.ComposedContent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a word of the voice composes again on a page of the text mushaf, or in its column, which shares the texts. */
internal class FollowedWordTest {
    private val ayahs = (1..4).map { AyahKey(surah = 112, it) }
    private val zoom = TextZoom(scale = 1f, onCommit = {})
    private val presses = AyahPresses(actions = { _, _, _ -> }, tap = {})
    private var heard by mutableStateOf(WordRef(ayahs[1], word = 1))

    @Test
    fun aWordComposesOnlyTheTextOfItsAyahAgain() =
        runTest {
            val page = ComposedContent(this) { Page() }

            fun ran(word: WordRef) = page.ranDuring { heard = word }.filter { it == "Page" || it == "AyahText" }
            assertEquals(listOf("AyahText"), ran(heard.copy(word = 2)))
            assertEquals(
                listOf("AyahText", "AyahText"),
                ran(WordRef(ayahs[2], word = 1)),
                "the last ayah and the new one",
            )
        }

    @Composable
    private fun Page() {
        val followed =
            rememberFollowedWord(rememberLazyListState(), rows = emptyList(), { heard }, { true }, PaddingValues())
        for (ayah in ayahs) {
            AyahText(
                page = 604,
                key = ayah,
                text = "قل هو الله أحد",
                hafs = null,
                selected = false,
                large = true,
                zoom = zoom,
                presses = presses,
                followed = followed,
            )
        }
    }
}
