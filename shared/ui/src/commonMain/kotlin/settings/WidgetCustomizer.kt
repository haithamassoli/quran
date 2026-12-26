package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.app.AppViewModel
import com.haithamassoli.aywabayan.ui.designsystem.ProvideWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanTheme
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import org.koin.compose.viewmodel.koinViewModel

/**
 * The sheet of [widget] alone, in the theme of the app, over the home screen: what a long press on a placed widget opens
 * on Android. [onDone] once the reader closed it.
 */
@Composable
fun WidgetCustomizer(
    widget: HomeWidget,
    onDone: () -> Unit,
) {
    val app = koinViewModel<AppViewModel>()
    val themeMode by app.themeMode.collectAsStateWithLifecycle()
    val ornaments by app.ornamentStyle.collectAsStateWithLifecycle()
    val black by app.blackBackground.collectAsStateWithLifecycle()
    val white by app.whiteBackground.collectAsStateWithLifecycle()
    val cream by app.creamBackground.collectAsStateWithLifecycle()
    // Nothing for the moment it takes to read them, rather than a sheet that changes its colours as it opens.
    val mode = themeMode ?: return
    val style = ornaments ?: return
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ProvideWindowShape {
            AyWaBayanTheme(mode, black, white, style, cream) {
                WidgetSheet(widget, rememberPrayerDays(settings), adder = null, onDismiss = onDone)
            }
        }
    }
}
