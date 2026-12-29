package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.core.settings.SettingsPlace
import com.haithamassoli.aywabayan.core.settings.SettingsSearch
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.core.settings.SettingsTarget
import com.haithamassoli.aywabayan.data.account.AccountRepository
import com.haithamassoli.aywabayan.data.account.AccountState
import com.haithamassoli.aywabayan.ui.backup.BackupViewModel
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.SystemBack
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedTopBar
import com.haithamassoli.aywabayan.ui.designsystem.components.ListSearchField
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.DownloadsRoute
import com.haithamassoli.aywabayan.ui.navigation.RemindersRoute
import com.haithamassoli.aywabayan.ui.navigation.Route
import com.haithamassoli.aywabayan.ui.navigation.WidgetsRoute
import com.haithamassoli.aywabayan.ui.progress.ProgressCard
import com.haithamassoli.aywabayan.ui.reader.doNotDisturbHost
import com.haithamassoli.aywabayan.ui.reader.offersCompactSpread
import com.haithamassoli.aywabayan.ui.reader.vibrationAvailable
import com.haithamassoli.aywabayan.ui.reader.volumeButtonsAvailable
import com.haithamassoli.aywabayan.ui.reminders.ActivityAccess
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.settings_search
import com.haithamassoli.aywabayan.ui.resources.settings_search_hint
import com.haithamassoli.aywabayan.ui.resources.settings_title
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.rememberResourceEnvironment
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Settings is a short directory of sections under a search, and the rows of each section on a page of its own. It
 * takes the shape of the window. Where the window has no spine (a phone held upright, the cover screen of a folding
 * phone, a tablet held upright) a section replaces the directory, and back returns to it, each kept to a readable
 * width. Where it has one (an open folding phone, a tablet or a large phone held sideways) the two stand side by
 * side ([SettingsListDetail]).
 *
 * The open section is saved by name, so it survives rotation and folding. What the reader searched for stays too:
 * back from a result returns to the results.
 *
 * @param initial the section a shortcut opened, from which back leaves Settings.
 */
@Composable
internal fun SettingsScreen(
    doors: SettingsDoors,
    initial: SettingsSection? = null,
) {
    var opened by rememberSaveable { mutableStateOf(initial?.name) }
    val section = restoreSection(opened)
    val panes = LocalWindowShape.current.panes
    val query = rememberTextFieldState()
    val reveal = remember { SettingsReveal() }
    val directory = rememberScrollState()
    val focus = LocalFocusManager.current

    fun open(target: SettingsTarget) {
        // The keyboard would cover the row the search leads to.
        focus.clearFocus()
        val screen = target.screen()
        if (screen != null) {
            doors.open(screen)
        } else {
            val setting = target as? SettingId
            reveal.target = setting
            opened = (setting?.section ?: target).name
        }
    }

    // The best match is at the top, and the list may be scrolled when the next letter comes.
    LaunchedEffect(query, directory) {
        snapshotFlow { query.text.toString() }.drop(1).collect { directory.scrollTo(0) }
    }

    val step =
        backStep(
            page = panes == null && section != null && section != initial,
            searching = query.text.isNotEmpty() && (panes != null || section == null),
            closePage = { opened = null },
            clearSearch = query::clearText,
        )
    SystemBack(step)
    val back = step ?: doors.back

    val beside = section ?: DEFAULT_SECTION
    val list: @Composable () -> Unit = {
        DirectoryOrResults(query, beside.takeIf { panes != null }, ::open) {
            ProgressCard { route ->
                focus.clearFocus()
                doors.open(route)
            }
        }
    }
    val rows: @Composable (SettingsSection) -> Unit = { SectionRows(it, doors) }
    CompositionLocalProvider(LocalSettingsReveal provides reveal) {
        if (panes != null) {
            SettingsListDetail(
                panes,
                beside,
                back,
                directory,
                { SettingsSearchField(query) },
                list,
                rows,
            )
        } else {
            Crossfade(
                section,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "settings",
            ) { shown ->
                if (shown == null) {
                    SettingsPage(
                        stringResource(Res.string.settings_title),
                        back,
                        SINGLE_LIST_MAX_WIDTH,
                        directory,
                        header = { Box(Modifier.padding(horizontal = 16.dp)) { SettingsSearchField(query) } },
                    ) { list() }
                } else {
                    SettingsPage(stringResource(shown.title), back, SINGLE_LIST_MAX_WIDTH) { rows(shown) }
                }
            }
        }
    }
}

