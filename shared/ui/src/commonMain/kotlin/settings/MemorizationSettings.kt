package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.CheckGroup
import com.haithamassoli.aywabayan.core.practice.CheckLevel
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkSwatches
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.reader.vibrationAvailable
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.check_easy
import com.haithamassoli.aywabayan.ui.resources.check_easy_summary
import com.haithamassoli.aywabayan.ui.resources.check_ghunna
import com.haithamassoli.aywabayan.ui.resources.check_letters
import com.haithamassoli.aywabayan.ui.resources.check_level
import com.haithamassoli.aywabayan.ui.resources.check_madd
import com.haithamassoli.aywabayan.ui.resources.check_normal
import com.haithamassoli.aywabayan.ui.resources.check_normal_summary
import com.haithamassoli.aywabayan.ui.resources.check_own_summary
import com.haithamassoli.aywabayan.ui.resources.check_qalqalah
import com.haithamassoli.aywabayan.ui.resources.check_strict
import com.haithamassoli.aywabayan.ui.resources.check_strict_summary
import com.haithamassoli.aywabayan.ui.resources.check_tafkheem
import com.haithamassoli.aywabayan.ui.resources.check_trial
import com.haithamassoli.aywabayan.ui.resources.check_vowels
import com.haithamassoli.aywabayan.ui.resources.practice_by_word
import com.haithamassoli.aywabayan.ui.resources.practice_by_word_summary
import com.haithamassoli.aywabayan.ui.resources.practice_default_color
import com.haithamassoli.aywabayan.ui.resources.practice_hide_guides
import com.haithamassoli.aywabayan.ui.resources.practice_hide_guides_summary
import com.haithamassoli.aywabayan.ui.resources.practice_hide_numbers
import com.haithamassoli.aywabayan.ui.resources.practice_hide_numbers_summary
import com.haithamassoli.aywabayan.ui.resources.recite
import com.haithamassoli.aywabayan.ui.resources.recite_background
import com.haithamassoli.aywabayan.ui.resources.recite_background_summary
import com.haithamassoli.aywabayan.ui.resources.recite_teacher
import com.haithamassoli.aywabayan.ui.resources.recite_teacher_summary
import com.haithamassoli.aywabayan.ui.resources.recite_vibration
import com.haithamassoli.aywabayan.ui.resources.recite_vibration_summary
import com.haithamassoli.aywabayan.ui.resources.settings_hiding
import org.jetbrains.compose.resources.stringResource

/**
 * What the reader sets once for the memorization mode, how words are hidden first and then, under «التسميع», what a take
 * listens for. The mode itself keeps only what is used during an exercise (the marks, hiding the page again), so its
 * bar stays short.
 */
@Composable
internal fun MemorizationSettings(
    options: MemorizationPreferences,
    update: ((MemorizationPreferences) -> MemorizationPreferences) -> Unit,
    allowBackground: (Boolean) -> Unit,
) {
    SettingsCategory(stringResource(Res.string.settings_hiding))
    HidingRows(options, update)
    SettingsCategory(stringResource(Res.string.recite))
    RecitingRows(options, update, allowBackground)
}

@Composable
private fun HidingRows(
    options: MemorizationPreferences,
    update: ((MemorizationPreferences) -> MemorizationPreferences) -> Unit,
) {
    // Keep the wide swatch strip below its label so neither competes for width on narrow phones.
    Setting(SettingId.MARK_COLOR) {
        SegmentedListItem(
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = HIDING_ROWS),
            colors = settingsItemColors(),
            supportingContent = {
                MarkSwatches(options.defaultColor, choose = { color ->
                    update { it.copy(defaultColor = color) }
                })
            },
        ) {
            Text(stringResource(Res.string.practice_default_color))
        }
    }
    Setting(SettingId.WORD_BY_WORD) {
        SettingsSwitchRow(
            title = stringResource(Res.string.practice_by_word),
            summary = stringResource(Res.string.practice_by_word_summary),
            checked = options.byWord,
            onCheckedChange = { enabled -> update { it.copy(byWord = enabled) } },
        )
    }
    Setting(SettingId.HIDE_GUIDES) {
        SettingsSwitchRow(
            title = stringResource(Res.string.practice_hide_guides),
            summary = stringResource(Res.string.practice_hide_guides_summary),
            checked = options.hideGuides,
            onCheckedChange = { enabled -> update { it.copy(hideGuides = enabled) } },
        )
    }
    Setting(SettingId.HIDE_NUMBERS) {
        SettingsSwitchRow(
            title = stringResource(Res.string.practice_hide_numbers),
            summary = stringResource(Res.string.practice_hide_numbers_summary),
            checked = options.hideNumbers,
            onCheckedChange = { enabled -> update { it.copy(hideNumbers = enabled) } },
            shapes = ListItemDefaults.segmentedShapes(index = HIDING_ROWS - 1, count = HIDING_ROWS),
        )
    }
}

