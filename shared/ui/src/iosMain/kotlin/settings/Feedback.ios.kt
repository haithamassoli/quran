package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.posix.uname
import platform.posix.utsname

/**
 * The model as Apple numbers it («iPhone16,2»): `UIDevice.model` says only «iPhone». It names a kind of device, not
 * this one. The simulator reports its processor («arm64»).
 */
@OptIn(ExperimentalForeignApi::class)
internal actual fun deviceDetails(): DeviceDetails {
    val device = UIDevice.currentDevice
    val machine =
        memScoped {
            val name = alloc<utsname>()
            if (uname(name.ptr) == 0) name.machine.toKString() else ""
        }
    val model = if (machine.isEmpty()) device.model else "${device.model} ($machine)"
    return DeviceDetails("${device.systemName} ${device.systemVersion}", model)
}

/**
 * `openURL` with a `mailto:` link opens the mail app the reader chose in the system settings. Its answer comes back
 * later: false when there is none (Mail deleted, no other app chosen).
 */
@Composable
internal actual fun rememberMailComposer(): (mail: Mail, failed: () -> Unit) -> Unit =
    remember {
        { mail, failed ->
            val url = NSURL.URLWithString(mail.toUri())
            if (url == null) {
                failed()
            } else {
                UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>()) { opened -> if (!opened) failed() }
            }
        }
    }
