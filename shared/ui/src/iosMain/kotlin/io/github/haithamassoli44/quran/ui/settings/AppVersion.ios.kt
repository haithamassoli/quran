package io.github.haithamassoli44.quran.ui.settings

import androidx.compose.runtime.Composable
import platform.Foundation.NSBundle

@Composable
internal actual fun appVersionName(): String =
    NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""
