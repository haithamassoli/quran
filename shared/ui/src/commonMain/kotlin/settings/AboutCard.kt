package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.about_description
import org.jetbrains.compose.resources.stringResource

/** «عن التطبيق» keeps a short description; the store listings carry the other app information. */
@Composable
internal fun AboutCard() {
    Surface(
        color = settingsItemColors().containerColor,
        shape = MaterialTheme.shapes.large,
    ) {
        Text(
            stringResource(Res.string.about_description),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
}
