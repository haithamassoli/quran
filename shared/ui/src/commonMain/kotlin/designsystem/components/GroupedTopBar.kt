package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens

/** The title and the back button over a page of grouped cards, on the colour behind them. */
@Composable
internal fun GroupedTopBar(
    title: String,
    onBack: () -> Unit,
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
) {
    val colors = AyWaBayanThemeTokens.colors
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleLargeEmphasized) },
        navigationIcon = { BackButton(onClick = onBack, tint = colors.tint) },
        windowInsets = windowInsets,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = colors.groupedBackground,
                titleContentColor = colors.textLegacy,
            ),
    )
}
