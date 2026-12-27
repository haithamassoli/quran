package com.haithamassoli.aywabayan.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the app's baseline profile (apps/android/src/release/generated/baselineProfiles): the classes and
 * methods that the journeys of the benchmarks run, so that a fresh install compiles them ahead of time instead of
 * interpreting them while the reader waits. `./gradlew :apps:android:generateBaselineProfile` runs it on the
 * `nonMinifiedRelease` build of the app (DEVELOPMENT.md, "Measuring performance"); the benchmarks skip it.
 *
 * The journeys go where a reader goes, with the same helpers as the benchmarks. Each starts and leaves the app in the
 * mushaf mode on page [START_PAGE], with pages that turn sideways.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /** Cold start to the first page; also the startup profile, which decides the order of the classes in the dex. */
    @Test
    fun startup() =
        rule.collect(
            packageName = PACKAGE,
            maxIterations = MAX_ITERATIONS,
            includeInStartupProfile = true,
        ) {
            restartReader()
        }

    @Test
    fun reading() =
        rule.collect(packageName = PACKAGE, maxIterations = MAX_ITERATIONS) {
            restartReader()
            device.setTafsirMode(on = false)
            device.goToPage(START_PAGE)

            // Turning pages both ways, then the page slider: the preview card, and a jump to a page not decoded yet.
            device.hideBars()
            device.swipeToNextPages(PAGE_SWIPES)
            device.waitForIdle()
            device.checkTurnedPast(START_PAGE)
            device.swipeToPreviousPages(PAGE_SWIPES)
            device.waitForIdle()
            device.scrubSlider(from = SLIDER_FROM, to = SLIDER_TO)
            device.closePageSlider()

            // The index drawer: the surah list, then the quarter list.
            device.openIndex()
            device.flingIndexLists(FLINGS)
            device.pressBack()
            device.waitForIdle()

            // The search: thousands of ayah results with their highlighted Quran text.
            device.searchAyahs()
            device.flingScreen(times = FLINGS)
            device.pressBack()
            device.waitForIdle()

            // The tafsir mode: its list of ayahs and tafsirs, and a page turn.
            device.setTafsirMode(on = true)
            device.flingScreen(times = FLINGS)
            device.swipeToNextPages(1)
            device.waitForIdle()
            device.flingScreen(times = FLINGS)
            // The text mushaf, and a pinch that sets the size of its text larger and back.
            device.setMode(TEXT_MODE)
            device.flingScreen(times = FLINGS)
            device.pinchText()
            device.setTafsirMode(on = false)
            device.goToPage(START_PAGE)
        }

    /** The screens around the page, which a reader meets on the first day as well. */
    @Test
    fun screens() =
        rule.collect(packageName = PACKAGE, maxIterations = MAX_ITERATIONS) {
            restartReader()
            device.setTafsirMode(on = false)
            device.goToPage(START_PAGE)
            device.visitScreens()
        }

    /** What a held word opens, the pages in one list down the screen, and the reader's daily portions. */
    @Test
    fun studying() =
        rule.collect(packageName = PACKAGE, maxIterations = MAX_ITERATIONS) {
            restartReader()
            device.setTafsirMode(on = false)
            device.goToPage(START_PAGE)
            device.studyWord()

            device.setVerticalScroll(true)
            device.hideBars()
            device.flingScreen(times = FLINGS)
            device.setVerticalScroll(false)

            device.visitPortions()
        }

    /**
     * Puts the app in the mushaf mode on [START_PAGE], turning sideways: before a journey, as the cold start opens
     * whatever the app was closed on, and in another mode the startup profile would lack the mushaf, and in the
     * vertical layout the swipes would turn no page; after it, even when it failed halfway.
     */
    @Before
    @After
    fun restoreReader() {
        val device = openApp()
        device.setTafsirMode(on = false)
        device.setVerticalScroll(false)
        device.goToPage(START_PAGE)
    }

    private companion object {
        /**
         * The rule repeats a journey until its profile stops changing, up to this many times. Its default of 15
         * takes most of an hour on an emulator, for rules that a few runs already find.
         */
        const val MAX_ITERATIONS = 5
        const val PAGE_SWIPES = 10
        const val FLINGS = 2

        /** From the middle of the slider's track towards its right end, where page 1 is. */
        const val SLIDER_FROM = 0.5f
        const val SLIDER_TO = 0.7f
    }
}
