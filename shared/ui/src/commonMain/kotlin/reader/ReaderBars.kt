package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_reader_index
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.ic_settings
import com.haithamassoli.aywabayan.ui.resources.reader_open_index
import com.haithamassoli.aywabayan.ui.resources.reader_open_settings
import com.haithamassoli.aywabayan.ui.resources.reader_page_and_juz
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.search_open
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The bars slide over a stationary page. System bar insets are added outside this height. */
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
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(motion.defaultSpatialSpec()) { -it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { -it } + fadeOut(motion.defaultEffectsSpec()),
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
                        .height(BarHeight)
                        .padding(horizontal = 8.dp),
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
 * The page slider floats clear of the navigation bar. While dragging, a card above the slider names the
 * surahs, page and juz it would open, and a light tick is felt each time the thumb crosses into another surah.
 *
 * @param currentPage read only here, so that turning a page recomposes the slider and not the whole reader.
 * @param guide the surahs and juz of each page; while `null` (still loading, or unreadable) the card names
 *   the page only.
 */
@Composable
internal fun ReaderBottomBar(
    visible: Boolean,
    currentPage: () -> Int,
    autoScroll: AutoScroll?,
    guide: PageGuide?,
    onNavigateToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { it } + fadeOut(motion.defaultEffectsSpec()),
    ) {
        var previewPage by remember { mutableStateOf<Int?>(null) }
        val haptics = LocalHapticFeedback.current
        Column(
            modifier =
                Modifier
                    .windowInsetsPadding(WindowInsets.stableNavigationBars)
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            previewPage?.let { PagePreviewCard(it, guide) }
            HorizontalFloatingToolbar(
                expanded = true,
                modifier = Modifier.height(BarHeight).consumeTaps(),
                colors =
                    FloatingToolbarDefaults.standardFloatingToolbarColors(
                        toolbarContainerColor = AyWaBayanThemeTokens.colors.quranSecondaryBackground,
                    ),
                contentPadding = PaddingValues(horizontal = if (autoScroll == null) 24.dp else 12.dp),
                expandedShadowElevation = 3.dp,
            ) {
                if (autoScroll != null) {
                    AutoScrollControls(autoScroll)
                    if (autoScroll.playing) return@HorizontalFloatingToolbar
                }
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
                )
            }
        }
    }
}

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
                .background(colors.quranSecondaryBackground, MaterialTheme.shapes.extraLarge)
                .padding(horizontal = 16.dp, vertical = 8.dp),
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
                autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 18.sp),
            )
            Text(text = pageLine, color = colors.text, style = MaterialTheme.typography.bodyMedium)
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
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.iconButtonColors(contentColor = AyWaBayanThemeTokens.colors.tint),
    ) {
        Icon(painterResource(icon), contentDescription = stringResource(label), modifier = Modifier.size(24.dp))
    }
}

/** Keeps taps on a bar from reaching the page below, where a tap toggles the bars. */
internal fun Modifier.consumeTaps(): Modifier = pointerInput(Unit) { detectTapGestures {} }
