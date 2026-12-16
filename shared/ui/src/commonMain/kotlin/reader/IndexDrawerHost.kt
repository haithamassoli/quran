package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

/**
 * Ayah's index drawer container: it slides in from the right edge because it belongs to the right-to-left mushaf,
 * flat, over a scrim. Its edge towards the page keeps Material's large rounded corners (Ayah's drawer is square) in
 * line with the soft shapes of the rest of the app.
 *
 * Its width and scrim follow the window ([indexDrawerWidth], [indexDrawerScrim]). On one pane it is
 * `min(screen width − 32 dp, 500 dp)` wide on a 60 % black scrim, as in Ayah. On a window of two panes (an open
 * folding phone, a tablet or a phone on its side) it is the right pane: it ends at the spine, so its rounded edge
 * lies on the fold and nothing of it crosses it, and its scrim is light, so the page in the left pane stays
 * readable beside the index. A tap on that page still closes the drawer.
 *
 * The sheet adds no window insets: [drawerContent] pads itself for the status and navigation bars.
 *
 * Material's drawer opens from the start edge, so it runs in a right-to-left layout and hands the ambient
 * direction back to [drawerContent] and [content].
 *
 * @param gesturesEnabled edge swipes open the drawer only while the bars are shown, as in Ayah.
 */
@Composable
internal fun IndexDrawerHost(
    drawerState: DrawerState,
    gesturesEnabled: Boolean,
    drawerContent: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val ambientDirection = LocalLayoutDirection.current
    val shape = LocalWindowShape.current
    BoxWithConstraints {
        val drawerWidth = indexDrawerWidth(shape, maxWidth)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = gesturesEnabled,
                scrimColor = indexDrawerScrim(shape),
                drawerContent = {
                    ModalDrawerSheet(
                        drawerState = drawerState,
                        modifier = Modifier.width(drawerWidth),
                        drawerContainerColor = colors.groupedBackground,
                        drawerTonalElevation = 0.dp,
                        // The index content pads itself so that its top band and bottom bar run behind the bars.
                        windowInsets = WindowInsets(0),
                    ) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides ambientDirection,
                            content = drawerContent,
                        )
                    }
                },
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides ambientDirection, content = content)
            }
        }
    }
}

/**
 * The drawer's width in a host [available] wide that fills the window from its right edge. On two panes it runs from
 * the right edge to the spine, or to the right side of the hinge when the fold is a band: the reader and the drawer
 * fill the window edge to edge, so the window's coordinates are the host's.
 */
internal fun indexDrawerWidth(
    shape: WindowShape,
    available: Dp,
): Dp {
    val spine = shape.spine ?: return minOf(available - PhoneDrawerMargin, PhoneDrawerMaxWidth)
    val hinge =
        shape.fold
            ?.takeIf { it.vertical && it.center == spine }
            ?.bounds
            ?.right ?: spine
    return (shape.size.width - hinge).coerceIn(0.dp, available)
}

/**
 * The scrim under the drawer. Ayah's dark one on one pane, where the drawer hides most of the page anyway. On two
 * panes it lies on the page the reader keeps reading beside the index: light enough to read through, still enough
 * to say that a tap there closes the drawer.
 */
internal fun indexDrawerScrim(shape: WindowShape): Color =
    Color.Black.copy(alpha = if (shape.twoPanes) BESIDE_PAGE_SCRIM_ALPHA else PHONE_SCRIM_ALPHA)

private val PhoneDrawerMargin = 32.dp
private val PhoneDrawerMaxWidth = 500.dp
private const val PHONE_SCRIM_ALPHA = 0.6f
private const val BESIDE_PAGE_SCRIM_ALPHA = 0.16f