/** The screen this leads to when it is not on a page of Settings itself. */
private fun SettingsTarget.screen(): Route? {
    val setting = this as? SettingId
    return when (val place = setting?.section ?: this) {
        is SettingsPlace -> place.route
        SettingsSection.NOTIFICATIONS -> RemindersRoute(setting?.name)
        SettingsSection.WIDGETS -> WidgetsRoute(setting?.name)
        SettingsSection.DOWNLOADS -> DownloadsRoute(tafsirs = setting == SettingId.TAFSIR_DOWNLOADS)
        else -> null
    }
}

/** Back closes the page of a section, then empties the search. `null`: it leaves Settings. */
private fun backStep(
    page: Boolean,
    searching: Boolean,
    closePage: () -> Unit,
    clearSearch: () -> Unit,
): (() -> Unit)? =
    when {
        page -> closePage
        searching -> clearSearch
        else -> null
    }

@Composable
private fun SettingsSearchField(query: TextFieldState) {
    ListSearchField(
        query,
        label = stringResource(Res.string.settings_search),
        hint = stringResource(Res.string.settings_search_hint),
    )
}

/** The [head] over the sections, or what the search found as long as there is something in its field. */
@OptIn(ExperimentalResourceApi::class)
@Composable
private fun DirectoryOrResults(
    query: TextFieldState,
    chosen: SettingsSection?,
    onOpen: (SettingsTarget) -> Unit,
    head: @Composable () -> Unit,
) {
    val support = rememberSettingsSupport()
    val environment = rememberResourceEnvironment()
    val search by produceState<SettingsSearch<SettingsTarget>?>(null, support, environment) {
        value = withContext(Dispatchers.Default) { settingsSearch(support, environment) }
    }
    val typed = query.text.toString()
    if (typed.isBlank()) {
        Column(verticalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
            head()
            SettingsDirectory(support, chosen, onOpen)
        }
    } else {
        val results = remember(search, typed) { search?.find(typed) }
        // Null only until the strings are read, for a query restored with the screen.
        results?.let { SettingsResults(it, support.ios, onOpen) }
    }
}

@Composable
private fun rememberSettingsSupport(
    backup: BackupViewModel = koinViewModel(),
    settings: SettingsViewModel = koinViewModel(),
    accounts: AccountRepository = koinInject(),
): SettingsSupport {
    val ornaments by settings.ornamentStyle.collectAsStateWithLifecycle()
    val undo by backup.canUndo.collectAsStateWithLifecycle()
    val activities by Reminders.activities.access.collectAsStateWithLifecycle()
    val account by accounts.state.collectAsStateWithLifecycle()
    return SettingsSupport(
        ios = Reminders.isIos,
        volumeButtons = volumeButtonsAvailable(),
        doNotDisturb = doNotDisturbHost() != null,
        vibration = vibrationAvailable(),
        compactSpread = offersCompactSpread(LocalWindowShape.current),
        playerWidgets = HomeWidget.LISTENING_COVER.offered,
        liveActivities = activities != ActivityAccess.UNSUPPORTED,
        colouredPage = ornaments.coloursPage,
        appIcon = appIcons() != null,
        undo = undo,
        account = account != AccountState.Unavailable,
        signedIn = account is AccountState.SignedIn,
    )
}

/**
 * A page of settings under its title. The [header] stays in place under the title while the rows scroll. It gets the
 * whole width, for one that scrolls sideways to run to the edge, and keeps its own margins.
 */
@Composable
internal fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    maxContentWidth: Dp = Dp.Unspecified,
    scroll: ScrollState = rememberScrollState(),
    header: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Scaffold(
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        topBar = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GroupedTopBar(title, onBack)
                if (header != null) {
                    Box(
                        Modifier
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .widthIn(max = maxContentWidth)
                            .padding(bottom = 12.dp),
                    ) { header() }
                }
            }
        },
    ) { contentPadding ->
        // The whole width scrolls, also the margins either side of a list kept to [maxContentWidth].
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .verticalScroll(scroll),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = maxContentWidth)
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                content()
            }
        }
    }
}