@Composable
private fun RecitingRows(
    options: MemorizationPreferences,
    update: ((MemorizationPreferences) -> MemorizationPreferences) -> Unit,
    allowBackground: (Boolean) -> Unit,
) {
    Setting(SettingId.TEACHER) {
        SettingsSwitchRow(
            title = stringResource(Res.string.recite_teacher),
            summary = stringResource(Res.string.recite_teacher_summary),
            checked = options.teacher,
            onCheckedChange = { enabled -> update { it.copy(teacher = enabled) } },
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = RECITING_ROWS),
        )
    }
    if (vibrationAvailable()) {
        Setting(SettingId.VIBRATION) {
            SettingsSwitchRow(
                title = stringResource(Res.string.recite_vibration),
                summary = stringResource(Res.string.recite_vibration_summary),
                checked = options.vibration,
                onCheckedChange = { enabled -> update { it.copy(vibration = enabled) } },
            )
        }
    }
    Setting(SettingId.BACKGROUND_LISTENING) {
        SettingsSwitchRow(
            title = stringResource(Res.string.recite_background),
            summary = stringResource(Res.string.recite_background_summary),
            checked = options.backgroundListening,
            onCheckedChange = allowBackground,
        )
    }
    Setting(SettingId.CHECKING) {
        CheckingRow(
            options.checkGroups,
            ListItemDefaults.segmentedShapes(index = RECITING_ROWS - 1, count = RECITING_ROWS),
        ) { groups ->
            update { it.checking(groups) }
        }
    }
}

/**
 * «مستوى التحقّق»: a ready level in one tap, and under it what the level checks, each a switch of its own. The level
 * follows the switches, so a reader who changes one sees that the choice is now theirs.
 */
@Composable
private fun CheckingRow(
    groups: Set<CheckGroup>,
    shapes: ListItemShapes,
    choose: (Set<CheckGroup>) -> Unit,
) {
    val level = CheckLevel.of(groups)
    SegmentedListItem(
        shapes = shapes,
        colors = settingsItemColors(),
        supportingContent = {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ConnectedChoices(
                    CheckLevel.entries.map { stringResource(it.label) },
                    CheckLevel.entries.indexOf(level),
                    { choose(CheckLevel.entries[it].groups) },
                )
                Text(stringResource(level?.summary ?: Res.string.check_own_summary))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CheckGroup.entries.forEach { group ->
                        CheckChip(stringResource(group.label), group in groups) {
                            choose(if (group in groups) groups - group else groups + group)
                        }
                    }
                }
                Text(stringResource(Res.string.check_trial), style = MaterialTheme.typography.bodySmall)
            }
        },
    ) {
        Text(stringResource(Res.string.check_level))
    }
}

@Composable
private fun CheckChip(
    label: String,
    checked: Boolean,
    toggle: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    FilterChip(
        selected = checked,
        onClick = toggle,
        label = { Text(label) },
        shapes = FilterChipDefaults.shapes(),
        modifier = Modifier.semantics { role = Role.Checkbox },
        colors =
            FilterChipDefaults.filterChipColors(
                labelColor = scheme.onSurface,
                selectedContainerColor = scheme.primary,
                selectedLabelColor = scheme.onPrimary,
            ),
    )
}

private val CheckLevel.label
    get() =
        when (this) {
            CheckLevel.EASY -> Res.string.check_easy
            CheckLevel.NORMAL -> Res.string.check_normal
            CheckLevel.STRICT -> Res.string.check_strict
        }

private val CheckLevel.summary
    get() =
        when (this) {
            CheckLevel.EASY -> Res.string.check_easy_summary
            CheckLevel.NORMAL -> Res.string.check_normal_summary
            CheckLevel.STRICT -> Res.string.check_strict_summary
        }

private val CheckGroup.label
    get() =
        when (this) {
            CheckGroup.LETTERS -> Res.string.check_letters
            CheckGroup.VOWELS -> Res.string.check_vowels
            CheckGroup.MADD -> Res.string.check_madd
            CheckGroup.TAFKHEEM -> Res.string.check_tafkheem
            CheckGroup.GHUNNA -> Res.string.check_ghunna
            CheckGroup.QALQALAH -> Res.string.check_qalqalah
        }

private const val HIDING_ROWS = 4
private const val RECITING_ROWS = 4
