package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkSwatches
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.reader.paced
import com.haithamassoli.aywabayan.ui.reader.secondsLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.practice_by_word
import com.haithamassoli.aywabayan.ui.resources.practice_by_word_summary
import com.haithamassoli.aywabayan.ui.resources.practice_default_color
import com.haithamassoli.aywabayan.ui.resources.practice_pace
import com.haithamassoli.aywabayan.ui.resources.practice_pace_longer
import com.haithamassoli.aywabayan.ui.resources.practice_pace_shorter
import com.haithamassoli.aywabayan.ui.resources.practice_pace_summary
import com.haithamassoli.aywabayan.ui.resources.recite_pronunciation
import com.haithamassoli.aywabayan.ui.resources.recite_pronunciation_summary
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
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
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 4),
        colors = settingsItemColors(),
        supportingContent = {
            MarkSwatches(options.defaultColor, choose = { color ->
                update { it.copy(defaultColor = color) }
            })
        },
    ) {
        Text(stringResource(Res.string.practice_default_color))
    }
    val seconds = secondsLabel(options.tenths)
    SegmentedListItem(
        shapes = ListItemDefaults.shapes(),
        colors = settingsItemColors(),
        supportingContent = { Text(stringResource(Res.string.practice_pace_summary, seconds)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Step(Res.drawable.ic_add, Res.string.practice_pace_longer) {
                    update { it.copy(tenths = paced(it.tenths, slower = true)) }
                }
                Step(Res.drawable.ic_remove, Res.string.practice_pace_shorter) {
                    update { it.copy(tenths = paced(it.tenths, slower = false)) }
                }
            }
        },
    ) {
        Text(stringResource(Res.string.practice_pace))
    }
    SettingsSwitchRow(
        title = stringResource(Res.string.practice_by_word),
        summary = stringResource(Res.string.practice_by_word_summary),
        checked = options.byWord,
        onCheckedChange = { enabled -> update { it.copy(byWord = enabled) } },
    )
    SettingsSwitchRow(
        shapes = ListItemDefaults.segmentedShapes(index = 3, count = 4),
        title = stringResource(Res.string.recite_pronunciation),
        summary = stringResource(Res.string.recite_pronunciation_summary),
        checked = options.pronunciation,
        onCheckedChange = { enabled -> update { it.copy(pronunciation = enabled) } },
    )
}

@Composable
private fun Step(
    icon: DrawableResource,
    label: StringResource,
    click: () -> Unit,
) {
    FilledTonalIconButton(onClick = click, shapes = IconButtonDefaults.shapes()) {
        Icon(painterResource(icon), stringResource(label))
    }
}
