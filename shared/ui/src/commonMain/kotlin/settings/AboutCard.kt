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
import com.haithamassoli.aywabayan.ui.resources.about_description
import com.haithamassoli.aywabayan.ui.resources.app_logo
import com.haithamassoli.aywabayan.ui.resources.app_name
import com.haithamassoli.aywabayan.ui.resources.settings_version
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** «عن التطبيق»: the app icon, the name, the version and a short description; the store listings carry the rest. */
@Composable
internal fun AboutCard() {
    Surface(
        color = settingsItemColors().containerColor,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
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
                    // Isolated left to right: the parts of a version like "1.5.0-beta.1" would otherwise swap places.
                    Text(stringResource(Res.string.settings_version, "\u2066${appVersionName()}\u2069"))
                }
            }
            Text(stringResource(Res.string.about_description))
        }
    }
}
