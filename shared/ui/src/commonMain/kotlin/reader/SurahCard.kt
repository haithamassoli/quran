package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.mushaf.SurahEntry
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.LargestFirst
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.edged
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.reader_next_surah
import com.haithamassoli.aywabayan.ui.resources.reader_page_and_juz
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_page_short
import com.haithamassoli.aywabayan.ui.resources.reader_previous_surah
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the page and surah button opens above the bar: the surah before and after the page on either side of the
 * surahs on it, its page and juz, and the page slider. The names and numbers follow the thumb while it is dragged;
 * lifting the finger opens that page. A swipe beside the thumb turns the page under the card ([swipesPage]).
 */
@Composable
internal fun SurahCard(
    visible: Boolean,
    position: ReaderPosition,
    guide: PageGuide?,
    onNavigateToPage: (Int) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        enter =
            fadeIn(
                motion.defaultEffectsSpec(),
            ) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.85f, CardOrigin),
        exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.92f, CardOrigin),
    ) {
        var previewPage by remember { mutableStateOf<Int?>(null) }
        val page = position.currentPage + 1
        val shown = previewPage ?: page
        Column(
            Modifier
                .padding(bottom = BarGap)
                .fillMaxWidth()
                .shadow(ToolbarElevation, MaterialTheme.shapes.extraLarge)
                .background(AyWaBayanThemeTokens.colors.quranBars, MaterialTheme.shapes.extraLarge)
                .edged(MaterialTheme.shapes.extraLarge)
                .swipesPage(position)
                .consumeTaps()
                .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SurahStep(guide?.surahBefore(shown), previous = true, onNavigateToPage)
                PageSummary(shown, guide, Modifier.weight(1f).padding(horizontal = 4.dp))
                SurahStep(guide?.surahAfter(shown), previous = false, onNavigateToPage)
            }
            SurahTickSlider(page, guide, { previewPage }, { previewPage = it }, onNavigateToPage)
        }
    }
}

/** The card grows from its bottom right corner, where the page and surah button is. */
private val CardOrigin = TransformOrigin(0.85f, 1f)

/** The surah before or after, by its name, with an arrow pointing to its side of the RTL row; empty at the ends. */
@Composable
private fun SurahStep(
    surah: SurahEntry?,
    previous: Boolean,
    onNavigateToPage: (Int) -> Unit,
) {
    if (surah == null) {
        Spacer(Modifier.width(SurahStepWidth))
        return
    }
    val colors = AyWaBayanThemeTokens.colors
    val label =
        stringResource(
            if (previous) Res.string.reader_previous_surah else Res.string.reader_next_surah,
            surah.nameArabic,
        )
    // The chevron points to the end of the row (left) as "next" does; the one before points back to the start.
    val chevron = if (previous) Modifier.rotate(180f).mirroredInRtl() else Modifier.mirroredInRtl()
    Row(
        Modifier
            .width(SurahStepWidth)
            .height(SurahButtonHeight)
            .clip(CircleShape)
            .background(colors.tertiaryBackground)
            .clickable(role = Role.Button) { onNavigateToPage(surah.startPage) }
            .clearAndSetSemantics { contentDescription = label }
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val arrow: @Composable () -> Unit = {
            Icon(painterResource(Res.drawable.ic_study_chevron), null, Modifier.size(18.dp).then(chevron), colors.tint)
        }
        if (previous) arrow()
        Text(
            surah.nameArabic,
            Modifier.weight(1f, fill = false),
            color = colors.text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!previous) arrow()
    }
}

private val SurahStepWidth = 96.dp

/** The page slider, with a light tick each time the thumb crosses into another surah. */
@Composable
internal fun SurahTickSlider(
    page: Int,
    guide: PageGuide?,
    preview: () -> Int?,
    onPreview: (Int?) -> Unit,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    PageSlider(
        page = page,
        onPreview = { next ->
            val previous = preview()
            val crossed = previous != null && next != null && guide?.crossesSurah(previous, next) == true
            if (crossed) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
            onPreview(next)
        },
        onPageSelected = onNavigateToPage,
        modifier = modifier,
        vertical = vertical,
    )
}

/**
 * «ص ٢٩٣» rather than the number alone: over the vertical slider of a rail no bar around it says that the number is
 * a page. The slider already says its page to a screen reader.
 */
@Composable
internal fun PageNumber(
    page: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        stringResource(Res.string.reader_page_short, page.toArabicIndicDigits()),
        modifier.widthIn(min = 36.dp).clearAndSetSemantics {},
        color = AyWaBayanThemeTokens.colors.text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

/**
 * The slider's preview of [page] in a rail, beside its vertical slider: [PageSummary] on a card of its own.
 */
@Composable
internal fun PagePreviewCard(
    page: Int,
    guide: PageGuide?,
    width: Dp = PreviewWidth,
) {
    PageSummary(
        page,
        guide,
        Modifier
            .width(width)
            .heightIn(min = 72.dp)
            .background(AyWaBayanThemeTokens.colors.quranSecondaryBackground, MaterialTheme.shapes.extraLarge)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

internal val PreviewWidth = 264.dp

/**
 * The names of the surahs on [page] over «الصفحة ٥٠ · الجزء ٣». A page holding several surahs names them all
 * («البلد · الشمس · الليل»), shrinking the line to fit ([SurahLineSize]); without a [guide] it names the page
 * alone.
 */
@Composable
private fun PageSummary(
    page: Int,
    guide: PageGuide?,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val surahNames = guide?.surahsOn(page).orEmpty().map { it.nameArabic }
    val juz = guide?.juzOf(page)
    val pageLine =
        if (juz != null) {
            stringResource(Res.string.reader_page_and_juz, page.toArabicIndicDigits(), juz.toArabicIndicDigits())
        } else {
            stringResource(Res.string.reader_page_number, page.toArabicIndicDigits())
        }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (surahNames.isEmpty()) {
            Text(text = pageLine, color = colors.text, style = MaterialTheme.typography.titleMediumEmphasized)
        } else {
            BasicText(
                text = surahNames.joinToString(SURAH_SEPARATOR),
                style =
                    MaterialTheme.typography.titleMediumEmphasized.copy(
                        color = colors.text,
                        textAlign = TextAlign.Center,
                        textDirection = TextDirection.Content,
                    ),
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                autoSize = SurahLineSize,
            )
            Text(text = pageLine, color = colors.secondaryText, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private val SurahLineSize = LargestFirst(smallest = 13.sp, largest = 18.sp)

internal const val SURAH_SEPARATOR = " · "
