package com.haithamassoli.aywabayan.ui.settings

import co.touchlab.kermit.Logger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.UIKit.UIApplication
import platform.UIKit.alternateIconName
import platform.UIKit.setAlternateIconName
import platform.UIKit.supportsAlternateIcons
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

internal actual fun appIcons(): AppIcons? =
    if (UIApplication.sharedApplication.supportsAlternateIcons) IosAppIcons else null

/**
 * The alternate icons of the asset catalog, which the target's `ASSETCATALOG_COMPILER_ALTERNATE_APPICON_NAMES` lists.
 * iOS tells the reader of each change in an alert of its own.
 */
private object IosAppIcons : AppIcons {
    private val inUse: AppIcon
        get() {
            val name = UIApplication.sharedApplication.alternateIconName
            return AppIcon.entries.firstOrNull { it.alternateName == name } ?: AppIcon.GREEN
        }

    private val chosen = MutableStateFlow(inUse)
    override val current: StateFlow<AppIcon> = chosen.asStateFlow()

    override fun choose(icon: AppIcon) {
        if (icon == chosen.value) return
        chosen.value = icon
        UIApplication.sharedApplication.setAlternateIconName(icon.alternateName) { error ->
            if (error != null) Logger.w { "Could not change the app icon: ${error.localizedDescription}" }
            // UIKit names no thread for this. The system refuses a change while it still makes another one.
            dispatch_async(dispatch_get_main_queue()) { chosen.value = inUse }
        }
    }
}

/** `null` is the app's own icon, `AppIcon` or in a debug build `AppIcon-Debug`. */
private val AppIcon.alternateName: String? get() = if (this == AppIcon.GREEN) null else "AppIcon-$id"
