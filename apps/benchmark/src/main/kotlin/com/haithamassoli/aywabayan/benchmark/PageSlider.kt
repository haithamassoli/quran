package com.haithamassoli.aywabayan.benchmark

import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

// The card with the page slider, which the toolbar's page and surah button opens over the page.

/** About 5 ms a step: a scrub of 300 ms, slow enough for the slider's preview card to follow. */
private const val SCRUB_STEPS = 60

/**
 * Opens the card above the bottom toolbar that holds the page slider «الانتقال إلى صفحة», with the toolbar's page and
 * surah button. It stays open while the reader scrubs from page to page; leaves it alone when it already shows.
 */
internal fun UiDevice.openPageSlider() {
    if (hasObject(By.desc(PAGE_SLIDER))) return
    showBars()
    find(By.descStartsWith(PAGE_BUTTON)).click()
    find(By.desc(PAGE_SLIDER))
    waitForIdle()
}

/** Closes the card again: while it is open, a tap on the reader's bars only closes it. */
internal fun UiDevice.closePageSlider() {
    pressBack()
    check(wait(Until.gone(By.desc(PAGE_SLIDER)), UI_TIMEOUT_MS)) { "The page slider did not close" }
}

/**
 * Scrubs the page slider «الانتقال إلى صفحة» from [from] to [to] (fractions of its track from the left) and lifts
 * the finger, which opens the page under it. Page 1 is at the right end of the track.
 */
internal fun UiDevice.scrubSlider(
    from: Float,
    to: Float,
) {
    openPageSlider()
    val track = find(By.desc(PAGE_SLIDER)).visibleBounds
    val y = track.centerY()

    fun x(fraction: Float) = track.left + (track.width() * fraction).toInt()
    swipe(x(from), y, x(to), y, SCRUB_STEPS)
    waitForIdle()
}
