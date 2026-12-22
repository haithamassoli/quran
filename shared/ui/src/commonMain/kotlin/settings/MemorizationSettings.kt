package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkSwatches
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.practice_by_word
import com.haithamassoli.aywabayan.ui.resources.practice_by_word_summary
import com.haithamassoli.aywabayan.ui.resources.practice_default_color
import com.haithamassoli.aywabayan.ui.resources.practice_hide_guides
import com.haithamassoli.aywabayan.ui.resources.practice_hide_guides_summary
import com.haithamassoli.aywabayan.ui.resources.practice_hide_numbers
import com.haithamassoli.aywabayan.ui.resources.practice_hide_numbers_summary
import com.haithamassoli.aywabayan.ui.resources.recite_background
import com.haithamassoli.aywabayan.ui.resources.recite_background_summary
import com.haithamassoli.aywabayan.ui.resources.recite_pronunciation
import com.haithamassoli.aywabayan.ui.resources.recite_pronunciation_summary
import com.haithamassoli.aywabayan.ui.resources.recite_teacher
import com.haithamassoli.aywabayan.ui.resources.recite_teacher_summary
import org.jetbrains.compose.resources.stringResource

/**
 * «الحفظ»: what the reader sets once for the memorization mode. The mode itself keeps only what is used during an
 * exercise (the marks, hiding the page again), so its bar stays short. The rows only: the single list puts its
 * category above them, the left pane of a wide Settings its own heading.
 */
@Composable
internal fun MemorizationSettings(
    options: MemorizationPreferences,
    update: ((MemorizationPreferences) -> MemorizationPreferences) -> Unit,
    allowBackground: (Boolean) -> Unit,
) {
    // Keep the wide swatch strip below its label so neither competes for width on narrow phones.
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = ROWS),
        colors = settingsItemColors(),
        supportingContent = {
            MarkSwatches(options.defaultColor, choose = { color ->
                update { it.copy(defaultColor = color) }
            })
        },
    ) {
        Text(stringResource(Res.string.practice_default_color))
    }
    SettingsSwitchRow(
        title = stringResource(Res.string.practice_by_word),
        summary = stringResource(Res.string.practice_by_word_summary),
        checked = options.byWord,
        onCheckedChange = { enabled -> update { it.copy(byWord = enabled) } },
    )
    SettingsSwitchRow(
        title = stringResource(Res.string.practice_hide_guides),
        summary = stringResource(Res.string.practice_hide_guides_summary),
        checked = options.hideGuides,
        onCheckedChange = { enabled -> update { it.copy(hideGuides = enabled) } },
    )
    SettingsSwitchRow(
        title = stringResource(Res.string.practice_hide_numbers),
        summary = stringResource(Res.string.practice_hide_numbers_summary),
        checked = options.hideNumbers,
        onCheckedChange = { enabled -> update { it.copy(hideNumbers = enabled) } },
    )
    SettingsSwitchRow(
        title = stringResource(Res.string.recite_teacher),
        summary = stringResource(Res.string.recite_teacher_summary),
        checked = options.teacher,
        onCheckedChange = { enabled -> update { it.copy(teacher = enabled) } },
    )
    SettingsSwitchRow(
        title = stringResource(Res.string.recite_background),
        summary = stringResource(Res.string.recite_background_summary),
        checked = options.backgroundListening,
        onCheckedChange = allowBackground,
    )
    SettingsSwitchRow(
        shapes = ListItemDefaults.segmentedShapes(index = ROWS - 1, count = ROWS),
        title = stringResource(Res.string.recite_pronunciation),
        summary = stringResource(Res.string.recite_pronunciation_summary),
        checked = options.pronunciation,
        onCheckedChange = { enabled -> update { it.copy(pronunciation = enabled) } },
    )
}

private const val ROWS = 7
