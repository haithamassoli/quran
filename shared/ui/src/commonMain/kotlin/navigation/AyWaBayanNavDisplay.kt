package com.haithamassoli.aywabayan.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.backup.AfterRestore
import com.haithamassoli.aywabayan.ui.downloads.DownloadsScreen
import com.haithamassoli.aywabayan.ui.downloads.DownloadsTab
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningLink
import com.haithamassoli.aywabayan.ui.listening.ListeningScreen
import com.haithamassoli.aywabayan.ui.listening.RecitationCommand
import com.haithamassoli.aywabayan.ui.listening.performWhenReady
import com.haithamassoli.aywabayan.ui.reader.ReaderScreen
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.settings.RemindersScreen
import com.haithamassoli.aywabayan.ui.settings.SettingsScreen
import com.haithamassoli.aywabayan.ui.settings.restoreSection
import com.haithamassoli.aywabayan.ui.study.TafsirManagerScreen
import com.haithamassoli.aywabayan.ui.study.TafsirPickerScreen
import com.haithamassoli.aywabayan.ui.study.TafsirScreen
import com.haithamassoli.aywabayan.ui.tour.AppTour
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * The app's screens over the reader. A launch after the app went away on the listening screen opens it again
 * ([reopenListening]), over the reader that its back returns to; [onListeningChange] hears each time the screen
 * joins or leaves the back stack, whatever put it there (the mode menu, the docked player, the system's player).
 */
@Composable
internal fun AyWaBayanNavDisplay(
    reopenListening: Boolean,
    onListeningChange: (Boolean) -> Unit,
) {
    val start: Array<NavKey> = if (reopenListening) arrayOf(ReaderRoute(), ListeningRoute) else arrayOf(ReaderRoute())
    val backStack = rememberNavBackStack(navSavedStateConfiguration, *start)
    val listeningChange by rememberUpdatedState(onListeningChange)
    LaunchedEffect(backStack) { snapshotFlow { ListeningRoute in backStack }.collect { listeningChange(it) } }

    val openReminders by Reminders.openRequested.collectAsStateWithLifecycle()
    LaunchedEffect(openReminders) {
        if (openReminders) {
            if (backStack.lastOrNull() !is RemindersRoute) backStack.add(RemindersRoute())
            Reminders.consumeOpen()
        }
    }

    val openListening by ListeningLink.openRequested.collectAsStateWithLifecycle()
    LaunchedEffect(openListening) {
        if (openListening) {
            if (backStack.lastOrNull() != ListeningRoute) backStack.add(ListeningRoute)
            ListeningLink.consumeOpen()
        }
    }

    AppShortcutEffect(backStack)

    // Keep predictive back under platform control. For ordinary pushes and pops only the new
    // destination scales, so the printed page underneath stays still.
    val motion = MaterialTheme.motionScheme
    NavDisplay(
        transitionSpec = {
            val enter = scaleIn(motion.defaultSpatialSpec(), initialScale = ENTER_SCALE)
            (fadeIn(motion.defaultEffectsSpec()) + enter) togetherWith fadeOut(motion.fastEffectsSpec())
        },
        popTransitionSpec = {
            fadeIn(motion.defaultEffectsSpec()) togetherWith
                (fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.defaultSpatialSpec(), targetScale = ENTER_SCALE))
        },
        backStack = backStack,
        onBack = { backStack.pop() },
        // Scope saved state and view models to the back stack entry, so they are cleared when it is popped.
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider = appEntries(backStack),
    )
}

