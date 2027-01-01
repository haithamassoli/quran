package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontFamily
import com.haithamassoli.aywabayan.ui.listening.ArtworkTitle
import com.haithamassoli.aywabayan.ui.listening.artworkImage
import com.haithamassoli.aywabayan.ui.listening.widgetFonts
import com.haithamassoli.aywabayan.ui.widgets.picture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.NSThread
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Two threads that lay out text at once end the app on iOS ([textDispatcher]), but not every time, so the tests do not
 * wait for that crash. They hold the main thread, which they run on, and see that what draws text waits for it.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalCoroutinesApi::class)
internal class TextDispatcherTest {
    /** A test process has no screen, and Compose sets up its text only with the first one. */
    @BeforeTest
    fun setUpText() = ImageComposeScene(width = 1, height = 1).close()

    @Test
    fun theCoverOfASurahWaitsForTheMainThread() {
        val title = ArtworkTitle("البقرة", font = null, labelFont = FontFamily.Default)
        assertNotNull(waitsForMain { artworkImage(surah = 2, title, widgetFonts()) })
    }

    @Test
    fun theAyahOfAWidgetWaitsForTheMainThread() {
        assertNotNull(waitsForMain { ayah(height = 200) })
    }

    /** Too low for one line, so it is only measured: a drawing that waits cannot hide measuring that does not. */
    @Test
    fun measuringTheAyahOfAWidgetWaitsForTheMainThread() {
        assertNull(waitsForMain { ayah(height = 1) })
    }

    private suspend fun ayah(height: Int) =
        picture("بسم الله", FontFamily.Default, width = 300, height = height, largest = 60)

    private fun waitsForMain(draw: suspend () -> ImageBitmap?): ImageBitmap? {
        assertTrue(NSThread.isMainThread)
        val drawn = CoroutineScope(Job() + Dispatchers.Default).async { draw() }
        NSThread.sleepForTimeInterval(HELD_SECONDS)
        if (drawn.isCompleted) fail("Not held by the main thread", drawn.getCompletionExceptionOrNull())

        repeat(TRIES) {
            if (!drawn.isCompleted) NSRunLoop.mainRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(TRY_SECONDS))
        }
        assertTrue(drawn.isCompleted, "Not drawn on the main thread either")
        return drawn.getCompleted()
    }

    private companion object {
        /** Drawing takes some milliseconds. */
        const val HELD_SECONDS = 1.0
        const val TRIES = 100
        const val TRY_SECONDS = 0.1
    }
}
