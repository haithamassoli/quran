package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.edgedBelow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

/** The `quranBars` top bar of the tafsir screens, its buttons (and their ripples) in the tint. */
@Composable
internal fun TafsirTopBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = AyWaBayanThemeTokens.colors
    TopAppBar(
        modifier = Modifier.edgedBelow(),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = colors.text,
            )
        },
        navigationIcon = {
            CompositionLocalProvider(LocalContentColor provides colors.tint) { BackButton(onClick = onBack) }
        },
        actions = { CompositionLocalProvider(LocalContentColor provides colors.tint) { actions() } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.quranBars),
    )
}