private fun appEntries(backStack: NavBackStack<NavKey>) =
    entryProvider<NavKey> {
        entry<ReaderRoute> { route ->
            ReaderScreen(
                initialPage = route.page,
                onOpenSettings = { section -> backStack.add(SettingsRoute(section?.name)) },
                onOpenTafsir = { key, source, annotation ->
                    backStack.add(TafsirRoute(key.surah, key.ayah, source, annotation))
                },
                onOpenTafsirPicker = { backStack.add(TafsirPickerRoute) },
                onOpenListening = { backStack.add(ListeningRoute) },
            )
        }
        entry<TafsirRoute> { route ->
            TafsirScreen(
                ayah = AyahKey(route.surah, route.ayah),
                onBack = { backStack.pop() },
                onOpenManager = { backStack.add(TafsirManagerRoute) },
                source = route.source,
                annotation = route.annotation,
            )
        }
        entry<TafsirPickerRoute> {
            TafsirPickerScreen(
                onBack = { backStack.pop() },
                onOpenManager = { backStack.add(TafsirManagerRoute) },
            )
        }
        entry<TafsirManagerRoute> {
            TafsirManagerScreen(
                onBack = { backStack.pop() },
                onOpenDownloads = { backStack.add(DownloadsRoute(tafsirs = true)) },
            )
        }
        entry<ListeningRoute> {
            ListeningScreen(onBack = { backStack.pop() }, onOpenDownloads = { backStack.add(DownloadsRoute()) })
        }
        entry<DownloadsRoute> { route ->
            DownloadsScreen(
                onBack = { backStack.pop() },
                initialTab = if (route.tafsirs) DownloadsTab.TAFSIRS else DownloadsTab.RECITATIONS,
            )
        }
        settingsEntries(backStack)
        entry<TourRoute> {
            AppTour(onClose = { backStack.pop() }, replay = true)
        }
    }

private fun EntryProviderScope<NavKey>.settingsEntries(backStack: NavBackStack<NavKey>) {
    entry<SettingsRoute> { route ->
        SettingsScreen(
            onBack = { backStack.pop() },
            onOpenTour = { backStack.add(TourRoute) },
            onOpenReminders = { setting -> backStack.add(RemindersRoute(setting?.name)) },
            onOpenDownloads = { tafsirs -> backStack.add(DownloadsRoute(tafsirs)) },
            onRestore = { next -> backStack.openRestored(next) },
            initial = restoreSection(route.section),
        )
    }
    entry<RemindersRoute> { route ->
        RemindersScreen(
            onBack = { backStack.pop() },
            setting = SettingId.entries.firstOrNull { it.name == route.setting },
        )
    }
}

/**
 * Where an icon shortcut ([AppShortcuts]) leads. «استمع» opens the listening screen and resumes the recitation, as
 * the play button of a widget does; the others belong to the reader, so whatever screen is over it closes and
 * the reader takes the request (`ReaderShortcutEffect` in `ReaderShortcuts.kt`).
 */
@Composable
private fun AppShortcutEffect(backStack: NavBackStack<NavKey>) {
    val shortcut by AppShortcuts.request.collectAsStateWithLifecycle()
    val listening = koinInject<ListeningController>()
    // Not the effect's own scope: consuming the request restarts the effect, which must not cancel the play.
    val scope = rememberCoroutineScope()
    LaunchedEffect(shortcut) {
        val chosen = shortcut ?: return@LaunchedEffect
        if (chosen == AppShortcut.LISTEN) {
            if (backStack.lastOrNull() != ListeningRoute) backStack.add(ListeningRoute)
            scope.launch { listening.performWhenReady(RecitationCommand.PLAY) }
            AppShortcuts.consume(chosen)
        } else {
            while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        }
    }
}

/**
 * After a backup replaced the reader's data: a new reader on the imported last page in place of every screen, whose
 * view models still hold the data of before, with the downloads over it when the reader asked for them.
 */
private fun NavBackStack<NavKey>.openRestored(next: AfterRestore) {
    val generation = filterIsInstance<ReaderRoute>().maxOfOrNull { it.generation }?.plus(1) ?: 1
    clear()
    add(ReaderRoute(generation = generation))
    when (next) {
        AfterRestore.READER -> Unit
        AfterRestore.TAFSIR_DOWNLOADS -> add(DownloadsRoute(tafsirs = true))
        AfterRestore.RECITATION_DOWNLOADS -> add(DownloadsRoute())
    }
}

/** Removes the top entry, but never the start destination. */
private fun NavBackStack<NavKey>.pop() {
    if (size > 1) removeAt(lastIndex)
}

private const val ENTER_SCALE = 0.96f
