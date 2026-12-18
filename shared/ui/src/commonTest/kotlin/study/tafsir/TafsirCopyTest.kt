package com.haithamassoli.aywabayan.ui.study.tafsir

import com.haithamassoli.aywabayan.core.AyahKey
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TafsirCopyTest {
    private val ayah = AyahKey(2, 67)

    @Test
    fun anAyahIsCopiedBetweenItsBracketsWithItsReference() {
        assertEquals("﴿وَإِذۡ قَالَ مُوسَىٰ﴾ [البقرة: ٦٧]", ayahCopyText(ayah, "وَإِذۡ قَالَ مُوسَىٰ"))
    }

    @Test
    fun aTafsirIsCopiedUnderItsAyahAndNameWithItsFootnotesNumberedAtTheEnd() {
        val raw = "_أمر_ الله {فاذبحوا} بقرة¬انظر الطبري¥<br>ثم سألوا¬حاشية ثانية¥ عن 2 أمور"

        assertEquals(
            """
            ﴿وَإِذۡ قَالَ﴾ [البقرة: ٦٧]

            تفسير السعدي:

            أمر الله ﴿فاذبحوا﴾ بقرة[١]
            ثم سألوا[٢] عن ٢ أمور

            [١] انظر الطبري
            [٢] حاشية ثانية
            """.trimIndent(),
            tafsirCopyText(ayah, "وَإِذۡ قَالَ", "تفسير السعدي", raw),
        )
    }

    @Test
    fun aQuotationInsideAFootnoteKeepsItsBracketsAndLosesItsMarkup() {
        assertEquals(
            """
            نعبد[١]

            [١] أي: ﴿وإياك نستعين﴾ على عبادتك
            """.trimIndent(),
            copiedStudyText("نعبد¬أي: {وإياك نستعين} على _عبادتك_¥"),
        )
    }

    @Test
    fun withoutTheAyahsTextItsReferenceStandsAlone() {
        assertEquals(
            """
            [البقرة: ٦٧]

            إعراب الآية:

            الواو استئنافية
            """.trimIndent(),
            tafsirCopyText(ayah, null, "إعراب الآية", "الواو استئنافية"),
        )
    }
}
