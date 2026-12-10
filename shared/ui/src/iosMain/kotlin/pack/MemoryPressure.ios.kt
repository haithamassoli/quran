package com.haithamassoli.aywabayan.ui.pack

import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationDidReceiveMemoryWarningNotification
import platform.darwin.NSObjectProtocol
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi

// GC.schedule() belongs to the runtime's opt-in API. It only asks the GC thread for a collection and returns at
// once; GC.collect() would block the caller instead.
@OptIn(NativeRuntimeApi::class)
internal actual fun hintNativeMemoryReleased() = GC.schedule()

/**
 * Trims on a memory warning and when the app goes to the background, where a smaller footprint makes it less
 * likely that iOS kills the suspended app.
 */
internal class NotificationMemoryPressure : MemoryPressure {
    // The tokens must stay referenced for as long as the observers should fire; the Koin single that owns this
    // object lives as long as the process.
    private val observers = mutableListOf<NSObjectProtocol>()

    override fun observe(onTrim: () -> Unit) {
        val names =
            listOf(UIApplicationDidReceiveMemoryWarningNotification, UIApplicationDidEnterBackgroundNotification)
        for (name in names) {
            observers +=
                NSNotificationCenter.defaultCenter.addObserverForName(
                    name = name,
                    `object` = null,
                    queue = NSOperationQueue.mainQueue,
                ) { _ -> onTrim() }
        }
    }
}
