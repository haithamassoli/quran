package io.github.haithamassoli44.quran.ui.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranTheme
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.designsystem.theme.SystemAppearanceEffect
import io.github.haithamassoli44.quran.ui.designsystem.theme.isDark
import io.github.haithamassoli44.quran.ui.navigation.QuranNavDisplay
import org.koin.compose.viewmodel.koinViewModel

/**
 * Root of the app on every platform. Koin must have been started with
 * [io.github.haithamassoli44.quran.ui.app.initKoin] before this is composed.
 *
 * The layout is right-to-left in every language: the mushaf is bound on the right, and the pager, drawer and
 * bars of the Ayah design are laid out around that.
 */
@Composable
fun App() {
    val viewModel = koinViewModel<AppViewModel>()
    val storedThemeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val blackBackground by viewModel.blackBackground.collectAsStateWithLifecycle()
    val packState by viewModel.packState.collectAsStateWithLifecycle()
    // Until the stored choice has been read, follow the system rather than flash a theme the reader did not pick.
    val themeMode = storedThemeMode ?: ThemeMode.SYSTEM

    SystemAppearanceEffect(themeMode = themeMode, isDark = themeMode.isDark(isSystemInDarkTheme()))

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        QuranTheme(themeMode, blackBackground = blackBackground) {
            Surface(modifier = Modifier.fillMaxSize(), color = QuranThemeTokens.colors.quranBackground) {
                if (storedThemeMode != null) {
                    PackGate(state = packState, onRetry = viewModel::retryPackInstall) {
                        QuranNavDisplay()
                    }
                }
            }
        }
    }
}
