package com.haithamassoli.aywabayan.data.update

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class AppStoreReleaseTest {
    private val appId = 6846642919L

    // Trimmed from a real answer: Apple sends some forty fields per result.
    private val answer =
        """
        {"resultCount":1,"results":[{"trackId":6846642919,"bundleId":"com.haithamassoli.aywabayan",
        "version":"1.10.0","minimumOsVersion":"16.0","currentVersionReleaseDate":"2026-12-20T08:00:00Z",
        "releaseNotes":"…"}]}
        """.trimIndent()

    @Test
    fun readsTheReleaseOfTheAppAskedFor() =
        runTest {
            var asked: String? = null
            val release = appStoreRelease(appId, "jo") { url -> answer.also { asked = url } }
            assertEquals("https://itunes.apple.com/lookup?id=6846642919&country=jo", asked)
            assertEquals(AppStoreRelease("1.10.0", "16.0", Instant.parse("2026-12-20T08:00:00Z")), release)
        }

    @Test
    fun givesNothingForAnotherAppAnEmptyStoreOrAnAnswerItCannotRead() =
        runTest {
            assertNull(parseLookup(answer, appId = 1))
            assertNull(parseLookup("""{"resultCount":0,"results":[]}""", appId))
            assertNull(parseLookup("<html>Service unavailable</html>", appId))
            assertNull(parseLookup("""{"results":[{"trackId":6846642919,"version":""}]}""", appId))
            assertNull(appStoreRelease(appId, "jo") { null })

            val undated = """{"results":[{"trackId":6846642919,"version":"1.4","currentVersionReleaseDate":"soon"}]}"""
            assertEquals(AppStoreRelease("1.4", null, null), parseLookup(undated, appId), "a date it cannot read")
        }

    @Test
    fun comparesVersionsNumberByNumber() {
        val release = AppStoreRelease("1.10", null, null)
        // As text, "1.10" sorts before "1.9".
        assertTrue(release.isNewerThan("1.9.5"))
        assertFalse(release.isNewerThan("1.10.0"), "a missing number is 0")
        assertFalse(release.isNewerThan("1.11"))
        assertTrue(AppStoreRelease("1.4.1", null, null).isNewerThan("1.4.0-debug"))
    }

    @Test
    fun aReleaseRunsOnlyFromItsMinimumIos() {
        val release = AppStoreRelease("2.0", minimumOsVersion = "17.4", releasedAt = null)
        assertFalse(release.runsOn("16.7.10"))
        assertFalse(release.runsOn("17.3"))
        assertTrue(release.runsOn("17.4"))
        assertTrue(release.runsOn("26.1"))
        assertTrue(AppStoreRelease("2.0", null, null).runsOn("16.0"))
    }
}
