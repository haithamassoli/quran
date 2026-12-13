package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.settings_about
import com.haithamassoli.aywabayan.ui.resources.settings_black_background
import com.haithamassoli.aywabayan.ui.resources.settings_black_background_summary
import com.haithamassoli.aywabayan.ui.resources.settings_category_interface
import com.haithamassoli.aywabayan.ui.resources.settings_category_other
import com.haithamassoli.aywabayan.ui.resources.settings_category_text
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake_summary
import com.haithamassoli.aywabayan.ui.resources.settings_theme
import com.haithamassoli.aywabayan.ui.resources.settings_title
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections_summary
import com.haithamassoli.aywabayan.ui.resources.settings_version
import com.haithamassoli.aywabayan.ui.resources.settings_vertical_scroll
import com.haithamassoli.aywabayan.ui.resources.settings_vertical_scroll_summary
import com.haithamassoli.aywabayan.ui.resources.theme_dark
import com.haithamassoli.aywabayan.ui.resources.theme_light
import com.haithamassoli.aywabayan.ui.resources.theme_system
import com.haithamassoli.aywabayan.ui.resources.tour_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** The settings screen in the style of Ayah's (`ayah_05_settings.png`). */
@Composable
internal fun SettingsScreen(
    onBack: () -> Unit,
    onOpenTour: () -> Unit,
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
    val colors = AyWaBayanThemeTokens.colors

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.settings_title), fontSize = 22.sp) },
                navigationIcon = { BackButton(onClick = onBack, tint = colors.tint) },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.quranBars,
                        titleContentColor = colors.textLegacy,
                    ),
            )
        },
    ) { contentPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(contentPadding).verticalScroll(rememberScrollState())) {
            SettingsCategory(stringResource(Res.string.settings_category_interface))
            ThemeSelector(selected = themeMode, onSelect = viewModel::setThemeMode)
            SettingsCheckboxRow(
                title = stringResource(Res.string.settings_black_background),
                summary = stringResource(Res.string.settings_black_background_summary),
                checked = blackBackground,
                onCheckedChange = viewModel::setBlackBackground,
            )
            SettingsCheckboxRow(
                title = stringResource(Res.string.settings_keep_awake),
                summary = stringResource(Res.string.settings_keep_awake_summary),
                checked = keepAwake,
                onCheckedChange = viewModel::setKeepAwake,
            )
            SettingsCheckboxRow(
                title = stringResource(Res.string.settings_vertical_scroll),
                summary = stringResource(Res.string.settings_vertical_scroll_summary),
                checked = verticalScroll,
                onCheckedChange = viewModel::setVerticalScroll,
            )
            SettingsCategoryDivider()

            SettingsCategory(stringResource(Res.string.settings_category_text))
            SettingsCheckboxRow(
                title = stringResource(Res.string.settings_topic_sections),
                summary = stringResource(Res.string.settings_topic_sections_summary),
                checked = topicSections,
                onCheckedChange = viewModel::setTopicSections,
            )
            SettingsCategoryDivider()

            MemorizationSettings(memorization, viewModel::updateMemorization)
            SettingsCategoryDivider()

            SettingsCategory(stringResource(Res.string.settings_category_other))
            SettingsRow(title = stringResource(Res.string.tour_title), onClick = onOpenTour)
            SettingsRow(
                title = stringResource(Res.string.settings_about),
                summary = stringResource(Res.string.settings_version, version),
                onClick = { showAbout = true },
            )
        }
    }

    if (showAbout) {
        AboutDialog(version = version, onDismiss = { showAbout = false })
    }
}

@Composable
private fun ThemeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(
            text = stringResource(Res.string.settings_theme),
            color = AyWaBayanThemeTokens.colors.textLegacy,
            fontSize = 16.sp,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            ThemeMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = mode == selected,
                    onClick = { onSelect(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                    colors =
                        SegmentedButtonDefaults.colors(
                            activeContainerColor = scheme.primaryContainer,
                            activeContentColor = scheme.onPrimaryContainer,
                        ),
                ) {
                    Text(themeLabel(mode), textAlign = TextAlign.Center)
                }
            }
        }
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
