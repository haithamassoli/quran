package com.haithamassoli.aywabayan.ui.pack

/**
 * Tells the app when the system wants memory back: memory runs low, or the app left the screen and may be
 * killed to make room. Each platform binds its own in [platformPackModule].
 */
internal fun interface MemoryPressure {
    /**
     * Calls [onTrim] on the main thread every time, for the rest of the process. Call it once: each call adds
     * another observer.
     */
    fun observe(onTrim: () -> Unit)
}

/**
 * Asks the runtime to collect garbage soon after [PackImageCache.trim] let go of bitmaps. Kotlin/Native's
 * collector runs on Kotlin heap growth and a timer and does not see Skia's native pixel memory, so without a
 * hint a trimmed page may stay in memory for seconds. ART counts bitmap pixels itself, so Android needs nothing.
 */
internal expect fun hintNativeMemoryReleased()
