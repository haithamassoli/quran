package io.github.haithamassoli44.quran.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.ui.components.localizedNumber
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.ic_reader_index
import io.github.haithamassoli44.quran.ui.resources.ic_settings
import io.github.haithamassoli44.quran.ui.resources.reader_open_index
import io.github.haithamassoli44.quran.ui.resources.reader_open_settings
import io.github.haithamassoli44.quran.ui.resources.reader_page_number
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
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
private val BarHeight = 56.dp

/**
 * The top bar: [quranBars][io.github.haithamassoli44.quran.ui.theme.AyahColors.quranBars] behind the status
 * bar and a 56 dp row with the index button on the right and settings on the left, as in Ayah's Arabic UI.
 * Search and Today are not built yet.
 */
@Composable
internal fun ReaderTopBar(
    visible: Boolean,
    onOpenIndex: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(tween(BAR_ANIMATION_MILLIS, easing = BarEasing)) { -it } + fadeIn(barTween()),
        exit = slideOutVertically(tween(BAR_ANIMATION_MILLIS, easing = BarEasing)) { -it } + fadeOut(barTween()),
    ) {
        // Laid out left to right on purpose: the index button stays on the drawer's (right) side in every language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(QuranThemeTokens.colors.quranBars)
                        .consumeTaps()
                        .windowInsetsPadding(WindowInsets.stableStatusBars)
                        .height(BarHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarButton(Res.drawable.ic_settings, Res.string.reader_open_settings, onOpenSettings)
                Spacer(Modifier.weight(1f))
                BarButton(Res.drawable.ic_reader_index, Res.string.reader_open_index, onOpenIndex)
            }
        }
    }
}

/**
 * The bottom bar: a 56 dp row in `quranSecondaryBackground`, extended under the navigation bar, holding the
 * page slider. While the slider is dragged, a card above the bar names the page it would open.
 *
 * @param currentPage read only here, so that turning a page recomposes the slider and not the whole reader.
 */
@Composable
internal fun ReaderBottomBar(
    visible: Boolean,
    currentPage: () -> Int,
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
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            previewPage?.let { PagePreviewCard(it) }
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(QuranThemeTokens.colors.quranSecondaryBackground)
                        .consumeTaps()
                        .windowInsetsPadding(WindowInsets.stableNavigationBars)
                        .height(BarHeight)
                        .padding(horizontal = SliderInset),
                contentAlignment = Alignment.Center,
            ) {
                PageSlider(
                    page = currentPage(),
                    onPreview = { previewPage = it },
                    onPageSelected = onNavigateToPage,
                )
            }
        }
    }
}

/** Horizontal inset of the slider track, measured on Ayah (about 64 dp on each side). */
private val SliderInset = 64.dp

@Composable
private fun PagePreviewCard(page: Int) {
    val colors = QuranThemeTokens.colors
    Box(
        modifier =
            Modifier
                .padding(bottom = 8.dp)
                .width(264.dp)
                .height(72.dp)
                .background(colors.quranSecondaryBackground, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(Res.string.reader_page_number, localizedNumber(page)),
            color = colors.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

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
        colors = IconButtonDefaults.iconButtonColors(contentColor = QuranThemeTokens.colors.tint),
    ) {
        Icon(painterResource(icon), contentDescription = stringResource(label), modifier = Modifier.size(28.dp))
    }
}

/** Keeps taps on a bar from reaching the page below, where a tap toggles the bars. */
private fun Modifier.consumeTaps(): Modifier = pointerInput(Unit) { detectTapGestures {} }

private fun <T> barTween() = tween<T>(BAR_ANIMATION_MILLIS, easing = BarEasing)
