package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.edgedBelow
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

/**
 * The top bar: [quranBars][com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors.quranBars] behind the status
 * bar and a 56 dp row with the index at the right edge, on the side its drawer comes from, the mode beside it, and
 * settings then search from the left. What is used while reading is in the [ReaderBottomBar], under the thumb.
 *
 * @param title the mode on the right; in the tafsir mode also the chosen tafsirs.
 */
@Composable
internal fun ReaderTopBar(
    visible: Boolean,
    onOpenIndex: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
) {
    BarVisibility(visible, modifier, fromTop = true) {
        TopBarRow(
            onOpenIndex,
            onOpenSearch,
            onOpenSettings,
            Modifier
                .fillMaxWidth()
                .background(AyWaBayanThemeTokens.colors.quranBars)
                .edgedBelow()
                .consumeTaps()
                .windowInsetsPadding(WindowInsets.stableStatusBars),
            title,
        )
    }
}

/** Slides in from the foot of the screen, or [fromTop] from its head, and out to it. */
@Composable
internal fun BarVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    fromTop: Boolean = false,
    content: @Composable () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val side = if (fromTop) -1 else 1
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(motion.defaultSpatialSpec()) { side * it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { side * it } + fadeOut(motion.defaultEffectsSpec()),
    ) { content() }
}

/**
 * The items of the top bar in one 56 dp row, also where there is no top bar: in the toolbar of the tabletop pose
 * ([ReaderChrome.TABLETOP]).
 */
@Composable
internal fun TopBarRow(
    onOpenIndex: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
) {
    val ambientDirection = LocalLayoutDirection.current
    // Laid out left to right on purpose: the index and the mode stay on the drawer's (right) side.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.height(BarHeight).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarButton(Res.drawable.ic_settings, Res.string.reader_open_settings, onOpenSettings)
            BarButton(Res.drawable.ic_search, Res.string.search_open, onOpenSearch)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                // The title is text: it gets the app's direction back from the left-to-right row.
                CompositionLocalProvider(LocalLayoutDirection provides ambientDirection) { title() }
            }
            BarButton(Res.drawable.ic_index, Res.string.reader_open_index, onOpenIndex)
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
