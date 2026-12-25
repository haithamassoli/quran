package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.search.SimilarTable
import kotlin.test.Test
import kotlin.test.assertEquals

/** «وإذ قلنا ادخلوا هذه القرية» and «وإذ قيل لهم اسكنوا هذه القرية»; «إن الله عزيز حكيم» that ends two ayahs. */
class SimilarSlipsTest {
    private val table =
        SimilarTable(
            """
            1	2:58:1-10/2.3.6.10,7:161:1-10/2.3.4.7	ضابط
            2	2:209:9-13/9,2:220:20-24	ضابط
            3	2:14:1-10/8.10,2:76:1-11/8.9.11	ضابط
            4	2:40:1-13/8.9.10.11.12.13,2:47:1-11/8.9.10.11,2:122:1-11/8.9.10.11	ضابط
            6	2:83:1-5/1.2.3.4.5,5:12:1-6/1.2.3.4.5.6	ضابط
            5	2:12:3-6/3,2:13:14-17/14	ضابط
            """.trimIndent(),
        )

    private fun word(text: String) = text.split(':').map(String::toInt).let { WordRef(AyahKey(it[0], it[1]), it[2]) }

    private fun slips(
        vararg heard: String,
        withdrawn: String = "",
        missed: String = "",
    ) = similarSlips(
        table,
        heard.map { stretch -> stretch.split(' ').map(::word).let { HeardStretch(it[0], it[1]) } },
        withdrawn.split(' ').filter { it.isNotEmpty() }.mapTo(mutableSetOf(), ::word),
        missed.split(' ').filter { it.isNotEmpty() }.map(::word),
    ).map { "${it.from} ${it.to}" }

    @Test
    fun aMoveIntoTheOtherPlaceIsNamedOnce() {
        assertEquals(listOf("2:58 7:161"), slips("2:57:1 2:58:5", "7:161:5 7:161:14"))
        // And back, once the reader noticed.
        assertEquals(listOf("2:58 7:161"), slips("2:57:1 2:58:5", "7:161:5 7:161:14", "2:58:6 2:59:4"))
    }

    @Test
    fun wordsBothPlacesShareProveNothing() {
        // The tracker named البقرة first, before the reader of الأعراف came to words of its own.
        assertEquals(emptyList(), slips("2:58:4 2:58:5", "7:161:5 7:161:14"))
        // It leapt to الأعراف for a moment and came back.
        assertEquals(emptyList(), slips("2:57:1 2:58:4", "7:161:5 7:161:6", "2:58:5 2:59:4"))
        assertEquals(
            emptyList(),
            slips("2:57:1 2:58:4", "7:161:5 7:161:7", "2:58:5 2:59:4", withdrawn = "7:161:5 7:161:6 7:161:7"),
        )
    }

    @Test
    fun aReaderWhoChoseTheOtherPlaceDidNotSlip() {
        assertEquals(emptyList(), slips("2:57:1 2:58:10", "7:161:1 7:162:4"))
        assertEquals(emptyList(), slips("2:57:1 2:58:5", "3:10:4 3:11:2"))
        assertEquals(emptyList(), slips("2:57:1 2:58:19", "2:59:1 2:60:2"))
        // Heard from its second word on.
        assertEquals(emptyList(), slips("2:57:1 2:58:10", "7:161:2 7:162:4"))
    }

    /** As Tilawa 2.5.1 named two similar ayahs read whole, one after the other: it looks for the second in the first. */
    @Test
    fun aTrackerThatGoesBackToLookForTheVoiceIsNoSlip() {
        assertEquals(emptyList(), slips("2:14:1 2:15:1", "2:14:7 2:14:7", "2:14:1 2:14:9", "2:76:9 2:77:9"))
        assertEquals(emptyList(), slips("2:40:1 2:47:4", "2:40:5 2:40:8", "2:47:8 2:48:3"))
        assertEquals(emptyList(), slips("5:12:1 5:13:1", "5:14:6 5:14:7", "5:12:4 5:12:7", "2:83:7 2:84:15"))
    }

    @Test
    fun aSlipInTheSecondReadingOfTheSameAyahsIsNamed() {
        assertEquals(listOf("2:58 7:161"), slips("2:56:1 2:60:3", "2:57:1 2:58:5", "7:161:5 7:161:14"))
    }

    @Test
    fun aMoveBackIntoAPlaceReadBeforeIsNamed() {
        assertEquals(listOf("2:47 2:40"), slips("2:39:1 2:47:7", "2:40:8 2:41:10"))
        assertEquals(emptyList(), slips("2:39:1 2:47:7", "2:40:1 2:41:10"), "read again from its beginning")
    }

    @Test
    fun aSharedEndingLeadsToTheAyahAfterTheOther() {
        assertEquals(listOf("2:209 2:220"), slips("2:208:1 2:209:13", "2:221:1 2:221:9"))
        assertEquals(emptyList(), slips("2:208:1 2:209:6", "2:221:1 2:221:9"))
        // The tracker had lost the voice for an ayah.
        assertEquals(emptyList(), slips("2:11:1 2:12:6", "2:14:1 2:15:3"))
    }

    @Test
    fun aSurahStartedAfterAnotherIsNoSlip() {
        val ends = SimilarTable("7\t4:176:36-40/36,8:75:12-16/12\tضابط")
        val heard =
            listOf("4:175:1 4:176:40", "9:1:1 9:2:4").map { stretch ->
                stretch.split(' ').map(::word).let { HeardStretch(it[0], it[1]) }
            }
        assertEquals(emptyList(), similarSlips(ends, heard, emptySet(), emptyList()))
    }

    @Test
    fun aMissedWordThatTellsThePlacesApartIsNamed() {
        assertEquals(listOf("2:58 null"), slips("2:57:1 2:59:3", missed = "2:58:6 2:58:10 2:58:4 2:57:2"))
        assertEquals(listOf("2:58 7:161"), slips("2:57:1 2:58:5", "7:161:5 7:161:14", missed = "2:58:6"))
    }
}
