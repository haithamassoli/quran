package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.data.settings.ThemeMode
import com.haithamassoli.aywabayan.ui.designsystem.components.AppSwitch
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.edgedBelow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reader_direction
import com.haithamassoli.aywabayan.ui.resources.reader_direction_horizontal
import com.haithamassoli.aywabayan.ui.resources.reader_direction_vertical
import com.haithamassoli.aywabayan.ui.resources.reader_reading
import com.haithamassoli.aywabayan.ui.resources.settings_keep_awake
import com.haithamassoli.aywabayan.ui.resources.settings_ornaments
import com.haithamassoli.aywabayan.ui.resources.settings_theme
import com.haithamassoli.aywabayan.ui.resources.theme_dark
import com.haithamassoli.aywabayan.ui.resources.theme_light
import com.haithamassoli.aywabayan.ui.resources.tour_setup_awake_summary
import com.haithamassoli.aywabayan.ui.resources.tour_setup_swipe_side
import com.haithamassoli.aywabayan.ui.resources.tour_setup_swipe_up
import com.haithamassoli.aywabayan.ui.resources.tour_setup_theme_system
import com.haithamassoli.aywabayan.ui.settings.OrnamentStyleRow
import com.haithamassoli.aywabayan.ui.settings.SettingsViewModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The display settings a new reader cares about first. They write the same preferences as Settings and the
 * display sheet, so the whole app, this screen included, changes as they are chosen.
 *
 * @param shown false while the tour keeps the page composed off screen: Tab would otherwise move from the welcome to
 *   these controls and pull the pager to them.
 */
@Composable
internal fun SetupStep(
    verses: Map<Int, String>,
    shown: Boolean,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val ornaments by viewModel.ornamentStyle.collectAsStateWithLifecycle()
    val vertical by viewModel.verticalScroll.collectAsStateWithLifecycle()
    val awake by viewModel.keepAwake.collectAsStateWithLifecycle()
    StepColumn(focusable = shown) {
        SetupIntro()
        PagePreview(verses, vertical)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SetupLabel(stringResource(Res.string.settings_theme))
            val themes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
            ConnectedChoices(
                labels =
                    listOf(
                        stringResource(Res.string.tour_setup_theme_system),
                        stringResource(Res.string.theme_light),
                        stringResource(Res.string.theme_dark),
                    ),
                selectedIndex = themes.indexOf(themeMode),
                onSelect = { viewModel.setThemeMode(themes[it]) },
                modifier = Modifier.heightIn(min = 52.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SetupLabel(stringResource(Res.string.settings_ornaments))
            OrnamentStyleRow(ornaments, viewModel::setOrnamentStyle)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SetupLabel(stringResource(Res.string.reader_direction))
            ConnectedChoices(
                labels =
                    listOf(
                        stringResource(Res.string.reader_direction_horizontal),
                        stringResource(Res.string.reader_direction_vertical),
                    ),
                selectedIndex = if (vertical) 1 else 0,
                onSelect = { viewModel.setVerticalScroll(it == 1) },
                modifier = Modifier.heightIn(min = 52.dp),
            )
        }
        SwitchRow(
            stringResource(Res.string.settings_keep_awake),
            stringResource(Res.string.tour_setup_awake_summary),
            awake,
            viewModel::setKeepAwake,
            Modifier.background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(20.dp)),
        )
    }
}

/** The title and the line under it, at the start over the controls instead of centred under a picture. */
@Composable
private fun SetupIntro() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(TourStep.SETUP.title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            stringResource(TourStep.SETUP.body),
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 1.7.em),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SetupLabel(text: String) {
    Text(
        text,
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall.asHeading(),
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

/** A page in the chosen theme and direction. Decorative: the controls under it say everything. */
@Composable
private fun PagePreview(
    verses: Map<Int, String>,
    vertical: Boolean,
) {
    val colors = AyWaBayanThemeTokens.colors
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(shape)
            .background(colors.quranBackground)
            .border(1.dp, colors.separator, shape)
            .clearAndSetSemantics {},
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(colors.quranBars)
                .edgedBelow()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val style = MaterialTheme.typography.labelMedium
            Text(
                stringResource(Res.string.reader_reading),
                style = style,
                fontWeight = FontWeight.Bold,
                color = colors.tint,
            )
            Text(
                stringResource(if (vertical) Res.string.tour_setup_swipe_up else Res.string.tour_setup_swipe_side),
                style = style,
                fontWeight = FontWeight.Bold,
                color = colors.tint,
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            QuranLines(verses, from = 5, to = 5)
        }
    }
}

/** The whole row toggles, so the target is the row and not only the switch. */
@Composable
private fun SwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(20.dp))
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppSwitch(checked)
    }
}
