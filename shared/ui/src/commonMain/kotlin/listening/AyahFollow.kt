package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * Whether the list of ayahs goes along with the voice. The rule is the mushaf's (`ReaderListening`): scrolling away
 * never stops the recitation, and the recitation never pulls the reader back. The way back is offered instead, and
 * where the voice comes into the reader's sight again the list follows once more.
 */
@Stable
internal class AyahFollow(
    private var passage: String? = null,
    browsing: Boolean = false,
    away: Boolean = false,
    part: Float = 0f,
    private var heard: String = "",
) {
    /**
     * The reader has the list in hand: the controls make room for it, and the screen does not rest. It ends by itself
     * a moment after the last scroll, unless the reader is [away].
     */
    var browsing by mutableStateOf(browsing)
        private set

    /** The recited ayah was left out of sight. */
    var away by mutableStateOf(away)
        private set

    /** Counts the times the reader asked for the recited ayah: wherever the list is, it goes there. */
    var asked by mutableIntStateOf(0)
        private set

    /** How far a recited ayah longer than the list was scrolled, from 0 to 1: at rest the screen shows the same part. */
    var part = part
        private set

    /** The list shows [passage]: a surah, or an excerpt. Another one than before always starts at the voice. */
    fun enter(passage: String): Boolean {
        if (passage == this.passage) return false
        this.passage = passage
        browsing = false
        away = false
        return true
    }

    /**
     * The voice is at [place] of [passage]. An ayah starts at its beginning, also one that comes while nobody sees the
     * list: at rest, or under another screen.
     */
    fun hears(
        passage: String,
        place: Int,
    ) {
        val now = "$passage $place"
        if (now == heard) return
        heard = now
        part = 0f
        // Also of a surah that has no list to show.
        if (passage != this.passage) {
            browsing = false
            away = false
        }
    }

    fun scrolls() {
        browsing = true
    }

    /** The list came to rest with the recited ayah in sight, scrolled to [part] of it, or without it. */
    fun rests(
        inSight: Boolean,
        part: Float,
    ) {
        away = !inSight
        if (inSight) this.part = part
    }

    /**
     * The voice moved to another ayah, which is [inSight] or not.
     *
     * @return whether the list goes along. While the reader scrolls it never does: where they stop decides.
     */
    fun moves(
        inSight: Boolean,
        scrolling: Boolean,
    ): Boolean {
        if (scrolling) return false
        if (inSight) away = false
        return !away
    }

    /** The reader asks for the recited ayah, by the way back, by an ayah they pressed or by a step. */
    fun ask() {
        browsing = false
        away = false
        asked++
    }

    /** The reader has left the list alone for a while. */
    fun settle() {
        if (!away) browsing = false
    }

    companion object {
        val Saver =
            listSaver<AyahFollow, Any>(
                save = { listOf(it.passage.orEmpty(), it.browsing, it.away, it.part, it.heard) },
                restore = { (passage, browsing, away, part, heard) ->
                    AyahFollow(passage as String, browsing as Boolean, away as Boolean, part as Float, heard as String)
                },
            )
    }
}

@Composable
internal fun rememberAyahFollow(state: ListeningState): AyahFollow {
    val follow = rememberSaveable(saver = AyahFollow.Saver) { AyahFollow() }
    SideEffect { if (state.ready) follow.hears(state.passage, state.place) }
    return follow
}

/** Where the recited ayah is in the [list], and where it belongs. */
private class AyahSight(
    private val list: LazyListState,
    private val follow: AyahFollow,
    private val edge: Float,
    private val place: () -> Int,
) {
    val height get() = list.layoutInfo.viewportSize.height

    fun item(): LazyListItemInfo? = list.layoutInfo.visibleItemsInfo.find { it.index == place() }

    /** Where [item] starts, from the top of the list. Its own offset counts from below the empty room before the first. */
    private fun top(item: LazyListItemInfo) = (item.offset - list.layoutInfo.viewportStartOffset).toFloat()

    /** How much of [item] is more than the list can show at once. */
    private fun beyond(item: LazyListItemInfo) = item.size - (height - edge * 2)

    private fun goal(item: LazyListItemInfo): Float =
        if (beyond(item) <= 0) (height - item.size) / 2f else edge - follow.part * beyond(item)

    /** The way left to where the recited ayah belongs; null while it is out of sight. */
    fun way(): Float? = item()?.let { top(it) - goal(it) }

    fun inSight(): Boolean {
        val item = item() ?: return false
        val shown = min(top(item) + item.size, height.toFloat()) - max(top(item), 0f)
        return shown >= min(item.size, height) * SEEN
    }

    fun part(): Float {
        val item = item()?.takeIf { beyond(it) > 0 } ?: return 0f
        return ((edge - top(item)) / beyond(item)).coerceIn(0f, 1f)
    }

    private companion object {
        /** The share of an ayah, or of the list it fills, that has to show. */
        const val SEEN = 0.5f
    }
}

