package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.designsystem.DisplayDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.volumeButtonsAvailable
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.digits_indic
import com.haithamassoli.aywabayan.ui.resources.digits_western
import com.haithamassoli.aywabayan.ui.resources.reminders_category
import com.haithamassoli.aywabayan.ui.resources.reminders_summary
import com.haithamassoli.aywabayan.ui.resources.reminders_title
import com.haithamassoli.aywabayan.ui.resources.settings_about
import com.haithamassoli.aywabayan.ui.resources.settings_black_background
import com.haithamassoli.aywabayan.ui.resources.settings_black_background_summary
import com.haithamassoli.aywabayan.ui.resources.settings_category_interface
import com.haithamassoli.aywabayan.ui.resources.settings_category_other
import com.haithamassoli.aywabayan.ui.resources.settings_category_text
import com.haithamassoli.aywabayan.ui.resources.settings_digits
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake_summary
import com.haithamassoli.aywabayan.ui.resources.settings_theme
import com.haithamassoli.aywabayan.ui.resources.settings_title
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections_summary
import com.haithamassoli.aywabayan.ui.resources.settings_version
import com.haithamassoli.aywabayan.ui.resources.settings_vertical_scroll
import com.haithamassoli.aywabayan.ui.resources.settings_vertical_scroll_summary
import com.haithamassoli.aywabayan.ui.resources.settings_volume_buttons
import com.haithamassoli.aywabayan.ui.resources.settings_volume_buttons_summary
import com.haithamassoli.aywabayan.ui.resources.theme_dark
import com.haithamassoli.aywabayan.ui.resources.theme_light
import com.haithamassoli.aywabayan.ui.resources.theme_system
import com.haithamassoli.aywabayan.ui.resources.tour_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Each category is a segmented list, with the appearance choices visible even before the first interaction. */
@Composable
internal fun SettingsScreen(
    onBack: () -> Unit,
    onOpenTour: () -> Unit,
    onOpenReminders: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val blackBackground by viewModel.blackBackground.collectAsStateWithLifecycle()
    val verticalScroll by viewModel.verticalScroll.collectAsStateWithLifecycle()
    val keepAwake by viewModel.keepAwake.collectAsStateWithLifecycle()
    val topicSections by viewModel.topicSections.collectAsStateWithLifecycle()
    val memorization by viewModel.memorization.collectAsStateWithLifecycle()
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val version = appVersionName()

    SettingsPage(stringResource(Res.string.settings_title), onBack) {
        SettingsCategory(stringResource(Res.string.reminders_category))
        SettingsRow(
            title = stringResource(Res.string.reminders_title),
            summary = stringResource(Res.string.reminders_summary),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
            onClick = onOpenReminders,
        )

        SettingsCategory(stringResource(Res.string.settings_category_interface))
        DigitSelector()
        ThemeSelector(selected = themeMode, onSelect = viewModel::setThemeMode)
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_black_background),
            summary = stringResource(Res.string.settings_black_background_summary),
            checked = blackBackground,
            onCheckedChange = viewModel::setBlackBackground,
        )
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
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_vertical_scroll),
            summary = stringResource(Res.string.settings_vertical_scroll_summary),
            checked = verticalScroll,
            onCheckedChange = viewModel::setVerticalScroll,
            shapes = ListItemDefaults.segmentedShapes(index = 4, count = 5),
        )

        SettingsCategory(stringResource(Res.string.settings_category_text))
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_topic_sections),
            summary = stringResource(Res.string.settings_topic_sections_summary),
            checked = topicSections,
            onCheckedChange = viewModel::setTopicSections,
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        )

        MemorizationSettings(memorization, viewModel::updateMemorization)

        SettingsCategory(stringResource(Res.string.settings_category_other))
        SettingsRow(
            title = stringResource(Res.string.tour_title),
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
            onClick = onOpenTour,
        )
        SettingsRow(
            title = stringResource(Res.string.settings_about),
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
            summary = stringResource(Res.string.settings_version, version),
            onClick = { showAbout = true },
        )
    }

    if (showAbout) {
        AboutDialog(version = version, onDismiss = { showAbout = false })
    }
}

@Composable
internal fun SettingsPage(
    title: String,
    onBack: () -> Unit,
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
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            content()
        }
    }
}

@Composable
private fun DigitSelector() {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 5),
        colors = settingsItemColors(),
        supportingContent = {
            ConnectedChoices(
                labels = listOf(stringResource(Res.string.digits_indic), stringResource(Res.string.digits_western)),
                selectedIndex = if (DisplayDigits.western) 1 else 0,
                onSelect = { DisplayDigits.select(it == 1) },
                modifier = Modifier.padding(top = 8.dp),
            )
        },
    ) { Text(stringResource(Res.string.settings_digits)) }
}

@Composable
private fun ThemeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 5),
        colors = settingsItemColors(),
        supportingContent = {
            ConnectedChoices(
                labels = ThemeMode.entries.map { themeLabel(it) },
                selectedIndex = selected.ordinal,
                onSelect = { onSelect(ThemeMode.entries[it]) },
                modifier = Modifier.padding(top = 8.dp),
            )
        },
    ) {
        Text(stringResource(Res.string.settings_theme))
    }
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
