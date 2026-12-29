package com.haithamassoli.aywabayan.ui.reader.rendering

import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.AyahSegment
import com.haithamassoli.aywabayan.core.mushaf.LineType
import com.haithamassoli.aywabayan.core.mushaf.MushafLine
import com.haithamassoli.aywabayan.core.mushaf.PageAyah
import com.haithamassoli.aywabayan.core.mushaf.SurahHeaderFrame
import com.haithamassoli.aywabayan.core.mushaf.WordBox
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.testing.page10Line3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Which presses on a drawn page are for a surah's name: page 10's one line of text, with a banner on the line below.
 */
internal class SurahPlaceTest {
    private val geometry = PageGeometry.portrait(width = 1080, height = 2340)
    private val page =
        ReaderPage(
            page10Line3().copy(surahHeaders = listOf(SurahHeaderFrame(surah = 3, line = 4, centerY = 0.5f))),
            listOf(HeaderSurah(2, "البقرة"), HeaderSurah(3, "آل عمران")),
        )
    private val banner = page.surahPlaces(geometry, names = null).single()

    // The two names of the header, side by side over the page's left edge.
    private val left = SurahPlace(3, IntRect(30, 130, 180, 170), banner = false)
    private val right = SurahPlace(2, IntRect(190, 130, 290, 170), banner = false)
    private val touch = 144

    private fun press(
        x: Int,
        y: Int,
    ) = page.surahAt(listOf(right, left, banner), geometry, x.toFloat(), y.toFloat(), touch)

    @Test
    fun theWholeBannerIsForItsSurah() {
        assertEquals(3, banner.surah)
        assertEquals(3, press(banner.frame.left + 1, banner.frame.center.y))
        assertEquals(3, press(banner.frame.center.x, banner.frame.top + 1))
        assertEquals(3, press(banner.frame.right - 1, banner.frame.bottom - 1))
    }

    @Test
    fun eachNameOfTheHeaderIsForItsOwnSurah() {
        assertEquals(3, press(100, 150))
        assertEquals(2, press(200, 150))
        // Higher than the letters, but within a finger of them; the nearer of the two.
        assertEquals(2, press(240, 90))
        assertEquals(3, press(175, 90))
        assertNull(press(600, 150))
    }

    @Test
    fun theTextKeepsItsPresses() {
        val line3 = geometry.imageTop + 300
        // A name as low as the text: what is under the finger is a word.
        val low = SurahPlace(2, IntRect(900, line3 - 60, 1000, line3 - 20), banner = false)
        assertNull(page.surahAt(listOf(low), geometry, x = 950f, y = line3.toFloat(), touch))
        assertEquals(2, page.surahAt(listOf(low), geometry, x = 950f, y = geometry.imageTop + 270f, touch))
    }

    /** Page 577 as the pack has it: the banner of Al-Qiyamah on line 6 reaches into the last line of Al-Muddaththir. */
    @Test
    fun aWordUnderTheEdgeOfABannerKeepsItsPress() {
        val geometry = PageGeometry.portrait(width = 1080, height = 1840)
        val ayah = AyahKey(74, 56)
        val words =
            listOf(
                WordBox(WordRef(ayah, 2), left = 0.85f, right = 0.975926f),
                WordBox(WordRef(ayah, 10), left = 0.226852f, right = 0.318519f),
                WordBox(WordRef(ayah, 11), left = 0.076851f, right = 0.222222f),
            )
        val page577 =
            page10Line3(number = 577).copy(
                lines = listOf(MushafLine(5, LineType.TEXT, isEmpty = false, words = words)),
                ayahs = listOf(PageAyah(ayah, section = 0, segments = listOf(AyahSegment(line = 5, 0f, 1f)))),
                markers = emptyList(),
                surahHeaders = listOf(SurahHeaderFrame(surah = 75, line = 6, centerY = 0.465517f)),
            )
        val page = ReaderPage(page577, listOf(HeaderSurah(74, "المدثر"), HeaderSurah(75, "القيامة")))
        val places = page.surahPlaces(geometry, names = null)
        val frame = places.single().frame

        fun press(
            x: Int,
            y: Int,
        ): Int? {
            assertTrue(frame.contains(x.toFloat(), y.toFloat()), "($x, $y) is in the banner's frame $frame")
            return page.surahAt(places, geometry, x.toFloat(), y.toFloat(), touch)
        }
        val y = geometry.imageTop + 580
        assertNull(press(972, y))
        // Between two words of the same line there is only the banner.
        assertEquals(75, press(242, y))
        assertEquals(75, press(540, frame.center.y))
    }
}
