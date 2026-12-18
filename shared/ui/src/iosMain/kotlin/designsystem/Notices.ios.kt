package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry

@OptIn(ExperimentalComposeUiApi::class)
// iOS shows no name for a clip.
internal actual fun plainTextClip(
    text: String,
    label: String,
): ClipEntry = ClipEntry.withPlainText(text)

internal actual val systemConfirmsCopy: Boolean = false
