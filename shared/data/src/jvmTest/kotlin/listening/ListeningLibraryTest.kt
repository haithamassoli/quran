package com.haithamassoli.aywabayan.data.listening

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.data.settings.createSettingsDataStore
import kotlinx.coroutines.test.runTest
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListeningLibraryTest {
    @Test
    fun recognizesMp3FramesAndTagsButRejectsErrorPages() {
        assertTrue(isMp3("ID3abcd".encodeToByteArray()))
        assertTrue(isMp3(byteArrayOf(-1, -5, 0, 1)))
        assertFalse(isMp3("<html>".encodeToByteArray()))
        assertFalse(isMp3(byteArrayOf()))
    }

    @Test
    fun interruptedDownloadResumesAcrossRestartsWithoutRefetchingAndPlaysOffline() =
        runTest {
            val root = createTempDirectory().toFile()
            try {
                val settings = createSettingsDataStore { File(root, "listening.preferences_pb").path }
                val fetched = mutableSetOf<String>()
                var online = true

                fun open() =
                    DiskListeningLibrary(settings, { root.path }) { url ->
                        check(online && fetched.add(url))
                        url.encodeToByteArray()
                    }
                val library = open()
                val saved = ListeningPreferences(2, mapOf(1 to 4, 2 to 23), "husary", "INK", speed = 150)
                library.save(saved)
                library.clip("husary", AyahKey(1, 1))
                assertFailsWith<IOException> {
                    library.download("husary") { if (it == 10) throw IOException("Disconnected") }
                }
                val restarted = open()
                assertEquals(saved, restarted.restore())
                assertEquals(10, restarted.downloaded("husary"))
                restarted.download("husary") {}
                assertEquals(TOTAL_AYAHS, fetched.size)
                assertEquals(TOTAL_AYAHS, restarted.downloaded("husary"))
                online = false
                val path = restarted.clip("husary", AyahKey(114, 6))
                assertTrue(File(path).readText().endsWith("114006.mp3"))
                restarted.remove("husary")
                assertEquals(0, restarted.downloaded("husary"))
            } finally {
                root.deleteRecursively()
            }
        }

    @Test
    fun recentClipsHaveABoundAndDoNotMixReciters() =
        runTest {
            val root = createTempDirectory().toFile()
            try {
                val settings = createSettingsDataStore { File(root, "listening.preferences_pb").path }
                val library = DiskListeningLibrary(settings, { root.path }) { it.encodeToByteArray() }
                val first = library.clip("husary", AyahKey(2, 1))
                for (ayah in 2..100) library.clip("husary", AyahKey(2, ayah))
                val other = library.clip("alafasy", AyahKey(2, 1))
                assertFalse(File(first).exists())
                assertTrue(File(other).readText().contains("Alafasy"))
                assertEquals(100, File(root, "recent").list()?.size)
                assertEquals(0, library.downloaded("husary"))
            } finally {
                root.deleteRecursively()
            }
        }
}
