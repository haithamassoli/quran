package com.haithamassoli.aywabayan.ui.reminders

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.Foundation.NSProcessInfo

internal actual val isAppleHost: Boolean = true

@OptIn(ExperimentalForeignApi::class)
internal actual val appleMajorVersion: Int =
    NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion.toInt() }
