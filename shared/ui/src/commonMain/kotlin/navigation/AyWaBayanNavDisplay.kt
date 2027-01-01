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
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.radio.RadioSection
import com.haithamassoli.aywabayan.ui.app.LentSession
import com.haithamassoli.aywabayan.ui.backup.AfterRestore
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.downloads.DownloadsScreen
import com.haithamassoli.aywabayan.ui.downloads.DownloadsTab
import com.haithamassoli.aywabayan.ui.hifz.GoalScreen
import com.haithamassoli.aywabayan.ui.hifz.HifzDoors
import com.haithamassoli.aywabayan.ui.hifz.HifzScreen
import com.haithamassoli.aywabayan.ui.hifz.HifzSection
import com.haithamassoli.aywabayan.ui.hifz.KnownPicks
import com.haithamassoli.aywabayan.ui.hifz.KnownScreen
import com.haithamassoli.aywabayan.ui.hifz.PlanScreen
import com.haithamassoli.aywabayan.ui.hifz.SimilarPages
import com.haithamassoli.aywabayan.ui.hifz.StartScreen
import com.haithamassoli.aywabayan.ui.hifz.TestBuilder
import com.haithamassoli.aywabayan.ui.hifz.TestScreen
import com.haithamassoli.aywabayan.ui.hifz.TimeScreen
import com.haithamassoli.aywabayan.ui.hifz.questionAfter
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningLink
import com.haithamassoli.aywabayan.ui.listening.ListeningScreen
import com.haithamassoli.aywabayan.ui.listening.ListeningSheet
import com.haithamassoli.aywabayan.ui.listening.RecitationCommand
import com.haithamassoli.aywabayan.ui.listening.performWhenReady
import com.haithamassoli.aywabayan.ui.progress.ProgressScreen
import com.haithamassoli.aywabayan.ui.progress.ReportScreen
import com.haithamassoli.aywabayan.ui.radio.RadioDoors
import com.haithamassoli.aywabayan.ui.radio.RadioListScreen
import com.haithamassoli.aywabayan.ui.radio.RadioListing
import com.haithamassoli.aywabayan.ui.radio.RadioPlayerScreen
import com.haithamassoli.aywabayan.ui.radio.RadioScreen
import com.haithamassoli.aywabayan.ui.reader.ReaderScreen
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.search.TafsirSearchDestinations
import com.haithamassoli.aywabayan.ui.settings.RemindersPage
import com.haithamassoli.aywabayan.ui.settings.RemindersPageScreen
import com.haithamassoli.aywabayan.ui.settings.RemindersScreen
import com.haithamassoli.aywabayan.ui.settings.ReviewRestEffect
import com.haithamassoli.aywabayan.ui.settings.SettingsDoors
import com.haithamassoli.aywabayan.ui.settings.SettingsScreen
import com.haithamassoli.aywabayan.ui.settings.WidgetsScreen
import com.haithamassoli.aywabayan.ui.settings.page
import com.haithamassoli.aywabayan.ui.settings.restoreSection
import com.haithamassoli.aywabayan.ui.settings.restoreSetting
import com.haithamassoli.aywabayan.ui.study.TafsirManagerScreen
import com.haithamassoli.aywabayan.ui.study.TafsirPickerScreen
import com.haithamassoli.aywabayan.ui.study.TafsirScreen
import com.haithamassoli.aywabayan.ui.tour.AppTour
import com.haithamassoli.aywabayan.ui.tour.NewsEffect
import com.haithamassoli.aywabayan.ui.wird.WirdAddScreen
import com.haithamassoli.aywabayan.ui.wird.WirdCenter
import com.haithamassoli.aywabayan.ui.wird.WirdCustomScreen
import com.haithamassoli.aywabayan.ui.wird.WirdDoors
import com.haithamassoli.aywabayan.ui.wird.WirdOne
import com.haithamassoli.aywabayan.ui.wird.WirdPlansScreen
import com.haithamassoli.aywabayan.ui.wird.WirdScreen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * The app's screens over the reader, [start] ([startRoutes]) at first; [listeningScreen] hears each time the listening
 * screen joins or leaves the back stack, whatever put it there (the mode menu, the docked player, the system's player).
 *
 * @param newsDue «ما الجديد» shows once over the mushaf ([NewsEffect]).
 */
@Composable
internal fun AyWaBayanNavDisplay(
    start: List<Route>,
    listeningScreen: LentSession,
    newsDue: Boolean,
    onNewsClose: () -> Unit,
) {
    val backStack = rememberNavBackStack(navSavedStateConfiguration, *start.toTypedArray())
    LaunchedEffect(backStack, listeningScreen) {
        snapshotFlow { backStack.any { it is ListeningRoute } }.collect(listeningScreen::onChange)
    }

    val openReminders by Reminders.openRequested.collectAsStateWithLifecycle()
    LaunchedEffect(openReminders) {
        if (openReminders) {
            backStack.openHub(RemindersRoute())
            Reminders.consumeOpen()
        }
    }

    val openListening by ListeningLink.openRequested.collectAsStateWithLifecycle()
    LaunchedEffect(openListening) {
        if (openListening) {
            backStack.openListening()
            ListeningLink.consumeOpen()
        }
    }

    AppShortcutEffect(backStack, listeningScreen)
    LeftPageEffect(backStack)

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
    NewsEffect(newsDue, atMushaf = { backStack.size == 1 }, onClose = onNewsClose, onOpen = backStack::open)
}

/**
 * The settings, «تقدّمي» and the two hubs are out of the reading: the store's review prompt a reading earned may show
 * there.
 */
@Composable
private fun LeftPageEffect(backStack: NavBackStack<NavKey>) {
    val top = backStack.lastOrNull()
    val resting = top is SettingsRoute || top is ProgressRoute || top is HifzRoute || top is WirdRoute
    ReviewRestEffect(resting)
}

private fun appEntries(backStack: NavBackStack<NavKey>) =
    entryProvider<NavKey> {
        entry<ReaderRoute> {
            ReaderScreen(
                onOpenSettings = { section -> backStack.add(SettingsRoute(section?.name)) },
                onOpenTafsir = { key, source, annotation ->
                    backStack.add(TafsirRoute(key.surah, key.ayah, source, annotation))
                },
                tafsirSearch =
                    TafsirSearchDestinations(
                        match = {
                            val route =
                                TafsirRoute(it.ayah.surah, it.ayah.ayah, it.book.slug, segment = it.snippet.segment)
                            backStack.add(route)
                        },
                        manager = { backStack.add(TafsirManagerRoute) },
                    ),
                onOpenTafsirPicker = { backStack.add(TafsirPickerRoute) },
                onOpenListening = { backStack.add(ListeningRoute()) },
                onOpenHifz = { tests -> backStack.openHub(HifzRoute(tests)) },
                onOpenWird = { backStack.openHub(WirdRoute()) },
            )
        }
        entry<TafsirRoute> { route ->
            TafsirScreen(
                ayah = AyahKey(route.surah, route.ayah),
                onBack = { backStack.pop() },
                onOpenManager = { backStack.add(TafsirManagerRoute) },
                source = route.source,
                annotation = route.annotation,
                segment = route.segment,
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
        listeningEntries(backStack)
        settingsEntries(backStack)
        hifzEntries(backStack)
        wirdEntries(backStack)
        entry<TourRoute> {
            AppTour(onClose = { backStack.pop() }, replay = true)
        }
    }

private fun EntryProviderScope<NavKey>.listeningEntries(backStack: NavBackStack<NavKey>) {
    entry<ListeningRoute> { route ->
        ListeningScreen(
            onBack = { backStack.pop() },
            onOpenDownloads = { backStack.add(DownloadsRoute()) },
            onOpenRadio = { backStack.add(RadioRoute) },
            onOpenTafsir = { backStack.add(TafsirRoute(it.surah, it.ayah)) },
            first =
                when {
                    route.voice -> ListeningSheet.VOICE
                    route.speed -> ListeningSheet.SPEED
                    else -> null
                },
        )
    }
    val radio =
        RadioDoors(
            back = { backStack.pop() },
            list = {
                val section = (it as? RadioListing.Section)?.section?.name
                backStack.add(RadioListRoute(section, search = it == RadioListing.Search))
            },
            player = { if (backStack.lastOrNull() != RadioPlayerRoute) backStack.add(RadioPlayerRoute) },
        )
    entry<RadioRoute> { RadioScreen(radio) }
    entry<RadioListRoute> { route ->
        val section = RadioSection.entries.find { it.name == route.section }
        val listing =
            when {
                section != null -> RadioListing.Section(section)
                route.search -> RadioListing.Search
                else -> RadioListing.Favorites
            }
        RadioListScreen(listing, radio)
    }
    entry<RadioPlayerRoute> { RadioPlayerScreen(radio.back) }
    entry<DownloadsRoute> { route ->
        DownloadsScreen(
            onBack = { backStack.pop() },
            initialTab = if (route.tafsirs) DownloadsTab.TAFSIRS else DownloadsTab.RECITATIONS,
        )
    }
}

private fun EntryProviderScope<NavKey>.settingsEntries(backStack: NavBackStack<NavKey>) {
    val doors = SettingsDoors(back = { backStack.pop() }, open = backStack::open, restore = backStack::openRestored)
    entry<SettingsRoute> { route ->
        SettingsScreen(doors, initial = restoreSection(route.section))
    }
    entry<RemindersRoute> { route ->
        val setting = restoreSetting(route.setting)
        val page = RemindersPage.entries.firstOrNull { it.name == route.page } ?: setting?.page
        if (page == null) RemindersScreen(doors, setting) else RemindersPageScreen(page, doors.back, setting)
    }
    entry<WidgetsRoute> { route -> WidgetsScreen(doors.back, restoreSetting(route.setting)) }
    entry<ProgressRoute> { ProgressScreen(doors.back, doors.open) }
    entry<ProgressReportRoute> { ReportScreen(doors.back) }
}

private fun EntryProviderScope<NavKey>.hifzEntries(backStack: NavBackStack<NavKey>) {
    val doors = HifzDoors(back = { backStack.pop() }, open = { backStack.add(it) }, read = { AppShortcuts.open(it.id) })
    entry<HifzRoute> { route ->
        val first =
            when {
                route.tests -> HifzSection.TESTS
                route.progress -> HifzSection.PROGRESS
                else -> HifzSection.TODAY
            }
        HifzScreen(doors, first)
    }
    entry<HifzStartRoute> { StartScreen(doors.back) { backStack.add(questionAfter(it)) } }
    entry<HifzKnownRoute> { route ->
        KnownScreen(route.path, doors.back, { picks ->
            route.path?.let { backStack.add(HifzTimeRoute(it, picks.encoded())) }
        })
    }
    entry<HifzTimeRoute> { route ->
        TimeScreen(route.path, KnownPicks.decoded(route.picks), doors.back, onBegin = backStack::openBegunHifz)
    }
    entry<HifzPlanRoute> {
        PlanScreen(
            doors.back,
            openGoal = { backStack.add(HifzGoalRoute()) },
            openKnown = { backStack.add(HifzKnownRoute()) },
            startAgain = { backStack.add(HifzStartRoute) },
        )
    }
    entry<HifzGoalRoute> { route ->
        GoalScreen(
            route.template,
            doors.back,
            saved = if (route.template == null) doors.back else backStack::openAimedHifz,
        )
    }
    entry<HifzTestSetupRoute> { route ->
        TestBuilder(route.kind, route.saved, doors.back, start = { backStack[backStack.lastIndex] = HifzTestRoute(it) })
    }
    entry<HifzSimilarRoute> { route -> SimilarPages(route.surah, doors) }
    entry<HifzTestRoute> { route ->
        TestScreen(route.spec, doors, next = { backStack[backStack.lastIndex] = HifzTestRoute(it) })
    }
}

private fun EntryProviderScope<NavKey>.wirdEntries(backStack: NavBackStack<NavKey>) {
    val doors =
        WirdDoors(
            back = { backStack.pop() },
            open = { backStack.add(it) },
            read = { AppShortcuts.open(it.id) },
            hifz = { backStack.openHub(HifzRoute()) },
            aimed = backStack::openAimedHifz,
            made = { while (backStack.last().run { this is WirdAddRoute || this is WirdCustomRoute }) backStack.pop() },
        )
    entry<WirdRoute> { route -> WirdScreen(doors, route.progress) }
    entry<WirdPlansRoute> { WirdPlansScreen(doors) }
    entry<WirdAddRoute> { WirdAddScreen(doors) }
    entry<WirdCustomRoute> { route ->
        WirdCustomScreen(doors, template = route.template, at = route.at, remind = route.remind)
    }
    entry<WirdEditRoute> { route -> WirdCustomScreen(doors, WirdOne(route.kind, route.surah)) }
}

/**
 * Where an icon shortcut ([AppShortcuts]) leads. «استمع» opens the listening screen and resumes the recitation, as
 * the play button of a widget does, «حفظي» and «وردي» their hubs; an address of the site for the listening mode opens
 * that screen without a sound, on its ayah. «تابع ختمتي» becomes the link to the page the khatma is on by now. The
 * others belong to the reader, so whatever screen is over it closes and the reader takes the request
 * (`ReaderShortcutEffect` in `ReaderShortcuts.kt`).
 */
@Composable
private fun AppShortcutEffect(
    backStack: NavBackStack<NavKey>,
    listeningScreen: LentSession,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val listening = koinInject<ListeningController>()
    val wird = koinInject<WirdCenter>()
    val logger = koinInject<Logger>()
    // Not the effect's own scope: the next request, or the app going to the background, must not cancel the play.
    val scope = rememberCoroutineScope()

    suspend fun take(chosen: AppLink) {
        when (chosen) {
            is WebLink if chosen.listens -> {
                if (backStack.none { it is ListeningRoute }) listeningScreen.lend()
                backStack.openListening()
                scope.launch { listening.cue(chosen.link.place.start, chosen.link.reciter?.let(Reciters::find)) }
                AppShortcuts.consume(chosen)
            }

            AppShortcut.LISTEN -> {
                backStack.openListening()
                scope.launch { listening.performWhenReady(RecitationCommand.PLAY) }
                AppShortcuts.consume(chosen)
            }

            AppShortcut.DAILY -> {
                backStack.openHub(HifzRoute())
                AppShortcuts.consume(chosen)
            }

            AppShortcut.WIRD -> {
                backStack.openHub(WirdRoute())
                AppShortcuts.consume(chosen)
            }

            AppShortcut.KHATMA, is WirdGoLink -> {
                val to = logger.loadOrNull("where the wird goes on") { wird.leads(chosen) }
                // Without that wird any more, on a shortcut or a widget kept from before, «وردي» shows what there is.
                AppShortcuts.lead(chosen, to = to ?: AppShortcut.WIRD)
            }

            WirdAddLink -> {
                backStack.openHub(WirdRoute())
                backStack.add(WirdAddRoute)
                AppShortcuts.consume(chosen)
            }

            else -> {
                while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
            }
        }
    }
    // The requests themselves and not a state of them: the page of a khatma takes a moment to find, and the same
    // shortcut chosen again after the app left meanwhile would look like no change.
    LaunchedEffect(backStack, listeningScreen, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            AppShortcuts.request.filterNotNull().collectLatest { take(it) }
        }
    }
}

/** The place [link] goes on from by now; `null` when its wird is given up or done. */
private suspend fun WirdCenter.leads(link: AppLink): AppLink? =
    if (link is WirdGoLink) goOn(link.wird) else khatmaPage()?.let { WirdReadLink(it) }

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

private const val ENTER_SCALE = 0.96f
