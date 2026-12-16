package com.haithamassoli.aywabayan.ui.study.share

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.data.settings.ShareScript
import kotlin.test.Test
import kotlin.test.assertEquals

internal class AyahShareTextTest {
    private val thirty = AyahTexts(AyahKey(89, 30), uthmani = "وَٱدۡخُلِي جَنَّتِي", imlaei = "وَادْخُلِي جَنَّتِي")
    private val twentyNine =
        AyahTexts(AyahKey(89, 29), uthmani = "فَٱدۡخُلِي فِي عِبَٰدِي", imlaei = "فَادْخُلِي فِي عِبَادِي")

    @Test
    fun oneAyahIsCitedWithoutItsNumber() {
        assertEquals("﴿وَٱدۡخُلِي جَنَّتِي﴾ [الفجر: ٣٠]", ayahShareText(listOf(thirty), ShareScript.UTHMANI))
    }

    @Test
    fun severalAyahsAreNumberedAndCitedAsARange() {
        assertEquals(
            "﴿فَٱدۡخُلِي فِي عِبَٰدِي (٢٩) وَٱدۡخُلِي جَنَّتِي (٣٠)﴾ [الفجر: ٢٩-٣٠]",
            ayahShareText(listOf(twentyNine, thirty), ShareScript.UTHMANI),
        )
    }

    @Test
    fun theScriptChoosesTheSpellingAndTheVowels() {
        assertEquals("وَادْخُلِي جَنَّتِي", thirty.inScript(ShareScript.FULL))
        assertEquals("وادخُلي جَنَّتي", thirty.inScript(ShareScript.PARTIAL))
        assertEquals("وادخلي جنّتي", thirty.inScript(ShareScript.NONE))
    }

    @Test
    fun aTafsirFollowsAsPlainTextAndSkipsAyahsItHasNoEntryFor() {
        val tafsir =
            ShareTafsir(
                bookName = "تفسير السعدي",
                texts = mapOf(thirty.key to "_ادخلي_ {جنتي} معهم¬حاشية¥<br>تم", twentyNine.key to "-"),
            )
        assertEquals(
            """
            ﴿فَٱدۡخُلِي فِي عِبَٰدِي (٢٩) وَٱدۡخُلِي جَنَّتِي (٣٠)﴾ [الفجر: ٢٩-٣٠]

            تفسير السعدي:

            (٣٠) ادخلي ﴿جنتي﴾ معهم
            تم
            """.trimIndent(),
            ayahShareText(listOf(twentyNine, thirty), ShareScript.UTHMANI, tafsir),
        )
    }

    @Test
    fun aTafsirWithNothingForTheseAyahsAddsNothing() {
        val tafsir = ShareTafsir("تفسير السعدي", emptyMap())
        assertEquals("﴿وادخلي جنّتي﴾ [الفجر: ٣٠]", ayahShareText(listOf(thirty), ShareScript.NONE, tafsir))
    }
}
