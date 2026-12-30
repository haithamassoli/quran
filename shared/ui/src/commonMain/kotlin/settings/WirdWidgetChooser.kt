package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.app.AppViewModel
import com.haithamassoli.aywabayan.ui.designsystem.ProvideWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsRow
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.components.sheetBodyPadding
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanTheme
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_palette
import com.haithamassoli.aywabayan.ui.resources.settings_appearance
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.study.SheetHeader
import com.haithamassoli.aywabayan.ui.study.SheetHeaderTitle
import com.haithamassoli.aywabayan.ui.study.StudySheet
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The sheet over the home screen of one placed copy of «وردي», before that of its looks ([WidgetCustomizer]), which all
 * the copies share: whether it shows the wirds of the day or one of [wirds] alone, by the id and the name of each. The
 * widget follows a choice at once. Android only; iOS asks for the same in its own form.
 *
 * @param question over the choices, and [all] the first of them, which is [chosen] as `null`.
 */
@Composable
fun WirdWidgetChooser(
    question: String,
    all: String,
    wirds: List<Pair<String, String>>,
    chosen: String?,
    onChoose: (String?) -> Unit,
    onLooks: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = koinViewModel<AppViewModel>()
    val themeMode by app.themeMode.collectAsStateWithLifecycle()
    val ornaments by app.ornamentStyle.collectAsStateWithLifecycle()
    val black by app.blackBackground.collectAsStateWithLifecycle()
    val white by app.whiteBackground.collectAsStateWithLifecycle()
    val cream by app.creamBackground.collectAsStateWithLifecycle()
    // Nothing for the moment it takes to read them, as WidgetCustomizer has it.
    val mode = themeMode ?: return
    val style = ornaments ?: return
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ProvideWindowShape {
            AyWaBayanTheme(mode, black, white, style, cream) {
                StudySheet(onDone) {
                    SheetHeader(title = { SheetHeaderTitle(stringResource(Res.string.wird_title), 22.sp) })
                    Column(
                        Modifier
                            .verticalScroll(
                                rememberScrollState(),
                            ).padding(horizontal = 16.dp)
                            .padding(sheetBodyPadding()),
                    ) {
                        SettingsCategory(question)
                        WirdChoices(listOf(null to all) + wirds, chosen, onChoose)
                        Spacer(Modifier.height(16.dp))
                        SettingsRow(
                            stringResource(Res.string.settings_appearance),
                            ListItemDefaults.segmentedShapes(0, 1),
                            onLooks,
                            icon = Res.drawable.ic_palette,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WirdChoices(
    choices: List<Pair<String?, String>>,
    chosen: String?,
    onChoose: (String?) -> Unit,
) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        choices.forEachIndexed { index, (id, name) ->
            SegmentedListItem(
                onClick = { onChoose(id) },
                shapes = ListItemDefaults.segmentedShapes(index, choices.size),
                modifier =
                    Modifier.semantics {
                        role = Role.RadioButton
                        selected = id == chosen
                    },
                colors = settingsItemColors(),
                verticalAlignment = Alignment.CenterVertically,
                trailingContent = { RadioButton(selected = id == chosen, onClick = null) },
            ) { Text(name) }
        }
    }
}
