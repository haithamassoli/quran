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
private const val BACK = "رجوع"
private const val REMEMBERED_MS = 1_000L

/** The back button of the listening screen, which the reader has none of. */
internal val LISTENING_SCREEN: BySelector = By.desc(BACK)

/**
 * Looks into each screen a reader opens over the page: the surah card, the display sheet, the settings, the
 * memorization and the listening mode. Starts and ends on the page in the reading mode. It plays nothing, asks for no
 * permission and changes no setting.
 */
internal fun UiDevice.visitScreens() {
    openPageSlider()
    closePageSlider()

    openDisplaySheet()
    waitForIdle()
    pressBack()
    waitForIdle()

    showBars()
    find(By.desc(SETTINGS)).click()
    find(By.desc(BACK))
    flingScreen(times = 1)
    pressBack()
    waitForIdle()

    openFromModes(PRACTICE_MODE)
    find(By.desc(LEAVE_PRACTICE)).click()
    check(wait(Until.gone(By.desc(LEAVE_PRACTICE)), UI_TIMEOUT_MS)) { "The memorization did not end" }

    openListening()
    closeListening()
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
