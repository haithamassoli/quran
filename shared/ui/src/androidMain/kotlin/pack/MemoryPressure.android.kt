package com.haithamassoli.aywabayan.ui.pack

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration

// ART frees a Bitmap's pixels with the Bitmap and counts them towards its own collections.
internal actual fun hintNativeMemoryReleased() = Unit

/** Trims when the app's UI is hidden or the system runs low on memory (every level from UI_HIDDEN up). */
internal class ComponentMemoryPressure(
    private val context: Context,
) : MemoryPressure {
    override fun observe(onTrim: () -> Unit) {
        val trim = {
            // What decoding keeps for the next page, besides the pages themselves.
            LineArrays.clear()
            onTrim()
        }
        context.registerComponentCallbacks(
            object : ComponentCallbacks2 {
                override fun onTrimMemory(level: Int) {
                    if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) trim()
                }

                override fun onConfigurationChanged(newConfig: Configuration) = Unit

                // Older Android versions call this instead of a trim level when memory runs out.
                @Deprecated("Use onTrimMemory on current Android versions")
                override fun onLowMemory() = trim()
            },
        )
    }
}
