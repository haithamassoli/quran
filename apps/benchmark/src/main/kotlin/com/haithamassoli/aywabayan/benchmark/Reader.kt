package com.haithamassoli.aywabayan.benchmark

import android.os.SystemClock
import android.widget.EditText
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

// How the benchmarks drive the app. A link would skip the work they measure on the way, so they get around the way a
// reader does (docs/feature-map.md, "Getting around"): through the Arabic content descriptions and texts of
// shared/ui's string resources, and screen coordinates for the page itself. The layout is right to left: page 1
// is at the right, and the next page is a swipe from left to right.

// The `benchmarkRelease` and `nonMinifiedRelease` builds have their own ID (apps/android/build.gradle.kts), so that
// they install next to the store copy.
internal const val PACKAGE = "com.haithamassoli.aywabayan.perf"

// The activity keeps the class name of the code, not the build's ID: `$PACKAGE/.AppActivity` would not resolve.
private const val ACTIVITY = "$PACKAGE/com.haithamassoli.aywabayan.AppActivity"

/** The page the jank tests start on: in the middle of the mushaf, with full pages on both sides. */
internal const val START_PAGE = 300

// The labels, as in shared/ui/src/commonMain/composeResources/values.
internal const val INDEX = "الفهرس"
private const val QUARTERS = "الأرباع"
private const val JUZ_HEADER = "الجزء"

// The tour a fresh install opens on: «تخطَّ» jumps to its last page, whose button opens the mushaf.
private val TOUR_BUTTONS = listOf("تخطَّ", "افتح المصحف")

/** Of the cards that teach a gesture. The first lies over the head of the page, where [tapPageHeader] taps. */
internal const val CLOSE_TIP = "إغلاق التلميح"
private const val SEARCH = "البحث"
internal const val READING_MODE = "المصحف"
internal const val TAFSIR_MODE = "وضع التفسير"
internal const val TEXT_MODE = "المصحف النصي"
internal const val PAGE_SLIDER = "الانتقال إلى صفحة"

/** How the toolbar's button for the page and surah begins: «الصفحة ٣٠٠، الإسراء». */
internal const val PAGE_BUTTON = "الصفحة "
private const val PACK_PREPARING = "جارٍ تجهيز المصحف…"
private const val PACK_MISSING = "لا تتضمن هذه النسخة بيانات المصحف"
private const val PACK_FAILED = "تعذّر تجهيز المصحف"

/** The first launch after an install copies the pack's databases, which takes a few seconds on an emulator. */
internal const val LAUNCH_TIMEOUT_MS = 60_000L
internal const val UI_TIMEOUT_MS = 5_000L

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

/** Brings the app to the front from a `@Before` or `@After`, which have no [MacrobenchmarkScope] to do it with. */
internal fun openApp(): UiDevice =
    UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).also {
        it.executeShellCommand("am start -W -n $ACTIVITY")
    }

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

/**
 * Shows the reader's bars, first waiting for the pack gate to let the reader through and leaving whichever screen a
 * test that failed left open over it ([leaveScreen]).
 */
internal fun UiDevice.showBars() {
    val deadline = SystemClock.uptimeMillis() + LAUNCH_TIMEOUT_MS
    var taps = 0
    while (SystemClock.uptimeMillis() < deadline) {
        check(!hasObject(By.text(PACK_MISSING))) {
            "The app has no data pack: build it with -Paywabayan.packDir=<folder that holds quran-data/>"
        }
        check(!hasObject(By.text(PACK_FAILED))) { "The app could not install its data pack" }
        if (leaveScreen()) continue
        if (hasObject(By.desc(INDEX))) return
        when {
            hasObject(By.text(PACK_PREPARING)) -> {
                wait(Until.gone(By.text(PACK_PREPARING)), LAUNCH_TIMEOUT_MS)
            }

            TOUR_BUTTONS.firstNotNullOfOrNull { findObject(By.text(it)) }?.also { it.click() } != null -> {
                // The last page of the tour slides in.
                SystemClock.sleep(BARS_ANIMATION_MS)
            }

            findObject(By.desc(CLOSE_TIP))?.also { it.click() } != null -> {
                wait(Until.gone(By.desc(CLOSE_TIP)), UI_TIMEOUT_MS)
            }

            else -> {
                // A tap on the page toggles the bars. On the empty background before the reader opens it does
                // nothing.
                tapPageHeader(taps++)
                // The bars slide in: a click before they stop would miss its button.
                if (wait(Until.hasObject(By.desc(INDEX)), BARS_TIMEOUT_MS)) SystemClock.sleep(BARS_ANIMATION_MS)
            }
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

/** Fails when the reader did not get past [page]: a swipe the emulator drops turns nothing, and tells nobody. */
internal fun UiDevice.checkTurnedPast(page: Int) {
    showBars()
    val shown = find(By.descStartsWith(PAGE_BUTTON)).contentDescription.substringBefore('،').number()
    check(shown > page) { "The pages did not turn: page $shown is on screen" }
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
