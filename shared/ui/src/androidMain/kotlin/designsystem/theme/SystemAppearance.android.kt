package com.haithamassoli.aywabayan.ui.designsystem.theme

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.haithamassoli.aywabayan.data.settings.ThemeMode

@Composable
internal actual fun SystemAppearanceEffect(
    themeMode: ThemeMode,
    isDark: Boolean,
) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(activity, isDark) {
        // Transparent bars with dark icons on a light theme and light icons on a dark one.
        val style =
            if (isDark) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            }
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}

@Composable
internal actual fun isPhoneDark(): Boolean = isSystemInDarkTheme()
