package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.backup.AfterRestore
import com.haithamassoli.aywabayan.ui.backup.BackupRows
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.offersCompactSpread
import com.haithamassoli.aywabayan.ui.reader.volumeButtonsAvailable
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.backup_title
import com.haithamassoli.aywabayan.ui.resources.downloads_category
import com.haithamassoli.aywabayan.ui.resources.downloads_summary
import com.haithamassoli.aywabayan.ui.resources.downloads_title
import com.haithamassoli.aywabayan.ui.resources.practice_category
import com.haithamassoli.aywabayan.ui.resources.reminders_category
import com.haithamassoli.aywabayan.ui.resources.reminders_summary
import com.haithamassoli.aywabayan.ui.resources.reminders_title
import com.haithamassoli.aywabayan.ui.resources.settings_about
import com.haithamassoli.aywabayan.ui.resources.settings_black_background
import com.haithamassoli.aywabayan.ui.resources.settings_black_background_summary
import com.haithamassoli.aywabayan.ui.resources.settings_category_interface
import com.haithamassoli.aywabayan.ui.resources.settings_category_other
import com.haithamassoli.aywabayan.ui.resources.settings_category_text
import com.haithamassoli.aywabayan.ui.resources.settings_compact_spread
import com.haithamassoli.aywabayan.ui.resources.settings_compact_spread_summary
import com.haithamassoli.aywabayan.ui.resources.settings_feedback
import com.haithamassoli.aywabayan.ui.resources.settings_feedback_summary
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake_summary
import com.haithamassoli.aywabayan.ui.resources.settings_rate_app
import com.haithamassoli.aywabayan.ui.resources.settings_rate_app_summary
import com.haithamassoli.aywabayan.ui.resources.settings_share_app
import com.haithamassoli.aywabayan.ui.resources.settings_share_app_summary
import com.haithamassoli.aywabayan.ui.resources.settings_theme
import com.haithamassoli.aywabayan.ui.resources.settings_title
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections_summary
import com.haithamassoli.aywabayan.ui.resources.settings_version
import com.haithamassoli.aywabayan.ui.resources.settings_vertical_scroll
import com.haithamassoli.aywabayan.ui.resources.settings_vertical_scroll_summary
import com.haithamassoli.aywabayan.ui.resources.settings_volume_buttons
import com.haithamassoli.aywabayan.ui.resources.settings_volume_buttons_summary
import com.haithamassoli.aywabayan.ui.resources.settings_white_background
import com.haithamassoli.aywabayan.ui.resources.settings_white_background_summary
import com.haithamassoli.aywabayan.ui.resources.theme_dark
import com.haithamassoli.aywabayan.ui.resources.theme_light
import com.haithamassoli.aywabayan.ui.resources.theme_system
import com.haithamassoli.aywabayan.ui.resources.tour_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Settings takes the shape of the window. Where the window has no spine (a phone held upright, the cover screen of
 * a folding phone, a tablet held upright) it is one scrolling list of segmented categories, kept to a readable
 * width when the window is wider than that. Where it has one (an open folding phone, a tablet or a large phone held
 * sideways) it is a list and its detail: the sections on the right, the rows of the chosen one on the left
 * ([SettingsListDetail]).
 *
 * The chosen section is saved by name, so it survives rotation and folding, also through a single list in between.
 */
@Composable
internal fun SettingsScreen(
    onBack: () -> Unit,
    onOpenTour: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenDownloads: () -> Unit,
    onRestore: (AfterRestore) -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(SettingsSection.DEFAULT.name) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val panes = settingsPanes(LocalWindowShape.current)
    val shareApp = rememberAppSharer()
    val rateApp = rememberStoreReview()
    val feedback = rememberFeedback()

    if (panes == null) {
        SettingsList(
            onBack,
            onOpenTour,
            onOpenReminders,
            onOpenDownloads,
            onShareApp = shareApp,
            onRateApp = rateApp,
            onFeedback = feedback,
            onOpenAbout = { showAbout = true },
            onRestore = onRestore,
        )
    } else {
        SettingsListDetail(
            panes = panes,
            chosen = SettingsSection.restore(chosen),
            onChoose = { section ->
                when (section) {
                    SettingsSection.REMINDERS -> onOpenReminders()
                    SettingsSection.DOWNLOADS -> onOpenDownloads()
                    SettingsSection.TOUR -> onOpenTour()
                    SettingsSection.SHARE -> shareApp()
                    SettingsSection.RATE -> rateApp()
                    SettingsSection.FEEDBACK -> feedback()
                    else -> chosen = section.name
                }
            },
            onBack = onBack,
            onRestore = onRestore,
        )
    }

    // A dialog opened on the single list stays open when the window unfolds; the left pane would show the same.
    if (showAbout) {
        AboutDialog(version = appVersionName(), onDismiss = { showAbout = false })
    }
}

