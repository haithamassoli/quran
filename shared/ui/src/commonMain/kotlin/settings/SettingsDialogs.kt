package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.about_ayah
import com.haithamassoli.aywabayan.ui.resources.about_mushaf
import com.haithamassoli.aywabayan.ui.resources.about_reminder_audio
import com.haithamassoli.aywabayan.ui.resources.about_surah
import com.haithamassoli.aywabayan.ui.resources.app_name
import com.haithamassoli.aywabayan.ui.resources.settings_about
import com.haithamassoli.aywabayan.ui.resources.settings_dialog_close
import com.haithamassoli.aywabayan.ui.resources.settings_version
import org.jetbrains.compose.resources.stringResource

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
    val colors = AyWaBayanThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) {
                Text(stringResource(Res.string.settings_dialog_close))
            }
        },
        title = {
            Text(stringResource(Res.string.settings_about), style = MaterialTheme.typography.headlineSmallEmphasized)
        },
        containerColor = colors.groupedBackground,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column {
                    Text(stringResource(Res.string.app_name), style = MaterialTheme.typography.titleMediumEmphasized)
                    Text(stringResource(Res.string.settings_version, version))
                }
                listOf(
                    Res.string.about_mushaf,
                    Res.string.about_ayah,
                    Res.string.about_surah,
                    Res.string.about_reminder_audio,
                ).forEach { credit ->
                    Text(stringResource(credit))
                }
            }
        },
    )
}
