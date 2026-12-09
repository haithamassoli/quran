package io.github.haithamassoli44.quran.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.ui.reader.ReaderScreen
import io.github.haithamassoli44.quran.ui.settings.SettingsScreen
import io.github.haithamassoli44.quran.ui.study.TafsirScreen

@Composable
internal fun QuranNavDisplay() {
    val backStack = rememberNavBackStack(navSavedStateConfiguration, ReaderRoute())

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.pop() },
        // Scope saved state and view models to the back stack entry, so they are cleared when it is popped.
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                entry<ReaderRoute> { route ->
                    ReaderScreen(
                        initialPage = route.page,
                        onOpenSettings = { backStack.add(SettingsRoute) },
                        onOpenTafsir = { key -> backStack.add(TafsirRoute(key.surah, key.ayah)) },
                    )
                }
                entry<TafsirRoute> { route ->
                    TafsirScreen(ayah = AyahKey(route.surah, route.ayah), onBack = { backStack.pop() })
                }
                entry<SettingsRoute> {
                    SettingsScreen(onBack = { backStack.pop() })
                }
            },
    )
}

/** Removes the top entry, but never the start destination. */
private fun NavBackStack<NavKey>.pop() {
    if (size > 1) removeAt(lastIndex)
}
