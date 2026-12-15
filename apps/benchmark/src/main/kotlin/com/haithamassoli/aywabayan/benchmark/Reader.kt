package com.haithamassoli.aywabayan.benchmark

import android.os.SystemClock
import android.widget.EditText
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

// How the benchmarks drive the app. It has no deep links and no launch arguments, so they get around the way a
// reader does (docs/feature-map.md, "Getting around"): through the Arabic content descriptions and texts of
// shared/ui's string resources, and screen coordinates for the page itself. The layout is right to left: page 1
// is at the right, and the next page is a swipe from left to right.

// The `benchmarkRelease` and `nonMinifiedRelease` builds have their own ID (apps/android/build.gradle.kts), so that
// they install next to the store copy.
internal const val PACKAGE = "com.haithamassoli.aywabayan.perf"

// The activity keeps the class name of the code, not the build's ID: `$PACKAGE/.MainActivity` would not resolve.
internal const val ACTIVITY = "$PACKAGE/com.haithamassoli.aywabayan.MainActivity"

/** The page the jank tests start on: in the middle of the mushaf, with full pages on both sides. */
internal const val START_PAGE = 300

// The labels, as in shared/ui/src/commonMain/composeResources/values.
internal const val INDEX = "الفهرس"
private const val QUARTERS = "الأرباع"
private const val JUZ_HEADER = "الجزء"
private const val SKIP_TOUR = "تخطّي الجولة"
private const val SEARCH = "البحث"
private const val READING_MODE = "وضع القراءة"
private const val TAJWEED_MODE = "المصحف المجوّد"
private const val TAFSIR_MODE = "وضع التفسير"
internal const val PAGE_SLIDER = "الانتقال إلى صفحة"
private const val PACK_PREPARING = "جارٍ تجهيز المصحف…"
private const val PACK_MISSING = "لا تتضمن هذه النسخة بيانات المصحف"
private const val PACK_FAILED = "تعذّر تجهيز المصحف"

/** The first launch after an install copies the pack's databases, which takes a few seconds on an emulator. */
private const val LAUNCH_TIMEOUT_MS = 60_000L
private const val UI_TIMEOUT_MS = 5_000L

/** The bars toggle with an animation; a check right after a tap would still see the old state. */
private const val BARS_TIMEOUT_MS = 1_500L

/** Longer than the bars' slide in and out. */
private const val BARS_ANIMATION_MS = 500L

/** The bars hide one second after launch; this leaves time for the animation on a busy emulator. */
private const val AUTO_HIDE_TIMEOUT_MS = 3_000L

/** The reader saves the page half a second after it settles, and decodes the new page meanwhile. */
private const val AFTER_JUMP_MS = 1_500L
private const val DEFAULT_ITERATIONS = 10

/**
 * Each benchmark runs ten times unless the caller supplies the `perf.iterations` instrumentation argument.
 * A quick check of the harness sets it low (`-Pandroid.testInstrumentationRunnerArguments.perf.iterations=2`).
 */
internal val benchmarkIterations: Int
    get() =
        InstrumentationRegistry
            .getArguments()
            .getString("perf.iterations")
            ?.toIntOrNull()
            ?.takeIf { it > 0 }
            ?: DEFAULT_ITERATIONS

/** Starts the app from scratch and waits for the reader, past the pack gate. */
internal fun MacrobenchmarkScope.restartReader() {
    killProcess()
    launchReader()
}

/**
 * Starts the app and waits for the reader, past the pack gate, and for the bars it greets the reader with to hide
 * again a second later (they stay in the tafsir mode): a tap aimed at a bar while they hide would land on the page.
 * On a fresh install they stay until the first tap on the page, which this gives them.
 */
internal fun MacrobenchmarkScope.launchReader() {
    startActivityAndWait()
    device.showBars()
    if (!device.wait(Until.gone(By.desc(INDEX)), AUTO_HIDE_TIMEOUT_MS)) device.hideBars()
}

