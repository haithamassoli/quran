package com.haithamassoli.aywabayan.ui.designsystem

import android.content.ContentResolver
import android.content.ContextWrapper
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.ui.listening.SurahDownload
import com.haithamassoli.aywabayan.ui.listening.SurahDownloadMark
import com.haithamassoli.aywabayan.ui.reader.SessionControls
import com.haithamassoli.aywabayan.ui.reader.SessionPill
import com.haithamassoli.aywabayan.ui.testing.ComposedContent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/**
 * What changes while the app is not on screen is composed once, and not again in every frame: a recitation goes on behind
 * a locked screen for hours, and a download for minutes.
 */
internal class AnimatedKindTest {
    @Test
    fun theControlsOfARecitation() =
        runTest {
            var surah by mutableStateOf("الفاتحة")
            val shown = mutableListOf<String>()

            // New in each composition, as the reader makes them.
            fun controls(of: String) = SessionControls(listening = true) { shown += of }
            val content = ComposedContent(this) { SharedTransitionLayout { SessionPill(controls(surah)) } }
            content.leaveScreen()

            content.ranDuring { surah = "البقرة" }
            assertEquals("البقرة", shown.last())
            assertEquals(emptyList(), content.ranDuring {})
        }

    @Test
    fun theRingOfADownload() =
        runTest {
            var download by mutableStateOf<SurahDownload>(SurahDownload.Running(0f))
            val content =
                ComposedContent(this) {
                    CompositionLocalProvider(LocalContext provides NoSettings) {
                        SurahDownloadMark(Surahs.all.first(), download)
                    }
                }
            content.leaveScreen()

            assertContains(content.ranDuring { download = SurahDownload.Running(1f) }, "Ring")
            assertEquals(emptyList(), content.ranDuring {})
        }

    /** The host has no settings to ask whether the reader wants less motion. */
    private object NoSettings : ContextWrapper(null) {
        override fun getContentResolver(): ContentResolver? = null
    }
}
