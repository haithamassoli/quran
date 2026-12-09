package io.github.haithamassoli44.quran.data.bookmarks

import app.cash.turbine.test
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.BLUE
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.GREEN
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor.PURPLE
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
    fun createAddsAnUnplacedBookmarkAtTheEnd() =
        runTest {
            val red = repository.create(null, RED)
            val study = repository.create("للحفظ", PURPLE)

            assertEquals(
                listOf(Bookmark(red, null, RED, null), Bookmark(study, "للحفظ", PURPLE, null)),
                repository.bookmarks.first(),
            )
        }

    @Test
    fun blankNamesAreStoredAsNoName() =
        runTest {
            val id = repository.create("   ", GREEN)
            assertEquals(
                null,
                repository.bookmarks
                    .first()
                    .single()
                    .name,
            )

            repository.edit(id, "  المراجعة ", GREEN)
            assertEquals(
                "المراجعة",
                repository.bookmarks
                    .first()
                    .single()
                    .name,
            )

            repository.edit(id, "", GREEN)
            assertEquals(
                null,
                repository.bookmarks
                    .first()
                    .single()
                    .name,
            )
        }

    @Test
    fun placeStoresTheAyahWithTheCurrentTimeAndPlacingAgainMovesIt() =
        runTest {
            val id = repository.create(null, YELLOW)
            repository.place(id, alFatihah)
            clock.advanceBy(5.seconds)
            val movedAt = clock.now()
            repository.place(id, ayatAlKursi)

            assertEquals(
                BookmarkPlacement(ayatAlKursi, movedAt),
                repository.bookmarks
                    .first()
                    .single()
                    .placement,
            )
        }

    @Test
    fun editKeepsThePlacement() =
        runTest {
            val id = repository.create(null, RED)
            repository.place(id, ayatAlKursi)
            repository.edit(id, "الكرسي", BLUE)

            val bookmark = repository.bookmarks.first().single()
            assertEquals("الكرسي", bookmark.name)
            assertEquals(BLUE, bookmark.color)
            assertEquals(ayatAlKursi, bookmark.placement?.key)
        }

    @Test
    fun unplaceKeepsTheBookmarkAndDeleteRemovesIt() =
        runTest {
            val red = repository.create(null, RED)
            val green = repository.create(null, GREEN)
            repository.place(red, alFatihah)
            repository.place(green, ayatAlKursi)

            repository.unplace(red)
            assertEquals(listOf(null, ayatAlKursi), repository.bookmarks.first().map { it.placement?.key })

            repository.delete(green)
            assertEquals(listOf(red), repository.bookmarks.first().map { it.id })
        }

    @Test
    fun bookmarksEmitsOnEveryChange() =
        runTest {
            repository.bookmarks.test {
                assertEquals(emptyList(), awaitItem())
                val id = repository.create(null, RED)
                assertEquals(listOf(null), awaitItem().map { it.placement })
                repository.place(id, alFatihah)
                assertEquals(listOf(alFatihah), awaitItem().map { it.placement?.key })
                repository.delete(id)
                assertEquals(emptyList(), awaitItem())
            }
        }

    @Test
    fun unknownColoursAreSkippedAndMissingAyahsAreUnplaced() =
        runTest {
            val dao =
                FakeBookmarkDao(
                    listOf(
                        BookmarkEntity(id = 1, color = "green", surah = 1, ayah = 7, placedAt = 2_000),
                        BookmarkEntity(id = 2, color = "red", surah = 1, ayah = 8, placedAt = 3_000),
                        BookmarkEntity(id = 3, color = "teal", surah = 2, ayah = 2, placedAt = 5_000),
                    ),
                )

            assertEquals(
                listOf(
                    Bookmark(1, null, GREEN, BookmarkPlacement(AyahKey(1, 7), Instant.fromEpochMilliseconds(2_000))),
                    Bookmark(2, null, RED, null),
                ),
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
