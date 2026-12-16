package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_index
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.ic_settings
import com.haithamassoli.aywabayan.ui.resources.reader_open_index
import com.haithamassoli.aywabayan.ui.resources.reader_open_settings
import com.haithamassoli.aywabayan.ui.resources.search_open
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The bars slide over a stationary page. System bar insets are added outside this height. */
internal val BarHeight = 56.dp

/** How far the top bar reaches below the status bar: nothing where it stands in the [VerticalBar] instead. */
internal val topBarHeight: Dp
    @Composable get() = if (systemVerticalBar == null) BarHeight else 0.dp

/**
 * The top bar: [quranBars][com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors.quranBars] behind the status
 * bar and a 56 dp row with the index at the right edge, on the side its drawer comes from, the mode beside it, and
 * settings then search from the left. What is used while reading is in the [ReaderBottomBar], under the thumb.
 *
 * Where the system puts an app's bars in a [VerticalBar] (the iPhone Duo), the same buttons stand in it instead, in
 * a column under the status bar: [ReaderSideBar].
 *
 * @param title the mode on the right; in the tafsir mode also the chosen tafsirs. Its parameter says whether it
 *   stands in the vertical bar, where it has only the room of a button.
 */
@Composable
internal fun ReaderTopBar(
    visible: Boolean,
    onOpenIndex: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    title: (@Composable (vertical: Boolean) -> Unit)? = null,
) {
    systemVerticalBar?.let { bar ->
        ReaderSideBar(bar, visible, onOpenIndex, onOpenSearch, onOpenSettings, title, modifier)
        return
    }
    val ambientDirection = LocalLayoutDirection.current
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(motion.defaultSpatialSpec()) { -it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { -it } + fadeOut(motion.defaultEffectsSpec()),
    ) {
        // Laid out left to right on purpose: the index and the mode stay on the drawer's (right) side.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(AyWaBayanThemeTokens.colors.quranBars)
                        .consumeTaps()
                        .windowInsetsPadding(WindowInsets.stableStatusBars)
                        // The background runs to the edges; the buttons keep clear of a notch or a sensor housing
                        // at a side, where the index would sit under the iPhone Duo's status bar.
                        .windowInsetsPadding(WindowInsets.screenSides)
                        .height(BarHeight)
                        .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarButton(Res.drawable.ic_settings, Res.string.reader_open_settings, onOpenSettings)
                BarButton(Res.drawable.ic_search, Res.string.search_open, onOpenSearch)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    // The title is text: it gets the app's direction back from the left-to-right row.
                    CompositionLocalProvider(LocalLayoutDirection provides ambientDirection) { title?.invoke(false) }
                }
                BarButton(Res.drawable.ic_index, Res.string.reader_open_index, onOpenIndex)
            }
        }
    }
}

/**
 * The top bar standing in the [VerticalBar]: the strip at the edge, which the status bar already keeps from the page,
 * takes the bar's colour, and under the status bar the buttons stand in a column in the order the top bar gives them
 * from the right: the index, the mode, search and settings. The page then keeps its whole height. The column scrolls
 * where the strip is too short for it.
 */
@Composable
private fun ReaderSideBar(
    bar: VerticalBar,
    visible: Boolean,
    onOpenIndex: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    title: (@Composable (vertical: Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val window = LocalWindowInfo.current.containerDpSize
    val right = bar.left + bar.width / 2 > window.width / 2
    // The strip is the side the safe area keeps for the status bar, which is wider than the bar's own buttons.
    val side =
        with(LocalDensity.current) {
            val sides = WindowInsets.screenSides
            (if (right) sides.getRight(this, LayoutDirection.Ltr) else sides.getLeft(this, LayoutDirection.Ltr)).toDp()
        }
    val strip = maxOf(side, if (right) window.width - bar.left else bar.left + bar.width)
    val motion = MaterialTheme.motionScheme
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            // The reader is laid out right to left: the strip is placed by the side of the screen it is on.
            modifier =
                Modifier
                    .align(
                        if (right) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft,
                    ).fillMaxHeight()
                    .width(strip),
            enter =
                slideInHorizontally(motion.defaultSpatialSpec()) { if (right) it else -it } +
                    fadeIn(motion.defaultEffectsSpec()),
            exit =
                slideOutHorizontally(motion.defaultSpatialSpec()) { if (right) it else -it } +
                    fadeOut(motion.defaultEffectsSpec()),
        ) {
            Box(Modifier.fillMaxSize().background(AyWaBayanThemeTokens.colors.quranBars).consumeTaps()) {
                Column(
                    Modifier
                        .align(AbsoluteAlignment.TopLeft)
                        .absoluteOffset(x = if (right) bar.left - (window.width - strip) else bar.left, y = bar.top)
                        .width(bar.width)
                        .height(bar.bottom - bar.top)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BarButton(Res.drawable.ic_index, Res.string.reader_open_index, onOpenIndex)
                    title?.invoke(true)
                    BarButton(Res.drawable.ic_search, Res.string.search_open, onOpenSearch)
                    BarButton(Res.drawable.ic_settings, Res.string.reader_open_settings, onOpenSettings)
                }
            }
        }
    }
}

@Composable
internal fun BarButton(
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
