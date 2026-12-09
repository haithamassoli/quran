package io.github.haithamassoli44.quran.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.data.settings.ThemeMode
import io.github.haithamassoli44.quran.ui.designsystem.theme.QuranThemeTokens
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.about_ayah
import io.github.haithamassoli44.quran.ui.resources.about_mushaf
import io.github.haithamassoli44.quran.ui.resources.about_surah
import io.github.haithamassoli44.quran.ui.resources.app_name
import io.github.haithamassoli44.quran.ui.resources.settings_about
import io.github.haithamassoli44.quran.ui.resources.settings_dialog_cancel
import io.github.haithamassoli44.quran.ui.resources.settings_dialog_close
import io.github.haithamassoli44.quran.ui.resources.settings_theme
import io.github.haithamassoli44.quran.ui.resources.settings_version
import org.jetbrains.compose.resources.stringResource

/** Ayah's `DayNightAlert`: the grouped background with the accent for buttons and controls. */
@Composable
private fun AyahDialog(
    title: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = QuranThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel, color = colors.tint) } },
        title = { Text(title, color = colors.text) },
        text = content,
        containerColor = colors.groupedBackground,
    )
}

/** The المظهر picker: system, light or dark. Picking one applies it and closes the dialog. */
@Composable
internal fun ThemeDialog(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = QuranThemeTokens.colors
    AyahDialog(
        title = stringResource(Res.string.settings_theme),
        dismissLabel = stringResource(Res.string.settings_dialog_cancel),
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.selectableGroup()) {
            ThemeMode.entries.forEach { mode ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            // The whole row is one radio button for accessibility services and for touch.
                            .selectable(
                                selected = mode == selected,
                                onClick = { onSelect(mode) },
                                role = Role.RadioButton,
                            ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = mode == selected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = colors.tint, unselectedColor = colors.tint),
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(text = themeLabel(mode), color = colors.textLegacy, fontSize = 16.sp)
                }
            }
        }
    }
}

/**
 * «عن التطبيق»: the version and where the content comes from. The mushaf belongs to the King Fahd Complex, and
 * the page design and the study data were reused with the permission of the owners of the Ayah and Surah apps,
 * so the app says so.
 */
@Composable
internal fun AboutDialog(
    version: String,
    onDismiss: () -> Unit,
) {
    val colors = QuranThemeTokens.colors
    AyahDialog(
        title = stringResource(Res.string.settings_about),
        dismissLabel = stringResource(Res.string.settings_dialog_close),
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    text = stringResource(Res.string.app_name),
                    color = colors.textLegacy,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(Res.string.settings_version, version),
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                )
            }
            listOf(Res.string.about_mushaf, Res.string.about_ayah, Res.string.about_surah).forEach { credit ->
                Text(text = stringResource(credit), color = colors.textLegacy, fontSize = 14.sp)
            }
        }
    }
}
