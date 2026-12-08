package io.github.haithamassoli44.quran.data.bookmarks

import app.cash.turbine.test
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.db.BookmarkEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class RoomBookmarkRepositoryTest {
    private val clock = TestClock()
    private val repository = RoomBookmarkRepository(FakeBookmarkDao(), clock)

    private val ayatAlKursi = AyahKey(2, 255)
    private val alFatihah = AyahKey(1, 1)

    @Test
    fun startsEmpty() =
        runTest {
            assertEquals(emptyList(), repository.bookmarks.first())
            assertFalse(repository.isBookmarked(ayatAlKursi).first())
        }

    @Test
    fun addStoresTheBookmarkWithTheCurrentTime() =
        runTest {
            val createdAt = clock.now()
            repository.add(ayatAlKursi)

            assertEquals(listOf(Bookmark(ayatAlKursi, createdAt)), repository.bookmarks.first())
            assertTrue(repository.isBookmarked(ayatAlKursi).first())
            assertFalse(repository.isBookmarked(alFatihah).first())
        }

    @Test
    fun addingTwiceKeepsTheFirstBookmark() =
        runTest {
            val createdAt = clock.now()
            repository.add(ayatAlKursi)
            clock.advanceBy(5.seconds)
            repository.add(ayatAlKursi)

            assertEquals(listOf(Bookmark(ayatAlKursi, createdAt)), repository.bookmarks.first())
        }

    @Test
    fun bookmarksAreNewestFirst() =
        runTest {
            repository.add(alFatihah)
            clock.advanceBy(1.seconds)
            repository.add(AyahKey(114, 6))
            clock.advanceBy(1.seconds)
            repository.add(ayatAlKursi)

            assertEquals(
                listOf(ayatAlKursi, AyahKey(114, 6), alFatihah),
                repository.bookmarks.first().map { it.key },
            )
        }

    @Test
    fun removeDeletesOnlyThatBookmark() =
        runTest {
            repository.add(alFatihah)
            repository.add(ayatAlKursi)
            repository.remove(alFatihah)
            repository.remove(AyahKey(3, 3))

            assertEquals(listOf(ayatAlKursi), repository.bookmarks.first().map { it.key })
        }

    @Test
    fun toggleAddsThenRemovesAndReportsTheNewState() =
        runTest {
            assertTrue(repository.toggle(ayatAlKursi))
            assertTrue(repository.isBookmarked(ayatAlKursi).first())

            assertFalse(repository.toggle(ayatAlKursi))
            assertFalse(repository.isBookmarked(ayatAlKursi).first())
            assertEquals(emptyList(), repository.bookmarks.first())
        }

    @Test
    fun isBookmarkedEmitsOnEveryChange() =
        runTest {
            repository.isBookmarked(ayatAlKursi).test {
                assertFalse(awaitItem())
                repository.add(ayatAlKursi)
                assertTrue(awaitItem())
                repository.add(alFatihah)
                expectNoEvents()
                repository.remove(ayatAlKursi)
                assertFalse(awaitItem())
            }
        }

    @Test
    fun bookmarksEmitsOnEveryChange() =
        runTest {
            repository.bookmarks.test {
                assertEquals(emptyList(), awaitItem())
                repository.add(alFatihah)
                assertEquals(listOf(alFatihah), awaitItem().map { it.key })
                repository.toggle(alFatihah)
                assertEquals(emptyList(), awaitItem())
            }
        }

    @Test
    fun rowsThatPointAtNoAyahAreSkipped() =
        runTest {
            val dao =
                FakeBookmarkDao(
                    listOf(
                        BookmarkEntity(surah = 1, ayah = 7, createdAt = 2_000),
                        BookmarkEntity(surah = 1, ayah = 8, createdAt = 3_000),
                        BookmarkEntity(surah = 115, ayah = 1, createdAt = 4_000),
                    ),
                )

            assertEquals(
                listOf(Bookmark(AyahKey(1, 7), Instant.fromEpochMilliseconds(2_000))),
                RoomBookmarkRepository(dao, clock).bookmarks.first(),
            )
        }
}
