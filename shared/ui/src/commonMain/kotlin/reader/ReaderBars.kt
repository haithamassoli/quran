package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_reader_index
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.ic_settings
import com.haithamassoli.aywabayan.ui.resources.reader_open_index
import com.haithamassoli.aywabayan.ui.resources.reader_open_settings
import com.haithamassoli.aywabayan.ui.resources.reader_page_and_juz
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.search_open
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_toggle
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The reader chrome: overlays that slide in and out over the page without moving it (Ayah's `MainActivity.z`:
 * 250 ms, AccelerateDecelerate, the top bar up and the bottom bar down, both fading).
 */

private val BarEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private const val BAR_ANIMATION_MILLIS = 250

/** Height of both bars, without the system bar under them. */
internal val BarHeight = 56.dp

/**
 * The top bar: [quranBars][com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors.quranBars] behind the status
 * bar and a 56 dp row with the index button on the right, and settings then search from the left, as in Ayah's
 * Arabic UI. Today is not built yet.
 *
 * @param title shown next to the index button, as Ayah names the tafsir there in its tafsir mode.
 */
@Composable
internal fun ReaderTopBar(
    visible: Boolean,
    onOpenIndex: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
) {
    val ambientDirection = LocalLayoutDirection.current
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(tween(BAR_ANIMATION_MILLIS, easing = BarEasing)) { -it } + fadeIn(barTween()),
        exit = slideOutVertically(tween(BAR_ANIMATION_MILLIS, easing = BarEasing)) { -it } + fadeOut(barTween()),
    ) {
        // Laid out left to right on purpose: the index button stays on the drawer's (right) side.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(AyWaBayanThemeTokens.colors.quranBars)
                        .consumeTaps()
                        .windowInsetsPadding(WindowInsets.stableStatusBars)
                        .height(BarHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarButton(Res.drawable.ic_settings, Res.string.reader_open_settings, onOpenSettings)
                BarButton(Res.drawable.ic_search, Res.string.search_open, onOpenSearch)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    // The title is text: it gets the app's direction back from the left-to-right row.
                    CompositionLocalProvider(LocalLayoutDirection provides ambientDirection) { title?.invoke() }
                }
                BarButton(Res.drawable.ic_reader_index, Res.string.reader_open_index, onOpenIndex)
            }
        }
    }
}

/**
 * The bottom bar: a 56 dp row in `quranSecondaryBackground`, extended under the navigation bar, holding the
 * page slider and, at the left end as in Ayah, the switch to the tafsir mode. While the slider is dragged, a card
 * above the bar names the surahs, page and juz it would open, and a light tick is felt each time the thumb
 * crosses into another surah.
 *
 * @param currentPage read only here, so that turning a page recomposes the slider and not the whole reader.
 * @param guide the surahs and juz of each page; while `null` (still loading, or unreadable) the card names
 *   the page only.
 */
@Composable
internal fun ReaderBottomBar(
    visible: Boolean,
    currentPage: () -> Int,
    guide: PageGuide?,
    tafsirMode: Boolean,
    onToggleTafsirMode: () -> Unit,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(tween(BAR_ANIMATION_MILLIS, easing = BarEasing)) { 2 * it } + fadeIn(barTween()),
        exit = slideOutVertically(tween(BAR_ANIMATION_MILLIS, easing = BarEasing)) { 2 * it } + fadeOut(barTween()),
    ) {
        var previewPage by remember { mutableStateOf<Int?>(null) }
        val haptics = LocalHapticFeedback.current
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            previewPage?.let { PagePreviewCard(it, guide) }
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(AyWaBayanThemeTokens.colors.quranSecondaryBackground)
                        .consumeTaps()
                        .windowInsetsPadding(WindowInsets.stableNavigationBars)
                        .height(BarHeight),
            ) {
                TafsirModeButton(tafsirMode, onToggleTafsirMode, Modifier.align(AbsoluteAlignment.CenterLeft))
                PageSlider(
                    page = currentPage(),
                    onPreview = { page ->
                        val previous = previewPage
                        if (guide != null && previous != null && page != null && guide.crossesSurah(previous, page)) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        }
                        previewPage = page
                    },
                    onPageSelected = onNavigateToPage,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = SliderInset),
                )
            }
        }
    }
}

/**
 * The switch between the mushaf page and the tafsir mode, drawn on a light tint disc while the tafsir mode is on.
 * Its document icon reads left to right, so it is mirrored like the text it stands for.
 */
@Composable
private fun TafsirModeButton(
    checked: Boolean,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    // 56 dp wide like the other bar buttons, so the glyph sits 28 dp from the edge; the disc stays round inside.
    Box(modifier.width(BarHeight), contentAlignment = Alignment.Center) {
        IconToggleButton(
            checked = checked,
            onCheckedChange = { onCheckedChange() },
            modifier = Modifier.size(44.dp),
            colors =
                IconButtonDefaults.iconToggleButtonColors(
                    contentColor = colors.tint,
                    checkedContentColor = colors.tint,
                    checkedContainerColor = colors.tintHighlight,
                ),
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_reader_tafsir),
                contentDescription = stringResource(Res.string.study_tafsir_mode_toggle),
                modifier = Modifier.size(26.dp).mirroredInRtl(),
            )
        }
    }
}

/** Horizontal inset of the slider track, measured on Ayah (about 64 dp on each side). */
private val SliderInset = 64.dp

/**
 * The slider's preview of [page]: the names of its surahs over «الصفحة ٥٠ · الجزء ٣». A page holding several
 * surahs names them all («البلد · الشمس · الليل»), shrinking the line to fit; without a [guide] the card names
 * the page alone, as before the guide existed.
 */
@Composable
private fun PagePreviewCard(
    page: Int,
    guide: PageGuide?,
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
        modifier =
            Modifier
                .padding(bottom = 8.dp)
                .width(264.dp)
                .heightIn(min = 72.dp)
                .background(colors.quranSecondaryBackground, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (surahNames.isEmpty()) {
            Text(text = pageLine, color = colors.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        } else {
            BasicText(
                text = surahNames.joinToString(SURAH_SEPARATOR),
                style =
                    TextStyle(
                        color = colors.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        // BasicText does not read the theme's text style (see AyWaBayanTheme), so it takes the
                        // direction of its text here as every other text of the app does.
                        textDirection = TextDirection.Content,
                    ),
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 18.sp),
            )
            Text(text = pageLine, color = colors.secondaryText, fontSize = 14.sp)
        }
    }
}

private const val SURAH_SEPARATOR = " · "

@Composable
private fun BarButton(
    icon: DrawableResource,
    label: StringResource,
    onClick: () -> Unit,
) {
    // 56 dp wide so the glyph centre sits 28 dp from the screen edge, like Ayah's toolbar items.
    IconButton(
        onClick = onClick,
        modifier = Modifier.width(BarHeight),
        colors = IconButtonDefaults.iconButtonColors(contentColor = AyWaBayanThemeTokens.colors.tint),
    ) {
        Icon(painterResource(icon), contentDescription = stringResource(label), modifier = Modifier.size(28.dp))
    }
}

/** Keeps taps on a bar from reaching the page below, where a tap toggles the bars. */
private fun Modifier.consumeTaps(): Modifier = pointerInput(Unit) { detectTapGestures {} }

private fun <T> barTween() = tween<T>(BAR_ANIMATION_MILLIS, easing = BarEasing)
