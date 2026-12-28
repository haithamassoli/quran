package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.hifz.HifzRequest
import com.haithamassoli.aywabayan.core.hifz.HifzScope
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_about_ayahs
import com.haithamassoli.aywabayan.ui.resources.hifz_about_more
import com.haithamassoli.aywabayan.ui.resources.hifz_from_all
import com.haithamassoli.aywabayan.ui.resources.hifz_length_endless
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import org.jetbrains.compose.resources.stringResource
import com.haithamassoli.aywabayan.core.hifz.HifzPlace as MushafPlace

/** What a test is about: «الجزء ٢٩، الجزء ٣٠، سورة يس», or everything the reader knows. */
@Composable
internal fun scopeText(scope: HifzScope?): String {
    if (scope == null || scope.isEverything) return stringResource(Res.string.hifz_from_all)
    val names =
        scope.juzs.map { juzName(it) } +
            scope.surahs.map { stringResource(Res.string.recite_surah, surahName(it)) } +
            scope.pages.map { rangeText(it.first, it.last) }
    return shortened(names)
}

/** «الأنفال ١–٢٥، التوبة وغيرها»: where in the Quran a ready test asks. */
@Composable
internal fun placesText(places: List<MushafPlace>): String =
    shortened(
        places.map {
            val name = surahName(it.surah)
            val whole = it.from == 1 && it.to == Surahs.all[it.surah - 1].ayahCount
            when {
                whole -> {
                    name
                }

                it.from == it.to -> {
                    recitationPlace(AyahKey(it.surah, it.from))
                }

                else -> {
                    stringResource(
                        Res.string.hifz_about_ayahs,
                        name,
                        it.from.toArabicIndicDigits(),
                        it.to.toArabicIndicDigits(),
                    )
                }
            }
        },
    )

@Composable
private fun shortened(names: List<String>): String {
    val shown = names.take(NAMED).joinToString("، ")
    return if (names.size > NAMED) stringResource(Res.string.hifz_about_more, shown) else shown
}

/** «٥ أسئلة», «١٠ دقائق» or «بلا حد». */
@Composable
internal fun lengthText(request: HifzRequest): String =
    when {
        request.endless -> stringResource(Res.string.hifz_length_endless)
        request.minutes > 0 -> counted(request.minutes, MinuteForms)
        else -> counted(request.count, QuestionForms)
    }

private const val NAMED = 2
