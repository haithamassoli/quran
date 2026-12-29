package com.haithamassoli.aywabayan.benchmark

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

// The reader's modes, as the benchmarks switch them, and what the pages of text add: the pinch hint they greet a
// reader with and the size of their text.

private const val TAJWEED_MODE = "المصحف المجوّد"
private const val TOOLS = "الأدوات"
private const val DISPLAY = "العرض"
private const val READING_SECTION = "القراءة والصفحات"
private const val TEXT_LARGER = "تكبير النص"
private const val TEXT_SMALLER = "تصغير النص"
private const val TEXT_SIZE_STEPS = 11

/** The pinch hint arrives 0.7 s after its mode, after the pages of text are read. */
private const val TIP_TIMEOUT_MS = 2_500L

private const val FULL_SIZE = 100
private const val DECIMAL = 10

/** The number in a label of the app, in whichever digits it shows. */
internal fun String.number(): Int =
    filter(Char::isDigit).fold(0) { number, digit ->
        number * DECIMAL +
            digit.digitToInt()
    }

/** The top bar names the reading mode in words; in the tafsir mode it shows only the mode's icon. */
private fun modeTitle(mode: String): BySelector = if (mode == TAFSIR_MODE) By.desc(mode) else By.text(mode)

/** Turns the tafsir mode on or off. The app remembers it between launches, so every test sets the one it needs. */
internal fun UiDevice.setTafsirMode(on: Boolean) = setMode(if (on) TAFSIR_MODE else READING_MODE)

/** Switches the reader to [mode], named as the menu of modes names it, from whichever mode it is in. */
internal fun UiDevice.setMode(mode: String) {
    showBars()
    if (hasObject(modeTitle(mode))) return
    val current = openFromModes(mode)
    check(wait(Until.gone(modeTitle(current)), UI_TIMEOUT_MS)) { "The reader did not switch modes" }
    if (mode == TAFSIR_MODE || mode == TEXT_MODE) closePinchTip()
}

/** Taps [mode] in the menu of modes, whose button names the mode the reader is in; returns that one. */
internal fun UiDevice.openFromModes(mode: String): String {
    showBars()
    val current =
        listOf(READING_MODE, TAJWEED_MODE, TEXT_MODE, TAFSIR_MODE).firstOrNull { hasObject(modeTitle(it)) }
            ?: error("The top bar names no mode")
    find(modeTitle(current)).click()
    // The menu names every mode in words.
    find(By.text(mode)).click()
    return current
}

/**
 * The pages of text greet a reader with a hint about the pinch, until it is closed or a pinch made; it moves while it
 * shows, which would be measured with the page. It arrives a moment after the mode.
 */
private fun UiDevice.closePinchTip() {
    wait(Until.findObject(By.desc(CLOSE_TIP)), TIP_TIMEOUT_MS)?.click()
    wait(Until.gone(By.desc(CLOSE_TIP)), UI_TIMEOUT_MS)
}

/**
 * Sets the size of the text of the pages of text on screen back to 100 %, with the steps of the display sheet. Each
 * of the two modes keeps its own size, and a page of larger text is a different page to measure.
 */
internal fun UiDevice.resetTextSize() {
    openDisplaySheet()
    repeat(TEXT_SIZE_STEPS) {
        val size = find(By.textEndsWith("٪")).text.number()
        if (size == FULL_SIZE) {
            pressBack()
            waitForIdle()
            return
        }
        find(By.desc(if (size > FULL_SIZE) TEXT_SMALLER else TEXT_LARGER)).click()
        waitForIdle()
    }
    error("The text did not come back to $FULL_SIZE %")
}

/**
 * Whether the pages follow each other down one list or turn sideways. The app remembers it between launches, so what
 * swipes the pages sets the one it needs, outside the measured frames.
 */
internal fun UiDevice.setVerticalScroll(enabled: Boolean) =
    withReadingSettings { find(By.text(if (enabled) "عمودية" else "أفقية")).click() }

/** Sets the switch named [title], one of those for reading in the settings. */
internal fun UiDevice.setSwitch(
    title: String,
    enabled: Boolean,
) = withReadingSettings {
    val row = find(By.checkable(true).hasDescendant(By.text(title)))
    if (row.isChecked != enabled) row.click()
}

private fun UiDevice.withReadingSettings(change: () -> Unit) {
    openSettings(READING_SECTION)
    change()
    waitForIdle()
    leaveSection()
    closeSettings()
    // They may have hidden meanwhile, a second after a start.
    showBars()
}

internal fun UiDevice.openDisplaySheet() = openFromTools(DISPLAY)

/** Taps [tool] behind the toolbar's ⋯. */
internal fun UiDevice.openFromTools(tool: String) {
    showBars()
    find(By.desc(TOOLS)).click()
    find(By.text(tool)).click()
}
