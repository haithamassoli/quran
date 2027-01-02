package com.haithamassoli.aywabayan.ui.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.data.account.AccountRepository
import com.haithamassoli.aywabayan.data.account.AccountState
import com.haithamassoli.aywabayan.data.pack.DataPackState
import com.haithamassoli.aywabayan.data.settings.OrnamentStyle
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.account.AccountEffect
import com.haithamassoli.aywabayan.ui.designsystem.ProvideNotices
import com.haithamassoli.aywabayan.ui.designsystem.ProvideWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanTheme
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.SystemAppearanceEffect
import com.haithamassoli.aywabayan.ui.designsystem.theme.isDark
import com.haithamassoli.aywabayan.ui.hifz.PortionReminderEffect
import com.haithamassoli.aywabayan.ui.listening.RepeatedEffect
import com.haithamassoli.aywabayan.ui.navigation.AppShortcuts
import com.haithamassoli.aywabayan.ui.navigation.AppShortcutsEffect
import com.haithamassoli.aywabayan.ui.navigation.AyWaBayanNavDisplay
import com.haithamassoli.aywabayan.ui.navigation.WebLink
import com.haithamassoli.aywabayan.ui.navigation.startRoutes
import com.haithamassoli.aywabayan.ui.pack.StartupPrewarmEffect
import com.haithamassoli.aywabayan.ui.settings.AppUpdateEffect
import com.haithamassoli.aywabayan.ui.tour.AppTour
import com.haithamassoli.aywabayan.ui.widgets.ReadingWidgetsEffect
import com.haithamassoli.aywabayan.ui.wird.WirdCenterEffect
import kotlinx.coroutines.flow.first
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Root of the app on every platform. Koin must have been started with
 * [com.haithamassoli.aywabayan.ui.app.initKoin] before this is composed.
 *
 * The layout is right to left: the mushaf is bound on the right, and the pager, drawer and bars of the Ayah design
 * are laid out around that.
 */
@Composable
fun App() {
    val viewModel = koinViewModel<AppViewModel>()
    val storedThemeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val blackBackground by viewModel.blackBackground.collectAsStateWithLifecycle()
    val whiteBackground by viewModel.whiteBackground.collectAsStateWithLifecycle()
    val creamBackground by viewModel.creamBackground.collectAsStateWithLifecycle()
    val ornaments by viewModel.ornamentStyle.collectAsStateWithLifecycle()
    val packState by viewModel.packState.collectAsStateWithLifecycle()
    // Until the stored choice has been read, follow the system rather than flash a theme the reader did not pick.
    val themeMode = storedThemeMode ?: ThemeMode.SYSTEM

    SystemAppearanceEffect(themeMode = themeMode, isDark = themeMode.isDark(isSystemInDarkTheme()))
    AppShortcutsEffect()
    ReadingWidgetsEffect()
    PortionReminderEffect()
    WirdCenterEffect()
    AccountEffect()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ProvideWindowShape {
            AyWaBayanTheme(
                themeMode,
                blackBackground,
                whiteBackground,
                ornaments ?: OrnamentStyle.Default,
                creamBackground,
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = AyWaBayanThemeTokens.colors.quranBackground) {
                    if (storedThemeMode != null && ornaments != null) {
                        AppContent(packState)
                    }
                }
            }
        }
    }
}

/** The tour on the first launch, then the reader, once the pack is in place ([firstScreen]). */
@Composable
private fun AppContent(
    packState: DataPackState,
    viewModel: AppViewModel = koinViewModel(),
) {
    val completed by viewModel.tourCompleted.collectAsStateWithLifecycle()
    StartupPrewarmEffect(packState, opensOnReader = completed?.let { !viewModel.reopenListening })
    // Someone who opened a shared ayah sees the ayah first: the tour waits for the next launch.
    var cameByLink by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        AppShortcuts.request.first { it is WebLink }
        cameByLink = true
    }
    // The tour ended on «لديك حساب؟»: the reader opens under the account's settings.
    var signsIn by rememberSaveable { mutableStateOf(false) }
    val account by koinInject<AccountRepository>().state.collectAsStateWithLifecycle()
    when (firstScreen(packState, completed, cameByLink)) {
        FirstScreen.NONE -> {}

        FirstScreen.TOUR -> {
            AppTour(
                onClose = viewModel::completeTour,
                onSignIn =
                    {
                        signsIn = true
                        viewModel.completeTour()
                    }.takeIf { account == AccountState.SignedOut },
            )
        }

        FirstScreen.APP -> {
            PackGate(state = packState, onRetry = viewModel::retryPackInstall) {
                ProvideNotices {
                    AyWaBayanNavDisplay(
                        start = startRoutes(viewModel.reopenListening, signsIn),
                        listeningScreen = viewModel.listeningScreen,
                        newsDue = viewModel.newsDue,
                        onNewsClose = viewModel::seeNews,
                    )
                    AppUpdateEffect()
                    RepeatedEffect()
                }
            }
        }
    }
}
