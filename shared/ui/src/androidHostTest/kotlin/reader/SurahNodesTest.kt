package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.SurahHeaderFrame
import com.haithamassoli.aywabayan.ui.reader.rendering.HeaderSurah
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.reader.rendering.ReaderPage
import com.haithamassoli.aywabayan.ui.reader.rendering.surahPlaces
import com.haithamassoli.aywabayan.ui.testing.ComposedContent
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which nodes a screen reader finds on a drawn page: the numbers and the surahs' names each answer to their own press. */
internal class SurahNodesTest {
    private val geometry = PageGeometry.portrait(width = 1080, height = 2340)
    private val page =
        ReaderPage(
            page10Line3().copy(surahHeaders = listOf(SurahHeaderFrame(surah = 3, line = 4, centerY = 0.5f))),
            listOf(HeaderSurah(2, "البقرة")),
        )
    private val names = SurahNames(page, geometry, page.surahPlaces(geometry, names = null), touchSize = 144)
    private var onActions by mutableStateOf<((AyahKey) -> Unit)?>({})
    private var practicing by mutableStateOf(true)

    @Test
    fun besideTheTextTheSurahsKeepTheirNodes() =
        runTest {
            val content = ComposedContent(this) { Nodes() }

            fun nodes(change: () -> Unit) = content.ranDuring(change).filter { it.endsWith("Nodes") } - "Nodes"
            assertEquals(listOf("AyahNumberNodes", "NumberNodes", "SurahNameNodes"), nodes { practicing = false })
            // Nothing opens the actions there. The surahs' node is skipped or runs again, and is there either way.
            nodes { practicing = true }
            onActions = null
            assertEquals(listOf("AyahNumberNodes", "SurahNameNodes"), nodes { practicing = false })
        }

    @Composable
    private fun Nodes() =
        AyahNumberNodes(
            page.page,
            geometry,
            practicing,
            onActions,
            onStudy = {},
            surahs = names,
            onSurah = SurahPresses(longPress = { _, _ -> }, tap = null),
        )
}
