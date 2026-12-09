package io.github.haithamassoli44.quran.data.bookmarks

import app.cash.turbine.test
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.BLUE
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.GREEN
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.RED
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.YELLOW
import io.github.haithamassoli44.quran.data.db.BookmarkEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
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
        }

    @Test
    fun placeStoresTheAyahWithTheCurrentTime() =
        runTest {
            val placedAt = clock.now()
            repository.place(YELLOW, ayatAlKursi)

            assertEquals(listOf(Bookmark(YELLOW, ayatAlKursi, placedAt)), repository.bookmarks.first())
        }

    @Test
    fun placingAColourAgainMovesIt() =
        runTest {
            repository.place(RED, alFatihah)
            clock.advanceBy(5.seconds)
            val movedAt = clock.now()
            repository.place(RED, ayatAlKursi)

            assertEquals(listOf(Bookmark(RED, ayatAlKursi, movedAt)), repository.bookmarks.first())
        }

    @Test
    fun bookmarksAreInColourOrderWhateverTheOrderTheyWerePlacedIn() =
        runTest {
            repository.place(BLUE, alFatihah)
            repository.place(RED, AyahKey(114, 6))
            repository.place(GREEN, ayatAlKursi)

            assertEquals(listOf(RED, GREEN, BLUE), repository.bookmarks.first().map { it.color })
        }

    @Test
    fun twoColoursCanMarkTheSameAyah() =
        runTest {
            repository.place(RED, ayatAlKursi)
            repository.place(GREEN, ayatAlKursi)

            assertEquals(listOf(ayatAlKursi, ayatAlKursi), repository.bookmarks.first().map { it.key })
        }

    @Test
    fun removeDeletesOnlyThatColour() =
        runTest {
            repository.place(RED, alFatihah)
            repository.place(YELLOW, ayatAlKursi)
            repository.remove(RED)
            repository.remove(BLUE)

            assertEquals(listOf(YELLOW), repository.bookmarks.first().map { it.color })
        }

    @Test
    fun bookmarksEmitsOnEveryChange() =
        runTest {
            repository.bookmarks.test {
                assertEquals(emptyList(), awaitItem())
                repository.place(RED, alFatihah)
                assertEquals(listOf(alFatihah), awaitItem().map { it.key })
                repository.place(RED, ayatAlKursi)
                assertEquals(listOf(ayatAlKursi), awaitItem().map { it.key })
                repository.remove(RED)
                assertEquals(emptyList(), awaitItem())
            }
        }

    @Test
    fun rowsOfUnknownColoursOrMissingAyahsAreSkipped() =
        runTest {
            val dao =
                FakeBookmarkDao(
                    listOf(
                        BookmarkEntity(color = "green", surah = 1, ayah = 7, placedAt = 2_000),
                        BookmarkEntity(color = "red", surah = 1, ayah = 8, placedAt = 3_000),
                        BookmarkEntity(color = "blue", surah = 115, ayah = 1, placedAt = 4_000),
                        BookmarkEntity(color = "teal", surah = 2, ayah = 2, placedAt = 5_000),
                    ),
                )

            assertEquals(
                listOf(Bookmark(GREEN, AyahKey(1, 7), Instant.fromEpochMilliseconds(2_000))),
                RoomBookmarkRepository(dao, clock).bookmarks.first(),
            )
        }

    @Test
    fun everyColourHasADistinctStorageIdThatReadsBack() {
        assertEquals(
            BookmarkColor.entries.size,
            BookmarkColor.entries
                .map { it.storageId }
                .toSet()
                .size,
        )
        BookmarkColor.entries.forEach { assertEquals(it, BookmarkColor.fromStorageId(it.storageId)) }
        assertEquals(null, BookmarkColor.fromStorageId("teal"))
    }
}
