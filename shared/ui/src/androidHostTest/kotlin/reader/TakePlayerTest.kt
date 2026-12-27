package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.ui.testing.ComposedContent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class TakePlayerTest {
    private val file = CompletableDeferred<Unit>()

    /** The reader's own voice must not go on after the review it is heard in. */
    @Test
    fun theVoiceIsLetGoOnceWithItsReview() =
        runTest {
            val voice = Voice(duration = 5_000)
            var open by mutableStateOf(true)
            var shown: TakePlayer? = null
            val review =
                ComposedContent(this) {
                    if (open) {
                        shown =
                            rememberTakePlayer("take.m4a") {
                                file.await()
                                voice
                            }
                    }
                }
            assertNull(shown, "the review does not wait for its file")

            review.ranDuring { file.complete(Unit) }
            assertSame(voice, shown)
            assertEquals(0, voice.releases)

            review.ranDuring { open = false }
            assertEquals(1, voice.releases)
        }

    /** The review leaves the voice out where there is none, but not before that is known: its notes would move. */
    @Test
    fun onlyAnOpenedFileCanHaveNoVoice() {
        assertFalse(playback(player = null).silent)
        assertFalse(playback(Voice(duration = 5_000)).silent)
        assertTrue(playback(Voice(duration = 0)).silent)
        assertTrue(playback(Voice(duration = -1)).silent, "Android's answer for a length it does not know")
    }

    private fun playback(player: TakePlayer?) =
        TakePlayback(player, TakeRecording("take.m4a") {}, { _, _ -> null }, CoroutineScope(EmptyCoroutineContext))

    private class Voice(
        override val duration: Long,
    ) : TakePlayer {
        var releases = 0
        override val position = 0L
        override val playing = false

        override fun play() = Unit

        override fun pause() = Unit

        override fun seek(position: Long) = Unit

        override fun release() {
            releases++
        }
    }
}
