package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import com.haithamassoli.aywabayan.data.settings.MemorizationPreferences
import com.haithamassoli.aywabayan.ui.designsystem.components.MarkSwatches
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.paced
import com.haithamassoli.aywabayan.ui.reader.secondsLabel
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.practice_by_word
import com.haithamassoli.aywabayan.ui.resources.practice_by_word_summary
import com.haithamassoli.aywabayan.ui.resources.practice_category
import com.haithamassoli.aywabayan.ui.resources.practice_default_color
import com.haithamassoli.aywabayan.ui.resources.practice_pace
import com.haithamassoli.aywabayan.ui.resources.practice_pace_longer
import com.haithamassoli.aywabayan.ui.resources.practice_pace_shorter
import com.haithamassoli.aywabayan.ui.resources.practice_pace_summary
import com.haithamassoli.aywabayan.ui.resources.practice_tour
import com.haithamassoli.aywabayan.ui.resources.practice_tour_pending
import com.haithamassoli.aywabayan.ui.resources.practice_tour_summary
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * «الحفظ»: what the reader sets once for the memorization mode. The mode itself keeps only what is used during an
 * exercise (the marks, hiding the page again), so its bar stays short.
 */
@Composable
internal fun MemorizationSettings(
    options: MemorizationPreferences,
    update: ((MemorizationPreferences) -> MemorizationPreferences) -> Unit,
) {
    SettingsCategory(stringResource(Res.string.practice_category))
    SettingsControlRow(stringResource(Res.string.practice_default_color)) {
        MarkSwatches(options.defaultColor, choose = { color ->
            update { it.copy(defaultColor = color) }
        })
    }
    val seconds = secondsLabel(options.tenths)
    SettingsControlRow(
        stringResource(Res.string.practice_pace),
        stringResource(Res.string.practice_pace_summary, seconds),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Step(Res.drawable.ic_add, Res.string.practice_pace_longer) {
                update { it.copy(tenths = paced(it.tenths, slower = true)) }
            }
            Step(Res.drawable.ic_remove, Res.string.practice_pace_shorter) {
                update { it.copy(tenths = paced(it.tenths, slower = false)) }
            }
        }
    }
    SettingsCheckboxRow(
        title = stringResource(Res.string.practice_by_word),
        summary = stringResource(Res.string.practice_by_word_summary),
        checked = options.byWord,
        onCheckedChange = { enabled -> update { it.copy(byWord = enabled) } },
    )
    SettingsRow(
        title = stringResource(Res.string.practice_tour),
        summary =
            stringResource(
                if (options.introduced) Res.string.practice_tour_summary else Res.string.practice_tour_pending,
            ),
        onClick = { update { it.copy(introduced = false) } },
    )
}

@Composable
private fun Step(
    icon: DrawableResource,
    label: StringResource,
    click: () -> Unit,
) {
    IconButton(onClick = click) {
        Icon(painterResource(icon), stringResource(label), tint = AyWaBayanThemeTokens.colors.tint)
    }
}
