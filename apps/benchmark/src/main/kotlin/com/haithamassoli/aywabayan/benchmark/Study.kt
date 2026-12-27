package com.haithamassoli.aywabayan.benchmark

import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

// The study of a word, which a long press on the page opens: a tall sheet with what is known of the word, of its ayah,
// of its page and of its surah.

private const val OF_THE_WORD = "الكلمة"
private const val OF_THE_AYAH = "الآية"
private const val OF_THE_PAGE = "الصفحة"
internal const val OF_THE_SURAH = "علوم السورة"

/** Opens the study of a word of the page. The bars are to be hidden: a word under them has no press. */
internal fun UiDevice.openStudy() {
    holdWord()
    find(By.text(OF_THE_SURAH))
    waitForIdle()
}

/** Shows what the panel says of [subject], one of the four its buttons name, and scrolls down into it. */
internal fun UiDevice.studyOf(subject: String) {
    find(By.text(subject)).click()
    waitForIdle()
    // Not back up again: past the start of its text a swipe down closes the sheet.
    scrollScreenDown()
}

internal fun UiDevice.closeStudy() {
    pressBack()
    check(wait(Until.gone(By.text(OF_THE_SURAH)), UI_TIMEOUT_MS)) { "The study of the word did not close" }
    waitForIdle()
}

/** Looks through everything the panel holds of one word. Starts and ends on the page. */
internal fun UiDevice.studyWord() {
    hideBars()
    openStudy()
    for (subject in listOf(OF_THE_AYAH, OF_THE_PAGE, OF_THE_SURAH, OF_THE_WORD)) studyOf(subject)
    closeStudy()
}
