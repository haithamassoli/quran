package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.data.bookmarks.Bookmark
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** In-memory [BookmarkRepository]; every placement is one second after the previous one. */
internal class FakeBookmarkRepository(
    initial: Map<BookmarkColor, AyahKey> = emptyMap(),
) : BookmarkRepository {
    private var clock = Instant.fromEpochMilliseconds(1_700_000_000_000)
    private val state = MutableStateFlow(initial.mapValues { (color, key) -> Bookmark(color, key, tick()) })

    /** The ayah each colour marks now. */
    val placed: Map<BookmarkColor, AyahKey> get() = state.value.mapValues { it.value.key }

    var failing = false

    override val bookmarks: Flow<List<Bookmark>> = state.map { all -> all.values.sortedBy { it.color } }

    override suspend fun place(
        color: BookmarkColor,
        key: AyahKey,
    ) {
        check(!failing) { "database unavailable" }
        state.update { it + (color to Bookmark(color, key, tick())) }
    }

    override suspend fun remove(color: BookmarkColor) {
        check(!failing) { "database unavailable" }
        state.update { it - color }
    }

    private fun tick(): Instant {
        clock += 1.seconds
        return clock
    }
}
