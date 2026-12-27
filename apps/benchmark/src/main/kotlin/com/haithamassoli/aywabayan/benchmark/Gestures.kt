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

/** One fast swipe up the middle of the screen, which moves what is there on towards its end. */
internal fun UiDevice.scrollScreenDown() {
    val x = displayWidth / 2
    swipe(x, (displayHeight * FLING_BOTTOM).toInt(), x, (displayHeight * FLING_TOP).toInt(), FAST_SWIPE_STEPS)
    waitForIdle()
}

/**
 * Presses a word half-way down the page for a second, longer than the system's long press. In the right half of the
 * screen: where two pages face each other, there is none in the middle.
 */
internal fun UiDevice.holdWord() {
    val x = (displayWidth * WORD_X).toInt()
    swipe(x, displayHeight / 2, x, displayHeight / 2, HOLD_STEPS)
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
 * the number of an ayah, and a tap on one opens the ayah's actions instead of the bars. In the vertical list one may
 * lie up here as well: the next [attempt] taps a little lower, which closes the actions, and the one after lower still.
 */
internal fun UiDevice.tapPageHeader(attempt: Int) {
    val height = PAGE_HEADER + attempt % HEADER_TAPS * HEADER_STEP
    click(displayWidth / 2, (displayHeight * height).toInt())
}

/** A swipe of 4 steps (about 20 ms) is a fling, which the pager turns into one page whatever its length. */
private const val FAST_SWIPE_STEPS = 4

/** About 5 ms a step. */
private const val HOLD_STEPS = 200

/** Within a word on page 300 of an upright phone, and on page 299 beside it on an open foldable or a tablet. */
private const val WORD_X = 0.72f
private const val PAGE_HEADER = 0.07f
private const val HEADER_STEP = 0.04f
private const val HEADER_TAPS = 4
private const val SWIPE_FROM = 0.15f
private const val SWIPE_TO = 0.85f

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
