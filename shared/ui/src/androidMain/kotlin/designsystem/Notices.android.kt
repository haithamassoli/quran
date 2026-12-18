package com.haithamassoli.aywabayan.ui.designsystem

import android.content.ClipData
import android.os.Build
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.toClipEntry

internal actual fun plainTextClip(text: String): ClipEntry = ClipData.newPlainText(CLIP_LABEL, text).toClipEntry()

internal actual val systemConfirmsCopy: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** What the system names the clip with, where it shows one. */
private const val CLIP_LABEL = "آي وبيان"