/** Every section on one page, each a segmented list under its category. */
@Composable
private fun SettingsList(
    onBack: () -> Unit,
    onOpenTour: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenDownloads: () -> Unit,
    onShareApp: () -> Unit,
    onRateApp: () -> Unit,
    onFeedback: () -> Unit,
    onOpenAbout: () -> Unit,
    onRestore: (AfterRestore) -> Unit,
) {
    SettingsPage(stringResource(Res.string.settings_title), onBack, maxContentWidth = SINGLE_LIST_MAX_WIDTH) {
        SettingsCategory(stringResource(Res.string.reminders_category))
        SettingsRow(
            title = stringResource(Res.string.reminders_title),
            summary = stringResource(Res.string.reminders_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
            onClick = onOpenReminders,
        )

        SettingsCategory(stringResource(Res.string.settings_category_interface))
        InterfaceRows()

        SettingsCategory(stringResource(Res.string.settings_category_text))
        TextRows()

        SettingsCategory(stringResource(Res.string.practice_category))
        MemorizationRows()

        SettingsCategory(stringResource(Res.string.downloads_category))
        SettingsRow(
            title = stringResource(Res.string.downloads_title),
            summary = stringResource(Res.string.downloads_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
            onClick = onOpenDownloads,
        )

        SettingsCategory(stringResource(Res.string.backup_title))
        BackupRows(onRestore)

        SettingsCategory(stringResource(Res.string.settings_category_other))
        SettingsRow(
            title = stringResource(Res.string.tour_title),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 5),
            onClick = onOpenTour,
        )
        SettingsRow(
            title = stringResource(Res.string.settings_share_app),
            summary = stringResource(Res.string.settings_share_app_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 5),
            onClick = onShareApp,
        )
        SettingsRow(
            title = stringResource(Res.string.settings_rate_app),
            summary = stringResource(Res.string.settings_rate_app_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 2, count = 5),
            onClick = onRateApp,
        )
        SettingsRow(
            title = stringResource(Res.string.settings_feedback),
            summary = stringResource(Res.string.settings_feedback_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 3, count = 5),
            onClick = onFeedback,
        )
        SettingsRow(
            title = stringResource(Res.string.settings_about),
            shapes = ListItemDefaults.segmentedShapes(index = 4, count = 5),
            summary = stringResource(Res.string.settings_version, appVersionName()),
            onClick = onOpenAbout,
        )
    }
}

/**
 * «الواجهة»: the appearance choices first, visible before the first interaction, then «السمة» under them. Each group of rows reads the
 * view model of the Settings entry itself, so the single list and the left pane show the same rows.
 */
@Composable
internal fun InterfaceRows(viewModel: SettingsViewModel = koinViewModel()) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val keepAwake by viewModel.keepAwake.collectAsStateWithLifecycle()
    val verticalScroll by viewModel.verticalScroll.collectAsStateWithLifecycle()
    ThemeSelector(
        selected = themeMode,
        onSelect = viewModel::setThemeMode,
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 4),
    )
    PageBackgroundRows()
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_keep_awake),
        summary = stringResource(Res.string.settings_keep_awake_summary),
        checked = keepAwake,
        onCheckedChange = viewModel::setKeepAwake,
    )
    if (volumeButtonsAvailable()) {
        val enabled by viewModel.volumeButtons.collectAsStateWithLifecycle()
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_volume_buttons),
            summary = stringResource(Res.string.settings_volume_buttons_summary),
            checked = enabled,
            onCheckedChange = viewModel::setVolumeButtons,
        )
    }
    val compactSpread = offersCompactSpread(LocalWindowShape.current)
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_vertical_scroll),
        summary = stringResource(Res.string.settings_vertical_scroll_summary),
        checked = verticalScroll,
        onCheckedChange = viewModel::setVerticalScroll,
        shapes =
            if (compactSpread) ListItemDefaults.shapes() else ListItemDefaults.segmentedShapes(index = 3, count = 4),
    )
    if (compactSpread) {
        val checked by viewModel.compactSpread.collectAsStateWithLifecycle()
        CompactSpreadRow(checked, viewModel::setCompactSpread, ListItemDefaults.segmentedShapes(index = 4, count = 5))
    }
    OrnamentStyleRows()
}

