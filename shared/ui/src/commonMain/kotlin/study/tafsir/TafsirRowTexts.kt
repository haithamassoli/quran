package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.scaledLineHeight
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_no_text
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_page_failed
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_surah
import org.jetbrains.compose.resources.stringResource

// The texts of the rows of a page of text: the surah, the ayah and the name of a tafsir, at the pinched size.

@Composable
internal fun SurahTitle(
    surah: Int,
    scale: Float,
) {
    val name = Surahs.get(surah)?.nameArabic ?: return
    Text(
        text = stringResource(Res.string.study_tafsir_mode_surah, name),
        fontSize = 22.sp * scale,
        style = LocalTextStyle.current.asHeading(),
        lineHeight = scaledLineHeight(scale),
        fontWeight = FontWeight.SemiBold,
        // Not the mushaf's own header ink: on the page that is a small ornament's, here it is a title to read.
        color = AyWaBayanThemeTokens.colors.secondaryText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 4.dp),
    )
}

/** The basmala under the surah's name, centred as in the mushaf, in the type of the ayahs below it ([AyahText]). */
@Composable
internal fun Basmala(
    text: String,
    hafs: FontFamily?,
    large: Boolean,
    scale: Float,
) {
    Text(
        text = text,
        fontFamily = hafs ?: FontFamily.Default,
        fontSize = ayahFontSize(large) * scale,
        lineHeight = ayahFontSize(large) * 2 * scale,
        color = AyWaBayanThemeTokens.colors.text,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
    )
}

/** The number of the page that starts here in the text mushaf's column, between two thin lines. */
@Composable
internal fun PageStart(
    page: Int,
    scale: Float,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val line = AyWaBayanThemeTokens.colors.separator
        HorizontalDivider(Modifier.weight(1f), color = line)
        Text(
            text = stringResource(Res.string.reader_page_number, page.toArabicIndicDigits()),
            fontSize = 14.sp * scale,
            lineHeight = scaledLineHeight(scale),
            color = AyWaBayanThemeTokens.colors.secondaryText,
        )
        HorizontalDivider(Modifier.weight(1f), color = line)
    }
}

internal fun ayahFontSize(large: Boolean) = if (large) 28.sp else 24.sp

/** None of the chosen tafsirs has text for this ayah. */
@Composable
internal fun NoTextCard(scale: Float) {
    TafsirCard {
        Text(
            text = stringResource(Res.string.study_tafsir_mode_no_text),
            fontSize = 15.sp * scale,
            lineHeight = scaledLineHeight(scale),
            color = AyWaBayanThemeTokens.colors.secondaryText,
        )
    }
}

/** The name of a tafsir above its text, at the size the reader pinched. */
@Composable
internal fun TafsirName(
    source: TafsirSource,
    scale: Float,
) {
    Text(
        text = source.title(),
        fontSize = 14.sp * scale,
        style = LocalTextStyle.current.asHeading(),
        lineHeight = scaledLineHeight(scale),
        fontWeight = FontWeight.SemiBold,
        color = AyWaBayanThemeTokens.colors.tint,
    )
}

@Composable
internal fun Loading(contentPadding: PaddingValues = PaddingValues()) {
    Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
        LoadingIndicator(color = AyWaBayanThemeTokens.colors.tint)
    }
}

@Composable
internal fun LoadFailed(contentPadding: PaddingValues) {
    Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(Res.string.study_tafsir_mode_page_failed),
            color = AyWaBayanThemeTokens.colors.secondaryText,
        )
    }
}
