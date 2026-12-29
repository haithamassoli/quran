package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkPlacement
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * In-memory [BookmarkRepository] that starts like a new install, with [RED_ID] … [BLUE_ID], and places
 * [initial] on them in order. Every placement is one second after the previous one.
 */
internal class FakeBookmarkRepository(
    initial: Map<Long, AyahKey> = emptyMap(),
) : BookmarkRepository {
    private var clock = Instant.fromEpochMilliseconds(1_700_000_000_000)
    private val state =
        MutableStateFlow(
            listOf(BookmarkColor.RED, BookmarkColor.YELLOW, BookmarkColor.GREEN, BookmarkColor.BLUE)
                .mapIndexed { index, color ->
                    val id = index + 1L
                    Bookmark(id, null, color, initial[id]?.let { BookmarkPlacement(it, tick()) })
                },
        )

    /** The ayah each placed bookmark marks now, by id. */
    val placed: Map<Long, AyahKey>
        get() = state.value.mapNotNull { b -> b.placement?.let { b.id to it.key } }.toMap()

    /** Every bookmark now. */
    val all: List<Bookmark> get() = state.value

    var failing = false

    /**
     * While set, the next [place] waits for it, and only that one: a write still running when its view model is
     * cleared, or when a newer write comes.
     */
    var gate: CompletableDeferred<Unit>? = null

    override val bookmarks: Flow<List<Bookmark>> = state

    override suspend fun place(
        id: Long,
        key: AyahKey,
        source: String?,
    ): BookmarkPlacement {
        gate?.let {
            gate = null
            it.await()
        }
        val placement = BookmarkPlacement(key, tick(), source)
        change(id) { it.copy(placement = placement) }
        return placement
    }

    override suspend fun unplace(id: Long) = change(id) { it.copy(placement = null) }

    override suspend fun putBack(
        id: Long,
        before: BookmarkPlacement?,
        after: BookmarkPlacement?,
    ): Boolean {
        val untouched = state.value.any { it.id == id && it.placement == after }
        change(id) { if (untouched) it.copy(placement = before) else it }
        return untouched
    }

    override suspend fun create(
        name: String?,
        color: BookmarkColor,
    ): Long {
        check(!failing) { "database unavailable" }
        val id = (state.value.maxOfOrNull { it.id } ?: 0) + 1
        state.update { it + Bookmark(id, name?.ifBlank { null }, color, null) }
        return id
    }

    override suspend fun edit(
        id: Long,
        name: String?,
        color: BookmarkColor,
    ) = change(id) { it.copy(name = name?.ifBlank { null }, color = color) }

    override suspend fun delete(id: Long) {
        check(!failing) { "database unavailable" }
        state.update { all -> all.filterNot { it.id == id } }
    }

    private fun change(
        id: Long,
        transform: (Bookmark) -> Bookmark,
    ) {
        check(!failing) { "database unavailable" }
        state.update { all -> all.map { if (it.id == id) transform(it) else it } }
    }

    private fun tick(): Instant {
        clock += 1.seconds
        return clock
    }

    companion object {
        const val RED_ID = 1L
        const val YELLOW_ID = 2L
        const val GREEN_ID = 3L
        const val BLUE_ID = 4L
    }
}
