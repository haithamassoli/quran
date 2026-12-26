package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Composable

/**
 * The user-facing version of the installed app ("1.0.0"), used for feedback and update checks. It comes from the
 * platform package (Android `versionName`, iOS `CFBundleShortVersionString`), so it always matches what the store shows.
 */
@Composable
internal expect fun appVersionName(): String
