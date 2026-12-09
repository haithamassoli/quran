package io.github.haithamassoli44.quran.ui.reader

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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens

/**
 * Ayah's index drawer container: it slides in from the right edge whatever the UI language, because it belongs
 * to the right-to-left mushaf, is `min(screen width − 32 dp, 500 dp)` wide, flat, on a 60 % black scrim.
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
    val colors = QuranThemeTokens.colors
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
                        drawerShape = RectangleShape,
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
