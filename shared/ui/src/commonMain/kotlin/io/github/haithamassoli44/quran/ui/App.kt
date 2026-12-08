package io.github.haithamassoli44.quran.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import io.github.haithamassoli44.quran.ui.navigation.QuranNavDisplay
import io.github.haithamassoli44.quran.ui.theme.QuranTheme
import io.github.haithamassoli44.quran.ui.theme.SystemAppearanceEffect
import io.github.haithamassoli44.quran.ui.theme.isDark
import org.koin.compose.viewmodel.koinViewModel

/**
 * Root of the app on every platform. Koin must have been started with
 * [io.github.haithamassoli44.quran.ui.di.initKoin] before this is composed.
 */
@Composable
fun App() {
    val viewModel = koinViewModel<AppViewModel>()
    val storedThemeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    // Until the stored choice has been read, follow the system rather than flash a theme the reader did not pick.
    val themeMode = storedThemeMode ?: ThemeMode.SYSTEM

    SystemAppearanceEffect(themeMode = themeMode, isDark = themeMode.isDark(isSystemInDarkTheme()))

    QuranTheme(themeMode) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (storedThemeMode != null) QuranNavDisplay()
        }
    }
}