/**
 * The page of each theme: «خلفية بيضاء للمظهر الفاتح» and «خلفية سوداء للمظهر الداكن». Settings and the «العرض» sheet
 * show the same two rows, whichever theme is on.
 */
@Composable
internal fun PageBackgroundRows(viewModel: SettingsViewModel = koinViewModel()) {
    val white by viewModel.whiteBackground.collectAsStateWithLifecycle()
    val black by viewModel.blackBackground.collectAsStateWithLifecycle()
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_white_background),
        summary = stringResource(Res.string.settings_white_background_summary),
        checked = white,
        onCheckedChange = viewModel::setWhiteBackground,
    )
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_black_background),
        summary = stringResource(Res.string.settings_black_background_summary),
        checked = black,
        onCheckedChange = viewModel::setBlackBackground,
    )
}

/**
 * «صفحتان في الوضع الأفقي», on a phone only ([offersCompactSpread]): a tablet shows two pages by itself. Settings and
 * the «العرض» sheet show the same row.
 */
@Composable
internal fun CompactSpreadRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shapes: ListItemShapes,
) {
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_compact_spread),
        summary = stringResource(Res.string.settings_compact_spread_summary),
        checked = checked,
        onCheckedChange = onCheckedChange,
        shapes = shapes,
    )
}

/** «مظهر الخط». */
@Composable
internal fun TextRows(viewModel: SettingsViewModel = koinViewModel()) {
    val topicSections by viewModel.topicSections.collectAsStateWithLifecycle()
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_topic_sections),
        summary = stringResource(Res.string.settings_topic_sections_summary),
        checked = topicSections,
        onCheckedChange = viewModel::setTopicSections,
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
    )
}

/** «الحفظ» ([MemorizationSettings]). */
@Composable
internal fun MemorizationRows(viewModel: SettingsViewModel = koinViewModel()) {
    val memorization by viewModel.memorization.collectAsStateWithLifecycle()
    MemorizationSettings(memorization, viewModel::updateMemorization, viewModel::setBackgroundListening)
}

@Composable
internal fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    maxContentWidth: Dp = Dp.Unspecified,
    content: @Composable () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors

    Scaffold(
        containerColor = colors.groupedBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                },
                navigationIcon = { BackButton(onClick = onBack, tint = colors.tint) },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.groupedBackground,
                        titleContentColor = colors.textLegacy,
                    ),
            )
        },
    ) { contentPadding ->
        // The whole width scrolls, also the margins either side of a list kept to [maxContentWidth].
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState()),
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

@Composable
internal fun ThemeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    shapes: ListItemShapes,
) {
    SettingsChoicesRow(
        title = stringResource(Res.string.settings_theme),
        labels = ThemeMode.entries.map { themeLabel(it) },
        selectedIndex = selected.ordinal,
        onSelect = { onSelect(ThemeMode.entries[it]) },
        shapes = shapes,
    )
}

@Composable
private fun themeLabel(mode: ThemeMode): String =
    stringResource(
        when (mode) {
            ThemeMode.SYSTEM -> Res.string.theme_system
            ThemeMode.LIGHT -> Res.string.theme_light
            ThemeMode.DARK -> Res.string.theme_dark
        },
    )
