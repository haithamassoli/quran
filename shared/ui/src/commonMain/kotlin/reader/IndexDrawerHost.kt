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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

/**
 * Ayah's index drawer container: it slides in from the right edge because it belongs to the right-to-left mushaf,
 * is `min(screen width − 32 dp, 500 dp)` wide, flat, on a 60 % black scrim. Its edge towards the page keeps Material's
 * large rounded corners (Ayah's drawer is square) in line with the soft shapes of the rest of the app.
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
    BoxWithConstraints {
        val drawerWidth = minOf(maxWidth - 32.dp, 500.dp)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = gesturesEnabled,
                scrimColor = Color.Black.copy(alpha = 0.6f),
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
