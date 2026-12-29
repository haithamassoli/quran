package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.snapshotFlow
import com.haithamassoli.aywabayan.core.AyahKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/** The pages as the recitation moves them ([ReaderPosition]); a page counts from 0. */
internal interface RecitedPages {
    /** Whether a page is turned to. One text of all the pages only scrolls, and there the ayah tells where the reader is. */
    val turns: Boolean

    fun shows(index: Int): Boolean

    fun showsInText(ayah: AyahKey): Boolean?

    fun textRests(): Flow<Unit>

    /** Waits until no page is turning any more, whoever turned it. */
    suspend fun rest()

    suspend fun follow(
        index: Int,
        ayah: AyahKey?,
        onJump: () -> Unit,
    )

    suspend fun showInText(ayah: AyahKey): Boolean
}

/**
 * Takes the [pages] along with the voice from ayah to ayah, while the reader goes with it ([ReaderListening.locate]).
 *
 * @param inText the text mushaf: the ayah itself is brought into sight, once its page is there.
 * @param follow false in the tafsir mode, where the pages stay.
 * @param aside another session has the page: a text opened meanwhile, in another mode, is not taken to the paused ayah.
 */
internal suspend fun ReaderListening.followVoice(
    pages: RecitedPages,
    inText: Boolean,
    follow: Boolean,
    pageOf: suspend (AyahKey) -> Int?,
    aside: () -> Boolean = { false },
    onJump: (page: Int) -> Unit,
) = coroutineScope {
    var opening = true
    snapshotFlow { ayah to asked }.collect { (ayah, _) ->
        val page = ayah?.let { pageOf(it) }
        // A page under the reader's finger is theirs, and what they turned to counts before the voice goes on.
        pages.rest()
        if (ayah != this@followVoice.ayah) return@collect
        if (!opening && !wanted) askTheReader(pages, inText)
        val shown = page != null && pages.shows(page - 1)
        val met = if (inText && shown) pages.showsInText(ayah) ?: follows else shown
        if (locate(page, met, follow, opening && !aside()) && page != null) {
            goTo(ayah, page, pages, inText) { onJump(page) }
        }
        located = ayah
        opening = false
    }
}

/** Turns to the [page] of [ayah], and asks for the ayah itself where the text can show it. */
private suspend fun ReaderListening.goTo(
    ayah: AyahKey,
    page: Int,
    pages: RecitedPages,
    inText: Boolean,
    onJump: () -> Unit,
) = coroutineScope {
    takeBackAllBut(ayah)
    val ask = ShownAyah(ayah).also { next = it }
    // The next ayah waits for the turn to finish. A finger on the page ends the turn, and not this coroutine:
    // a reader who held the page back has turned away, though no other page than before comes to rest.
    launch { pages.follow(page - 1, ayah.takeIf { inText }, onJump) }.join()
    pages.rest()
    if (pages.turns) onPageSettled(inText) { pages.shows(it - 1) }
    if (!inText) return@coroutineScope
    located = ayah
    if (next !== ask) {
        // Another session has the page by now. Its text may have come to rest before this, and told nothing.
        askTheReader(pages, inText = true)
    } else if (follows) {
        shown = ask
    }
}

/** What still waits to show an earlier ayah would take the voice's own jump to [ayah] for one of the reader. */
private fun ReaderListening.takeBackAllBut(ayah: AyahKey) {
    if (shown?.ayah != ayah) shown = null
}

/** Whether the reader is still with the voice. Their turn, scroll or jump may have ended only now, and be told later. */
private fun ReaderListening.askTheReader(
    pages: RecitedPages,
    inText: Boolean,
) {
    val page = page ?: return
    if (pages.turns) onPageSettled(inText) { pages.shows(it - 1) }
    // Just after a turn the text at hand is still that of the page before.
    if (inText && (!pages.turns || pages.shows(page - 1))) located?.let(pages::showsInText)?.let(::onTextRests)
}

/** One way of the reader to a place they asked for, and not the same as the next one ([leave]). */
internal class Departure

/** The pages on screen, and whether they are the text mushaf the recitation scrolls. */
internal class OpenPages(
    val pages: RecitedPages,
    val inText: Boolean,
)

/**
 * The reader goes to a place of their own choice (the index, the search, a link), and no longer along with the voice.
 * At once, and not when they get there: a link may change the mode too, and the pages made for the new one would go to
 * the voice before they show the place.
 */
internal fun ReaderListening.leave(): Departure {
    follows = false
    dropAsked()
    return Departure().also { leaving = it }
}

/**
 * The reader is where they went: with the voice again if its ayah is in sight there.
 *
 * @param jump the one to the place in the pages [left]. In others it is not waited for: they open at the place.
 * @param opened the pages the place is shown in, once they are.
 */
internal suspend fun ReaderListening.arrive(
    departure: Departure,
    jump: Job,
    left: RecitedPages,
    opened: suspend () -> OpenPages,
) {
    val open = opened()
    if (open.pages === left) jump.join()
    // Meanwhile they may have gone elsewhere, or back to the voice.
    if (leaving !== departure) return
    leaving = null
    askTheReader(open.pages, open.inText)
}

/**
 * Brings each ayah asked for ([ReaderListening.shown]) into sight with [show], which waits until its row is there and
 * says whether the reader let it. An ask that is taken back ends the wait: the row would otherwise be scrolled to
 * whenever it comes, on a page the reader opened for something else.
 */
internal suspend fun ReaderListening.showEachAsked(show: suspend (AyahKey) -> Boolean) {
    snapshotFlow { shown }.collectLatest { request ->
        if (request == null) return@collectLatest
        // A finger that takes hold of the text ends the scroll here: where it comes to rest then tells.
        var inSight = true
        try {
            inSight = show(request.ayah)
        } finally {
            onShown(request, inSight)
        }
    }
}

/**
 * Notices each time the text comes to rest whether the recited ayah is in sight there. And when another session takes
 * the page: a text that was only about to go to the ayah rests where it is, and tells nothing by itself.
 */
internal suspend fun ReaderListening.noticeRests(pages: RecitedPages) =
    merge(pages.textRests(), snapshotFlow { takenOver }.drop(1).map {}).collect {
        // On a page that the recitation is turning to, its ayah is still to be shown.
        located
            ?.takeIf { it == ayah }
            ?.let(pages::showsInText)
            ?.let(::onTextRests)
    }

/** What was asked for [request] came to its end: the ayah is [inSight], or the reader took the text elsewhere. */
internal fun ReaderListening.onShown(
    request: ShownAyah,
    inSight: Boolean,
) {
    if (shown !== request) return
    shown = null
    if (!inSight) follows = false
}

/** One ask for [ayah], and not the same as the next one for it. */
internal class ShownAyah(
    val ayah: AyahKey,
)
