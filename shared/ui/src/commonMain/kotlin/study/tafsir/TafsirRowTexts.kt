package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.KeepUnderPinch
import com.haithamassoli.aywabayan.ui.designsystem.ReportFullyDrawnWhen
import com.haithamassoli.aywabayan.ui.designsystem.TextZoom
import com.haithamassoli.aywabayan.ui.designsystem.components.CardSlice
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.pinchToZoomText
import com.haithamassoli.aywabayan.ui.designsystem.scaledLineHeight
import com.haithamassoli.aywabayan.ui.designsystem.textZoomActions
import com.haithamassoli.aywabayan.ui.designsystem.textZoomPreview
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_irab
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_ayah_actions
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_no_text
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_none_chosen
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_page_failed
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_surah
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_title_more
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_nozool
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_picker_title
import com.haithamassoli.aywabayan.ui.study.StudyCardPart
import com.haithamassoli.aywabayan.ui.study.StudyCardPartText
import com.haithamassoli.aywabayan.ui.study.rememberStudyTextStyles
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
        lineHeight = scaledLineHeight(scale),
        fontWeight = FontWeight.SemiBold,
        color = AyWaBayanThemeTokens.colors.quranHeaderText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 4.dp),
    )
}

/**
 * The ayah in the Hafs font, ending with its number as the mushaf's medallion (see
 * [com.haithamassoli.aywabayan.ui.study.AyahCard]), on the page background as in the Ayah app. Without its text,
 * the ayah is named instead. [large] when the ayahs are the whole page (the text mushaf). The sizes are in `sp`,
 * so the text grows with the system's font size, and with the size the reader pinched ([zoom]).
 */
@Composable
internal fun AyahText(
    key: AyahKey,
    text: String?,
    hafs: FontFamily?,
    selected: Boolean,
    large: Boolean,
    zoom: TextZoom,
    onLongPress: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val scale = zoom.scale
    val actionsLabel = stringResource(Res.string.study_tafsir_mode_ayah_actions)
    val zoomActions = textZoomActions(zoom)
    val modifier =
        Modifier
            .fillMaxWidth()
            .pointerInput(key) { detectTapGestures(onLongPress = { onLongPress() }) }
            // The long press is the way to the ayah's actions; screen readers get it as an action, and a pinch as
            // two actions that size the text a step at a time.
            .semantics {
                onLongClick(label = actionsLabel) { true.also { onLongPress() } }
                customActions = zoomActions
            }
            // The selection is a rounded card in line with the tafsir cards, 12 dp from the sides; the text keeps
            // its 24 dp from the edge of the screen.
            .padding(horizontal = 12.dp)
            .background(
                if (selected) colors.quranSelection else Color.Transparent,
                MaterialTheme.shapes.large,
            )
            // Without tafsir cards between them, the ayahs need less room to stand apart.
            .padding(horizontal = 12.dp, vertical = if (large) 12.dp else 20.dp)
    if (text == null) {
        Text(
            text = key.arabicReference(),
            fontSize = 18.sp * scale,
            lineHeight = scaledLineHeight(scale),
            color = colors.secondaryText,
            modifier = modifier,
        )
    } else {
        Text(
            text = "$text ${key.ayah.toArabicIndicDigits()}",
            fontFamily = hafs,
            fontSize = (if (large) 28.sp else 24.sp) * scale,
            lineHeight = (if (large) 56.sp else 48.sp) * scale,
            color = colors.text,
            modifier = modifier,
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
        lineHeight = scaledLineHeight(scale),
        fontWeight = FontWeight.SemiBold,
        color = AyWaBayanThemeTokens.colors.tint,
    )
}
