package io.github.haithamassoli44.quran.ui.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalLocale
import io.github.haithamassoli44.quran.core.RevelationPlace
import io.github.haithamassoli44.quran.core.mushaf.SurahEntry
import io.github.haithamassoli44.quran.core.text.toArabicIndicDigits
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.revelation_madinah
import io.github.haithamassoli44.quran.ui.resources.revelation_makkah
import org.jetbrains.compose.resources.stringResource

/** Whether the app is shown in Arabic, in which case surah names need no transliteration. */
@Composable
@ReadOnlyComposable
internal fun isArabicUi(): Boolean = LocalLocale.current.language == "ar"

/**
 * [number] written the way the current language writes numbers: Arabic-Indic digits (`٢٨٦`) in Arabic, as the
 * mushaf and the Ayah app print them, ASCII digits otherwise.
 */
@Composable
@ReadOnlyComposable
internal fun localizedNumber(number: Int): String = formatNumber(number, arabic = isArabicUi())

/** [number] in Arabic-Indic digits when [arabic], ASCII digits otherwise; see [localizedNumber]. */
internal fun formatNumber(
    number: Int,
    arabic: Boolean,
): String = if (arabic) number.toArabicIndicDigits() else number.toString()

/** The name to show as the title of [this] surah in the current language. */
@Composable
@ReadOnlyComposable
internal fun SurahEntry.displayName(): String = if (isArabicUi()) nameArabic else nameTransliterated

/** «مكية» / «مدنية» in the current language. */
@Composable
internal fun RevelationPlace.localizedLabel(): String =
    stringResource(
        when (this) {
            RevelationPlace.MAKKAH -> Res.string.revelation_makkah
            RevelationPlace.MADINAH -> Res.string.revelation_madinah
        },
    )
