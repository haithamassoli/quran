package io.github.haithamassoli44.quran.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import io.github.haithamassoli44.quran.ui.designsystem.components.BackButton
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.settings_about
import io.github.haithamassoli44.quran.ui.resources.settings_black_background
import io.github.haithamassoli44.quran.ui.resources.settings_black_background_summary
import io.github.haithamassoli44.quran.ui.resources.settings_category_interface
import io.github.haithamassoli44.quran.ui.resources.settings_category_other
import io.github.haithamassoli44.quran.ui.resources.settings_category_text
import io.github.haithamassoli44.quran.ui.resources.settings_theme
import io.github.haithamassoli44.quran.ui.resources.settings_title
import io.github.haithamassoli44.quran.ui.resources.settings_topic_sections
import io.github.haithamassoli44.quran.ui.resources.settings_topic_sections_summary
import io.github.haithamassoli44.quran.ui.resources.settings_version
import io.github.haithamassoli44.quran.ui.resources.theme_dark
import io.github.haithamassoli44.quran.ui.resources.theme_light
import io.github.haithamassoli44.quran.ui.resources.theme_system
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** The settings screen in the style of Ayah's (`ayah_05_settings.png`). */
@Composable
internal fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val blackBackground by viewModel.blackBackground.collectAsStateWithLifecycle()
    val topicSections by viewModel.topicSections.collectAsStateWithLifecycle()
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    val version = appVersionName()
    val colors = QuranThemeTokens.colors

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
            SettingsRow(
                title = stringResource(Res.string.settings_theme),
                summary = themeLabel(themeMode),
                onClick = { dialog = SettingsDialog.THEME },
            )
            SettingsCheckboxRow(
                title = stringResource(Res.string.settings_black_background),
                summary = stringResource(Res.string.settings_black_background_summary),
                checked = blackBackground,
                onCheckedChange = viewModel::setBlackBackground,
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

            SettingsCategory(stringResource(Res.string.settings_category_other))
            SettingsRow(
                title = stringResource(Res.string.settings_about),
                summary = stringResource(Res.string.settings_version, version),
                onClick = { dialog = SettingsDialog.ABOUT },
            )
        }
    }

    when (dialog) {
        SettingsDialog.THEME -> {
            ThemeDialog(
                selected = themeMode,
                onSelect = { mode ->
                    viewModel.setThemeMode(mode)
                    dialog = null
                },
                onDismiss = { dialog = null },
            )
        }

        SettingsDialog.ABOUT -> {
            AboutDialog(version = version, onDismiss = { dialog = null })
        }

        null -> {}
    }
}

private enum class SettingsDialog { THEME, ABOUT }

@Composable
internal fun themeLabel(mode: ThemeMode): String =
    stringResource(
        when (mode) {
            ThemeMode.SYSTEM -> Res.string.theme_system
            ThemeMode.LIGHT -> Res.string.theme_light
            ThemeMode.DARK -> Res.string.theme_dark
        },
    )
