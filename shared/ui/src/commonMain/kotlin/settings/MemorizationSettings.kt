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
import com.haithamassoli.aywabayan.ui.resources.recite_pronunciation
import com.haithamassoli.aywabayan.ui.resources.recite_pronunciation_summary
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
) {
    // Keep the wide swatch strip below its label so neither competes for width on narrow phones.
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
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
        shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
        title = stringResource(Res.string.recite_pronunciation),
        summary = stringResource(Res.string.recite_pronunciation_summary),
        checked = options.pronunciation,
        onCheckedChange = { enabled -> update { it.copy(pronunciation = enabled) } },
    )
}
