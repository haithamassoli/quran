package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SectionTitle(title: StringResource) {
    Text(
        stringResource(title),
        Modifier.padding(start = 4.dp, top = 2.dp).semantics { heading() },
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
    )
}
