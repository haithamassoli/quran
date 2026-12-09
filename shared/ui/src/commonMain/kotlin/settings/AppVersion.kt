package io.github.haithamassoli44.quran.ui.settings

import androidx.compose.runtime.Composable

/**
 * The user-facing version of the installed app ("0.1.0"), shown under «عن التطبيق». It comes from the platform
 * package (Android `versionName`, iOS `CFBundleShortVersionString`), so it always matches what the store shows.
 */
@Composable
internal expect fun appVersionName(): String
