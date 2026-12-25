package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsChoicesRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.settings_similar_everywhere
import com.haithamassoli.aywabayan.ui.resources.settings_similar_marks
import com.haithamassoli.aywabayan.ui.resources.settings_similar_marks_summary
import com.haithamassoli.aywabayan.ui.resources.settings_similar_memorized
import com.haithamassoli.aywabayan.ui.resources.settings_similar_scope
import com.haithamassoli.aywabayan.ui.similar.rememberMemorized
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * «المتشابهات», the last of a group of [count] rows, and while it is on where its lines are. A reader who memorized
 * nothing has the whole Quran and is not asked.
 */
@Composable
internal fun SimilarMarksRows(
    count: Int,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val marks by viewModel.similarMarks.collectAsStateWithLifecycle()
    val everywhere by viewModel.similarEverywhere.collectAsStateWithLifecycle()
    val asked = rememberMemorized(marks)?.isEmpty == false
    val rows = if (asked) count + 1 else count
    SettingsSwitchRow(
        title = stringResource(Res.string.settings_similar_marks),
        summary = stringResource(Res.string.settings_similar_marks_summary),
        checked = marks,
        onCheckedChange = viewModel::setSimilarMarks,
        shapes = ListItemDefaults.segmentedShapes(index = count - 1, count = rows),
    )
    if (!asked) return
    SettingsChoicesRow(
        title = stringResource(Res.string.settings_similar_scope),
        labels =
            listOf(
                stringResource(Res.string.settings_similar_memorized),
                stringResource(Res.string.settings_similar_everywhere),
            ),
        selectedIndex = if (everywhere) 1 else 0,
        onSelect = { viewModel.setSimilarEverywhere(it == 1) },
        shapes = ListItemDefaults.segmentedShapes(index = count, count = rows),
    )
}
