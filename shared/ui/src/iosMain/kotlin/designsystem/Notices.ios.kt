package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun plainTextClip(text: String): ClipEntry = ClipEntry.withPlainText(text)

internal actual val systemConfirmsCopy: Boolean = false
