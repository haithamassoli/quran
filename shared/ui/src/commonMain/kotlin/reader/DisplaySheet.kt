package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reader_direction
import com.haithamassoli.aywabayan.ui.resources.reader_direction_horizontal
import com.haithamassoli.aywabayan.ui.resources.reader_direction_vertical
import com.haithamassoli.aywabayan.ui.resources.reader_display
import com.haithamassoli.aywabayan.ui.resources.settings_black_background
import com.haithamassoli.aywabayan.ui.resources.settings_black_background_summary
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake_summary
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections
import com.haithamassoli.aywabayan.ui.resources.settings_topic_sections_summary
import com.haithamassoli.aywabayan.ui.settings.SettingsViewModel
import com.haithamassoli.aywabayan.ui.settings.ThemeSelector
import com.haithamassoli.aywabayan.ui.study.SheetHeader
import com.haithamassoli.aywabayan.ui.study.StudySheet
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * How the page looks and moves, one tap from the page instead of three. The settings screen keeps the same choices;
 * both write the same preferences.
 *
 * @param scrolling the page scrolls by itself, so it is vertical whatever the preference says.
 * @param tafsir the tafsir mode has lists of its own: neither the direction nor the topic sections reach them.
 */
@Composable
internal fun DisplaySheet(
    scrolling: Boolean,
    tafsir: Boolean,
    endScroll: () -> Unit,
    onDismiss: () -> Unit,
) {
    StudySheet(onDismiss) {
        SheetHeader(
            title = {
                Text(
                    stringResource(Res.string.reader_display),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            DisplayRows(scrolling, tafsir, endScroll)
        }
    }
}

@Composable
private fun DisplayRows(
    scrolling: Boolean,
    tafsir: Boolean,
    endScroll: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val vertical by viewModel.verticalScroll.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val blackBackground by viewModel.blackBackground.collectAsStateWithLifecycle()
    val topicSections by viewModel.topicSections.collectAsStateWithLifecycle()
    val keepAwake by viewModel.keepAwake.collectAsStateWithLifecycle()
    val count = if (tafsir) TAFSIR_ROWS else ROWS
    if (!tafsir) {
        DirectionRow(vertical || scrolling) { choice ->
            endScroll()
            viewModel.setVerticalScroll(choice)
        }
    }
    ThemeSelector(
        selected = themeMode,
        onSelect = viewModel::setThemeMode,
        shapes = ListItemDefaults.segmentedShapes(index = if (tafsir) 0 else 1, count = count),
    )
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_black_background),
        summary = stringResource(Res.string.settings_black_background_summary),
        checked = blackBackground,
        onCheckedChange = viewModel::setBlackBackground,
    )
    if (!tafsir) {
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_topic_sections),
            summary = stringResource(Res.string.settings_topic_sections_summary),
            checked = topicSections,
            onCheckedChange = viewModel::setTopicSections,
        )
    }
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_keep_awake),
        summary = stringResource(Res.string.settings_keep_awake_summary),
        checked = keepAwake,
        onCheckedChange = viewModel::setKeepAwake,
        shapes = ListItemDefaults.segmentedShapes(index = count - 1, count = count),
    )
}

@Composable
private fun DirectionRow(
    vertical: Boolean,
    onChange: (Boolean) -> Unit,
) {
    SettingsChoicesRow(
        title = stringResource(Res.string.reader_direction),
        labels =
            listOf(
                stringResource(Res.string.reader_direction_horizontal),
                stringResource(Res.string.reader_direction_vertical),
            ),
        selectedIndex = if (vertical) 1 else 0,
        onSelect = { onChange(it == 1) },
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = ROWS),
    )
}

private const val ROWS = 5
private const val TAFSIR_ROWS = 3