/**
 * Moves the [list] for the voice, as [follow] allows. The recited ayah stands in the middle of the list; one that is
 * longer than the list starts at its upper [edge], from where the reader scrolls it.
 *
 * Where it belongs is asked again in every frame, never worked out ahead: the heights of the ayahs are only known once
 * they are laid out, and the list itself grows and shrinks with the controls while it moves.
 *
 * @param place of the recited ayah in the list, from 0.
 */
internal class AyahScroller(
    private val list: LazyListState,
    private val follow: AyahFollow,
    private val edge: Float,
    private val still: Boolean,
    private val place: () -> Int,
) {
    private val sight = AyahSight(list, follow, edge, place)

    /**
     * How many moves for the voice are under way: one that takes over from another starts before that one has ended.
     * Every other scroll is the reader's: a finger, a wheel, keys or a screen reader.
     */
    private var moving by mutableIntStateOf(0)
    private val own get() = moving > 0

    private val scrolling get() = list.isScrollInProgress && !own

    /** Nothing moves the list, and it is where the voice is. */
    private val idle get() = !own && !scrolling && !follow.browsing && !follow.away

    /** Puts the recited ayah in its place at once. */
    suspend fun put() =
        move {
            if (sight.item() == null) list.scrollToItem(place())
            list.scrollBy(sight.way() ?: 0f)
        }

    private suspend fun glide() {
        if (still) return put()
        move {
            bringNear()
            var done = 0f
            list.scroll {
                animate(0f, 1f, animationSpec = tween(ARRIVAL)) { now, _ ->
                    val left = sight.way() ?: 0f
                    if (done < 1f) scrollBy(left * ((now - done) / (1f - done)).coerceIn(0f, 1f))
                    done = now
                }
            }
        }
    }

    /**
     * From further away the ayah comes in from the edge it is behind: hundreds of ayahs would only rush past. It starts
     * a pixel inside, as the list does not know the way to an ayah that is wholly outside.
     */
    private suspend fun bringNear() {
        if (sight.item() != null) return
        val before = list.layoutInfo.beforeContentPadding
        if (place() < list.firstVisibleItemIndex) {
            list.scrollToItem(place() + 1, before - 1)
        } else {
            list.scrollToItem(place(), before - sight.height + 1)
        }
    }

    /** A finger that takes the list ends the way, and nothing else. */
    private suspend fun move(way: suspend () -> Unit) {
        moving++
        try {
            way()
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
        } finally {
            moving--
        }
    }

    /** Goes along with the voice and notices what the reader does, until cancelled. */
    suspend fun run() =
        coroutineScope {
            launch { noticeReader() }
            launch { letGo() }
            launch {
                snapshotFlow { place() }.drop(1).collectLatest { if (follow.moves(sight.inSight(), scrolling)) glide() }
            }
            launch {
                // Asked for, or left alone again: the ayah goes back to the middle.
                snapshotFlow { follow.asked to follow.browsing }.drop(1).collectLatest { (_, browsing) ->
                    if (!browsing && !follow.away) glide()
                }
            }
            launch {
                // The window turned, or the controls took or gave room. Another ayah is not a change of room.
                var last = place()
                snapshotFlow { Triple(place(), sight.height, sight.item()?.size) }.collect { (now) ->
                    if (now == last && idle) put()
                    last = now
                }
            }
        }

    /** Ends what the reader's scroll began, once the recited ayah is in sight. */
    private suspend fun letGo() =
        coroutineScope {
            launch {
                // It came into sight without a scroll: the window turned, or the voice went on under another screen.
                snapshotFlow { follow.away && !scrolling && sight.inSight() }.collect {
                    if (it) follow.rests(inSight = true, sight.part())
                }
            }
            launch {
                snapshotFlow { follow.browsing && !follow.away && !scrolling }.collectLatest {
                    if (it) {
                        delay(QUIET_MILLIS)
                        follow.settle()
                    }
                }
            }
        }

    private suspend fun noticeReader() {
        var scrolled = false
        snapshotFlow { scrolling }.collect {
            if (it) {
                scrolled = true
                follow.scrolls()
            } else if (scrolled) {
                scrolled = false
                follow.rests(sight.inSight(), sight.part())
            }
        }
    }

    private companion object {
        /** After the last scroll, before the controls come back. */
        const val QUIET_MILLIS = 4_000L
    }
}
