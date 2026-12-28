package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.ui.hifz.surahName
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_history
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.ic_study_library
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import com.haithamassoli.aywabayan.ui.resources.wird_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_reading
import com.haithamassoli.aywabayan.ui.resources.wird_surah
import com.haithamassoli.aywabayan.ui.resources.wird_tafsir
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** One of the reader's wirds. There can be several surahs, so a kind alone does not tell which. */
@Serializable
internal data class WirdOne(
    val kind: WirdKind,
    val surah: Int? = null,
)

internal val WirdStand.one: WirdOne get() = WirdOne(kind, surah)

/** «الختمة», «سورة الكهف». */
@Composable
internal fun WirdOne.name(): String = if (surah == null) stringResource(kind.label) else surahTitle(surah)

/** «سورة الكهف». */
@Composable
internal fun surahTitle(surah: Int): String = stringResource(Res.string.recite_surah, surahName(surah))

internal val WirdKind.label: StringResource
    get() =
        when (this) {
            WirdKind.READING -> Res.string.wird_reading
            WirdKind.KHATMA -> Res.string.wird_khatma
            WirdKind.TAFSIR -> Res.string.wird_tafsir
            WirdKind.SURAH -> Res.string.wird_surah
        }

internal val WirdKind.icon: DrawableResource
    get() =
        when (this) {
            WirdKind.READING -> Res.drawable.ic_menu_book
            WirdKind.KHATMA -> Res.drawable.ic_history
            WirdKind.TAFSIR -> Res.drawable.ic_reader_tafsir
            WirdKind.SURAH -> Res.drawable.ic_study_library
        }

internal const val DAYS_IN_WEEK = 7
internal const val DAYS_IN_MONTH = 30
internal const val READING_MINUTES = 15
internal const val TAFSIR_MINUTES = 10
