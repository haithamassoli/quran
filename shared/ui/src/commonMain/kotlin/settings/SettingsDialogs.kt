package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.about_ayah
import com.haithamassoli.aywabayan.ui.resources.about_mushaf
import com.haithamassoli.aywabayan.ui.resources.about_surah
import com.haithamassoli.aywabayan.ui.resources.app_name
import com.haithamassoli.aywabayan.ui.resources.settings_about
import com.haithamassoli.aywabayan.ui.resources.settings_dialog_close
import com.haithamassoli.aywabayan.ui.resources.settings_version
import org.jetbrains.compose.resources.stringResource

/** Ayah's `DayNightAlert`: the grouped background with the accent for buttons and controls. */
@Composable
private fun AyahDialog(
    title: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel, color = colors.tint) } },
        title = { Text(title, color = colors.text) },
        text = content,
        containerColor = colors.groupedBackground,
    )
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
    val colors = AyWaBayanThemeTokens.colors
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
