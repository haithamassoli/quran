package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.about_ayah
import com.haithamassoli.aywabayan.ui.resources.about_cities
import com.haithamassoli.aywabayan.ui.resources.about_mushaf
import com.haithamassoli.aywabayan.ui.resources.about_reminder_audio
import com.haithamassoli.aywabayan.ui.resources.about_surah
import com.haithamassoli.aywabayan.ui.resources.about_topics
import com.haithamassoli.aywabayan.ui.resources.app_logo
import com.haithamassoli.aywabayan.ui.resources.app_name
import com.haithamassoli.aywabayan.ui.resources.settings_version
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * «عن التطبيق»: the app icon, the version and where the content comes from. The mushaf belongs to the King Fahd
 * Complex, and the page design and the study data were reused with the permission of the owners of the Ayah and
 * Surah apps, so the app says so.
 */
@Composable
internal fun AboutCard() {
    Surface(
        color = settingsItemColors().containerColor,
        shape = MaterialTheme.shapes.large,
    ) {
        AboutContent(appVersionName(), Modifier.fillMaxWidth().padding(16.dp))
    }
}

@Composable
private fun AboutContent(
    version: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The app icon, beside its name: decorative, so screen readers read the name alone.
            Image(
                painter = painterResource(Res.drawable.app_logo),
                contentDescription = null,
                modifier = Modifier.size(56.dp),
            )
            Column {
                Text(
                    stringResource(Res.string.app_name),
                    style = MaterialTheme.typography.titleMediumEmphasized.asHeading(),
                )
                Text(stringResource(Res.string.settings_version, version))
            }
        }
        listOf(
            Res.string.about_mushaf,
            Res.string.about_ayah,
            Res.string.about_surah,
            Res.string.about_topics,
            Res.string.about_reminder_audio,
            Res.string.about_cities,
        ).forEach { credit ->
            Text(stringResource(credit))
        }
    }
}
