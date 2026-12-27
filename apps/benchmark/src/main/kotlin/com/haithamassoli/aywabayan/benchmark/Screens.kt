package com.haithamassoli.aywabayan.benchmark

import android.os.SystemClock
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

// The screens around the page, opened and closed again the way a reader looks into them.

private const val SETTINGS = "الإعدادات"
private const val PRACTICE_MODE = "وضع الحفظ"
private const val LEAVE_PRACTICE = "إنهاء وضع الحفظ"
private const val LISTENING_MODE = "وضع الاستماع"
private const val DAILY_PORTIONS = "وردي"
private const val MEMORIZED = "حفظي"
private const val BACK = "رجوع"
private const val APPEARANCE_SECTION = "المظهر والألوان"
private const val DISPLAY_SHEET = "حركة الصفحات"
private const val FRAMES = "السمة"
private const val LAST_SECTION = "المساعدة وعن التطبيق"
private const val REMEMBERED_MS = 1_000L

/** The back button of the listening screen, which the reader has none of. */
internal val LISTENING_SCREEN: BySelector = By.desc(BACK)

/**
 * Looks into each screen a reader opens over the page: the surah card, the display sheet, the settings with their
 * themes and frames, the memorization and the listening mode. Starts and ends on the page in the reading mode. It
 * plays nothing, asks for no permission and changes no setting.
 */
internal fun UiDevice.visitScreens() {
    openPageSlider()
    closePageSlider()

    openDisplaySheet()
    // A back that comes before the sheet leaves the app.
    find(By.text(DISPLAY_SHEET))
    waitForIdle()
    pressBack()
    waitForIdle()

    openSettings(APPEARANCE_SECTION)
    find(By.text(FRAMES))
    flingScreen(times = 1)
    leaveSection()
    closeSettings()

    openFromModes(PRACTICE_MODE)
    find(By.desc(LEAVE_PRACTICE)).click()
    check(wait(Until.gone(By.desc(LEAVE_PRACTICE)), UI_TIMEOUT_MS)) { "The memorization did not end" }

    openListening()
    closeListening()
}

/** Looks into «وردي» and «حفظي», under the modes in their menu. Starts and ends on the page. */
internal fun UiDevice.visitPortions() {
    for (screen in listOf(DAILY_PORTIONS, MEMORIZED)) {
        openFromModes(screen)
        find(By.desc(BACK))
        flingScreen(times = 1)
        find(By.desc(BACK)).click()
        find(By.desc(INDEX))
        waitForIdle()
    }
}

/**
 * Leaves the screen a journey stopped on when it failed halfway: the app opens on the listening and the memorization
 * again at its next start, and in neither would the next test find the reader. `false` when nothing covers the reader.
 */
internal fun UiDevice.leaveScreen(): Boolean {
    val leave = findObject(By.desc(LEAVE_PRACTICE)) ?: findObject(By.desc(BACK)) ?: return false
    leave.click()
    waitForIdle()
    SystemClock.sleep(REMEMBERED_MS)
    return true
}

/**
 * Opens the [section] of the settings. A second after a start the bars hide by themselves, and a tap aimed at one then
 * lands on the page: it is given once more.
 */
internal fun UiDevice.openSettings(section: String) {
    showBars()
    find(By.desc(SETTINGS)).click()
    if (!wait(Until.hasObject(By.text(section)), UI_TIMEOUT_MS)) {
        showBars()
        find(By.desc(SETTINGS)).click()
    }
    find(By.text(section)).click()
}

/** From a section of the settings back to their directory, which names the sections. */
internal fun UiDevice.leaveSection() {
    pressBack()
    find(By.text(LAST_SECTION))
    waitForIdle()
}

/** From the directory of the settings back to the reader, with nothing left on screen for a tap to land on. */
internal fun UiDevice.closeSettings() {
    pressBack()
    check(wait(Until.gone(By.desc(BACK)), UI_TIMEOUT_MS)) { "The settings did not close" }
    waitForIdle()
}

/** Opens the listening screen, and stays long enough for the app to remember it for its next start. */
internal fun UiDevice.openListening() {
    openFromModes(LISTENING_MODE)
    find(LISTENING_SCREEN)
    waitForIdle()
    SystemClock.sleep(REMEMBERED_MS)
}

/** Back to the reader; the next start opens there. */
internal fun UiDevice.closeListening() {
    find(LISTENING_SCREEN).click()
    find(By.desc(INDEX), LAUNCH_TIMEOUT_MS)
    waitForIdle()
    SystemClock.sleep(REMEMBERED_MS)
}