/** Shows the reader's bars, first waiting for the pack gate to let the reader through. */
internal fun UiDevice.showBars() {
    val deadline = SystemClock.uptimeMillis() + LAUNCH_TIMEOUT_MS
    while (SystemClock.uptimeMillis() < deadline) {
        check(!hasObject(By.text(PACK_MISSING))) {
            "The app has no data pack: build it with -Paywabayan.packDir=<folder that holds quran-data/>"
        }
        check(!hasObject(By.text(PACK_FAILED))) { "The app could not install its data pack" }
        if (hasObject(By.desc(INDEX))) return
        if (hasObject(By.text(PACK_PREPARING))) {
            wait(Until.gone(By.text(PACK_PREPARING)), LAUNCH_TIMEOUT_MS)
            continue
        }
        if (hasObject(By.text(SKIP_TOUR))) {
            find(By.text(SKIP_TOUR)).click()
        } else {
            // A tap on the page toggles the bars. On the empty background before the reader opens it does nothing.
            tapCentre()
        }
        if (wait(Until.hasObject(By.desc(INDEX)), BARS_TIMEOUT_MS)) {
            // The bars slide in: a click before they stop would miss its button.
            SystemClock.sleep(BARS_ANIMATION_MS)
            return
        }
    }
    error("The reader did not show its bars within $LAUNCH_TIMEOUT_MS ms")
}

/** Hides the reader's bars, so they do not cover the page while it is measured. Mushaf mode only. */
internal fun UiDevice.hideBars() {
    if (hasObject(By.desc(INDEX))) {
        tapCentre()
        wait(Until.gone(By.desc(INDEX)), BARS_TIMEOUT_MS)
    }
}

/** The top bar names the reading mode in words; in the tafsir mode it shows only the mode's icon. */
private fun modeTitle(mode: String): BySelector = if (mode == TAFSIR_MODE) By.desc(mode) else By.text(mode)

/** Turns the tafsir mode on or off. The app remembers it between launches, so every test sets the one it needs. */
internal fun UiDevice.setTafsirMode(on: Boolean) {
    showBars()
    val target = if (on) TAFSIR_MODE else READING_MODE
    if (hasObject(modeTitle(target))) return
    val current =
        when {
            hasObject(modeTitle(TAJWEED_MODE)) -> TAJWEED_MODE
            on -> READING_MODE
            else -> TAFSIR_MODE
        }
    find(modeTitle(current)).click()
    // The menu names every mode in words.
    find(By.text(target)).click()
    check(wait(Until.gone(modeTitle(current)), UI_TIMEOUT_MS)) { "The reader did not switch modes" }
}

/** Opens [page] the fastest way the app has: the search, with a page number and the keyboard's search key. */
internal fun UiDevice.goToPage(page: Int) {
    showBars()
    find(By.desc(SEARCH)).click()
    find(By.clazz(EditText::class.java)).text = page.toString()
    pressEnter()
    check(wait(Until.gone(By.clazz(EditText::class.java)), UI_TIMEOUT_MS)) { "The search did not open page $page" }
    waitForIdle()
    SystemClock.sleep(AFTER_JUMP_MS)
}

/** A frequent word gives the benchmark and baseline profile the same long list of highlighted ayahs. */
internal fun UiDevice.searchAyahs() = search("من", resultText = "الآيات")

/** Opens the search and types [query]; returns once its results show. */
internal fun UiDevice.search(
    query: String,
    resultText: String,
    dismissKeyboard: Boolean = true,
) {
    showBars()
    find(By.desc(SEARCH)).click()
    find(By.clazz(EditText::class.java)).text = query
    find(By.textStartsWith(resultText), LAUNCH_TIMEOUT_MS)
    // The keyboard's search key only hides the keyboard when the query is not a page number, which frees the
    // screen for the results.
    if (dismissKeyboard) pressEnter()
    waitForIdle()
}

/** Opens the index drawer on its surah list. */
internal fun UiDevice.openIndex() {
    showBars()
    find(By.desc(INDEX)).click()
    find(By.text(QUARTERS))
    waitForIdle()
}

/** Both lists have juz headers wherever they are scrolled. Keep opening the drawer outside measured frames. */
internal fun UiDevice.flingIndexLists(times: Int) {
    flingList(inside = By.textStartsWith(JUZ_HEADER), times = times)
    find(By.text(QUARTERS)).click()
    flingList(inside = By.textStartsWith(JUZ_HEADER), times = times)
}
