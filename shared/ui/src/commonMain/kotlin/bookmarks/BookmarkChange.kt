package com.haithamassoli.aywabayan.ui.bookmarks

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.haithamassoli.aywabayan.data.bookmarks.Bookmark
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_changed_since
import com.haithamassoli.aywabayan.ui.resources.bookmark_move_here
import com.haithamassoli.aywabayan.ui.resources.bookmark_moved
import com.haithamassoli.aywabayan.ui.resources.bookmark_name_own
import com.haithamassoli.aywabayan.ui.resources.bookmark_place_here
import com.haithamassoli.aywabayan.ui.resources.bookmark_take_off
import com.haithamassoli.aywabayan.ui.resources.bookmark_taken_off
import com.haithamassoli.aywabayan.ui.resources.bookmark_undo
import com.haithamassoli.aywabayan.ui.resources.bookmark_undo_failed
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/*
 * A bookmark marks one place only, so setting it here takes it from where it was. Everything that sets one says so
 * before the tap, in the same words, and after it, with the way back.
 */

/** A tap that took [bookmark] from a place it had: to another one, or off its ayah ([takenOff]). */
@Immutable
internal class BookmarkChange(
    val bookmark: Bookmark,
    val takenOff: Boolean,
    /** Puts it back where it was, unless it was changed since (`false`); `null` when it could not. */
    val undo: suspend () -> Boolean?,
)

/**
 * What a tap does with the bookmark: «ضع الفاصل الأحمر هنا», «انقل … إلى هنا», or «أزل …» when it is [here] already.
 */
@Composable
internal fun BookmarkSlot.actionHere(here: Boolean): String {
    val action =
        when {
            here -> Res.string.bookmark_take_off
            placed != null -> Res.string.bookmark_move_here
            else -> Res.string.bookmark_place_here
        }
    val called = name?.let { stringResource(Res.string.bookmark_name_own, it) } ?: stringResource(color.fullName)
    return stringResource(action, called)
}

/** The row of a bookmark that a tap sets or takes off, with the place it would leave under it. */
@Composable
internal fun BookmarkHereRow(
    slot: BookmarkSlot,
    here: Boolean,
    onClick: () -> Unit,
) {
    BookmarkRow(slot, slot.actionHere(here), onClick) { placed -> if (!here) BookmarkPlace(placed) }
}

/**
 * Says over the screen that a bookmark was moved or taken off, with «تراجع». The bookmark's colour on the page is no
 * answer: the reader sees where it came to, not the place that was lost.
 */
@Composable
internal fun rememberBookmarkNotice(): (BookmarkChange) -> Unit {
    val notices = LocalNotices.current
    return remember(notices) {
        { change ->
            notices?.scope?.launch {
                val said = if (change.takenOff) Res.string.bookmark_taken_off else Res.string.bookmark_moved
                val called = change.bookmark.called()
                notices.say(getString(said, called), getString(Res.string.bookmark_undo)) {
                    when (change.undo()) {
                        true -> Unit
                        false -> notices.say(getString(Res.string.bookmark_changed_since))
                        null -> notices.say(getString(Res.string.bookmark_undo_failed))
                    }
                }
            }
        }
    }
}

private suspend fun Bookmark.called(): String =
    name?.let { getString(Res.string.bookmark_name_own, it) } ?: getString(color.fullName)
