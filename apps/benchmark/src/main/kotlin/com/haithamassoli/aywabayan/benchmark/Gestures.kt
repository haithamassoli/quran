package com.haithamassoli.aywabayan.benchmark

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

// The gestures the benchmarks measure, in screen coordinates where the app has no label to aim at.

/** Turns to the next pages with [count] fast swipes from left to right, not waiting for the pager to settle. */
internal fun UiDevice.swipeToNextPages(count: Int) = swipePages(count, from = SWIPE_FROM, to = SWIPE_TO)

/** Turns back to the previous pages with [count] fast swipes from right to left. */
internal fun UiDevice.swipeToPreviousPages(count: Int) = swipePages(count, from = SWIPE_TO, to = SWIPE_FROM)

private fun UiDevice.swipePages(
    count: Int,
    from: Float,
    to: Float,
) {
    val y = displayHeight / 2
    repeat(count) {
        swipe((displayWidth * from).toInt(), y, (displayWidth * to).toInt(), y, FAST_SWIPE_STEPS)
    }
}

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

/** Flings the vertical list that holds [inside] down and back up, [times] each way. */
internal fun UiDevice.flingList(
    inside: BySelector,
    times: Int,
) {
    val list = find(By.scrollable(true).hasDescendant(inside))
    // Away from the screen edges, where a swipe is the system's back gesture.
    list.setGestureMargin(displayWidth / GESTURE_MARGIN_DIVISOR)
    repeat(times) { list.fling(Direction.DOWN, FLING_SPEED) }
    repeat(times) { list.fling(Direction.UP, FLING_SPEED) }
    waitForIdle()
}

/** Fast vertical swipes down and back up the middle of the screen, [times] each way: for lists without a label. */
internal fun UiDevice.flingScreen(times: Int) {
    val x = displayWidth / 2
    val top = (displayHeight * FLING_TOP).toInt()
    val bottom = (displayHeight * FLING_BOTTOM).toInt()
    repeat(times) { swipe(x, bottom, x, top, FAST_SWIPE_STEPS) }
    repeat(times) { swipe(x, top, x, bottom, FAST_SWIPE_STEPS) }
    waitForIdle()
}

/** Pinches the text of the page larger, then smaller by the same span: about two sizes each way. */
internal fun UiDevice.pinchText(times: Int = 1) {
    val page = find(By.scrollable(true))
    // Away from the screen edges: a swipe is the system's back gesture at the sides, and pulls the notifications down
    // from the status bar, which the page lies under.
    val side = displayWidth / GESTURE_MARGIN_DIVISOR
    val end = displayHeight / GESTURE_MARGIN_DIVISOR
    page.setGestureMargins(side, end, side, end)
    repeat(times) {
        page.pinchOpen(PINCH_PERCENT, PINCH_SPEED)
        waitForIdle()
        page.pinchClose(PINCH_PERCENT, PINCH_SPEED)
        waitForIdle()
    }
}

internal fun UiDevice.find(
    selector: BySelector,
    timeout: Long = FIND_TIMEOUT_MS,
): UiObject2 = wait(Until.findObject(selector), timeout) ?: error("Not on screen: $selector")

internal fun UiDevice.tapCentre() {
    click(displayWidth / 2, displayHeight / 2)
}

/**
 * Taps above the first line of the page, while the bars that cover it are hidden. In the middle of a page may lie
 * the number of an ayah, and a tap on one opens the ayah's actions instead of the bars.
 */
internal fun UiDevice.tapPageHeader() {
    click(displayWidth / 2, (displayHeight * PAGE_HEADER).toInt())
}

/** A swipe of 4 steps (about 20 ms) is a fling, which the pager turns into one page whatever its length. */
private const val FAST_SWIPE_STEPS = 4
private const val PAGE_HEADER = 0.07f
private const val SWIPE_FROM = 0.15f
private const val SWIPE_TO = 0.85f

/** About 5 ms a step: a scrub of 300 ms, slow enough for the slider's preview card to follow. */
private const val SCRUB_STEPS = 60
private const val FLING_TOP = 0.25f
private const val FLING_BOTTOM = 0.8f
private const val GESTURE_MARGIN_DIVISOR = 10

/** Pixels per second; UiAutomator's default fling is slower than a reader's. */
private const val FLING_SPEED = 10_000

/** Fingers that travel 60% of the list's span. */
private const val PINCH_PERCENT = 0.6f

/** Pixels per second: a reader's unhurried pinch. */
private const val PINCH_SPEED = 1_500

private const val FIND_TIMEOUT_MS = 5_000L
