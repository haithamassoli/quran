package com.haithamassoli.aywabayan.benchmark

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

// The gestures the benchmarks measure, in screen coordinates where the app has no label to aim at.

/** Turns to the next pages with [count] fast swipes from left to right, not waiting for the pager to settle. */
internal fun UiDevice.swipeToNextPages(count: Int) {
    val y = displayHeight / 2
    repeat(count) {
        swipe((displayWidth * SWIPE_FROM).toInt(), y, (displayWidth * SWIPE_TO).toInt(), y, FAST_SWIPE_STEPS)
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

internal fun UiDevice.find(
    selector: BySelector,
    timeout: Long = FIND_TIMEOUT_MS,
): UiObject2 = wait(Until.findObject(selector), timeout) ?: error("Not on screen: $selector")

internal fun UiDevice.tapCentre() {
    click(displayWidth / 2, displayHeight / 2)
}

/** A swipe of 4 steps (about 20 ms) is a fling, which the pager turns into one page whatever its length. */
private const val FAST_SWIPE_STEPS = 4
private const val SWIPE_FROM = 0.15f
private const val SWIPE_TO = 0.85f
private const val FLING_TOP = 0.25f
private const val FLING_BOTTOM = 0.8f
private const val GESTURE_MARGIN_DIVISOR = 10

/** Pixels per second; UiAutomator's default fling is slower than a reader's. */
private const val FLING_SPEED = 10_000

private const val FIND_TIMEOUT_MS = 5_000L
