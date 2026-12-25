package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.reader.rendering.AyahSpan
import com.haithamassoli.aywabayan.ui.study.TafsirReading
import com.haithamassoli.aywabayan.ui.study.tafsir.AyahPresses
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * The reader's tafsir mode, or its text mushaf ([quranText]), in the shape of its window. On one pane the tafsir fills the window as it always has,
 * with room for the bars over it or the rails beside it ([tafsirListRoom], [railsPadding]). Where the mushaf would
 * open two facing pages ([tafsirBesidePage]), the page stays in the right half and its tafsir takes the left half,
 * between the left rail and the fold, so neither crosses the crease.
 *
 * Page and tafsir turn in step. The page keeps the reader's pager ([ReaderPosition.pager]), which the rails, the
 * index, the search and the volume buttons move and the reading position is saved from; the tafsir has a pager of
 * its own, since two pagers cannot lay out from one state. Once both stand still, the one the reader turned leads
 * and the other follows it ([stepMove]): a neighbouring page slides, a farther one is jumped to.
 *
 * A long press on the page selects what it lies on, as on the mushaf, and the tafsir scrolls to that ayah and
 * highlights it while its sheet is open.
 *
 * The text mushaf is laid out the same way, its ayahs alone in place of the ayahs and their tafsirs: beside the page
 * where the window has room for both, so the text never crosses a fold. When it scrolls vertically, its one column
 * ([ReaderPosition.column]) holds the reader's place and the page beside it keeps in step ([PagerInStep]).
 *
 * @param beside where the page and the tafsir stand, `null` on one pane.
 * @param selectedAyahs the long-pressed ayah, or the ones a link points at, highlighted on the page and in the tafsir.
 * @param foundAyah the ayah a search result opened; the tafsir scrolls to it.
 * @param page the mushaf pager, placed by [Modifier] and calling back with what was long-pressed on it.
 * @param followed the word the reader is reciting ([VoiceFollow]), in the text mushaf.
 * @param tipWaits the pinch tip waits while the page moves by itself.
 * @param barsVisible whether the top bar, where there is one, is shown: the tip moves into its place while it hides.
 */
@Composable
internal fun TafsirMode(
    position: ReaderPosition,
    quranText: Boolean,
    beside: TafsirBesidePage?,
    selectedAyahs: AyahSpan?,
    foundAyah: AyahKey?,
    presses: AyahPresses,
    onLongPressPage: (PageSelection) -> Unit,
    onOpenPicker: () -> Unit,
    followed: WordRef?,
    tipWaits: Boolean,
    barsVisible: Boolean,
    page: @Composable (Modifier, onLongPress: (PageSelection) -> Unit) -> Unit,
) {
    val textPage = position.textPage
    val column = position.column
    if (beside == null) {
        val chrome = readerChrome(LocalWindowShape.current)
        TafsirReading(
            pagerState = position.pager,
            quranText = quranText,
            selectedAyahs = selectedAyahs,
            // The column goes to it with the jump to its page ([TextColumn.jump]).
            foundAyah = foundAyah.takeIf { column == null },
            contentPadding = tafsirListPadding(),
            tipRaise = if (chrome == ReaderChrome.BARS && !barsVisible) BarHeight else 0.dp,
            presses = presses,
            onOpenPicker = onOpenPicker,
            column = column,
            followed = followed,
            textPage = textPage,
            tipWaits = tipWaits,
        )
        return
    }
    val tafsirPager = if (column == null) rememberPagerInStep(position.pager) else position.pager
    if (column != null) PagerInStep(position.pager, position)
    // The ayah the tafsir scrolls to: the one long-pressed on the page, else the one a search opened. Selecting an
    // ayah clears the search's, so the press is kept apart from it rather than in state keyed on it; a new search
    // takes the scroll back, and so does another [position]: a new column opens where the reader is.
    var pressed by remember(position) { mutableStateOf<AyahKey?>(null) }
    LaunchedEffect(foundAyah) { if (foundAyah != null) pressed = null }
    val scrollTo = pressed ?: foundAyah.takeIf { column == null }
    val room = listRoom()
    // Placed from the window's left edge, where [tafsirBesidePage] counts; each keeps the app's direction inside.
    Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
        TafsirReading(
            pagerState = tafsirPager,
            quranText = quranText,
            selectedAyahs = selectedAyahs,
            foundAyah = scrollTo,
            contentPadding = PaddingValues(top = room.top, bottom = room.bottom),
            presses = presses,
            onOpenPicker = onOpenPicker,
            modifier =
                Modifier
                    .absoluteOffset(x = beside.tafsirLeft)
                    .width(beside.tafsirRight - beside.tafsirLeft)
                    .fillMaxHeight(),
            column = column,
            followed = followed,
            textPage = textPage,
            tipWaits = tipWaits,
        )
        page(Modifier.absoluteOffset(x = beside.pageLeft).width(beside.pageWidth).fillMaxHeight()) { target ->
            pressed = target.hit.ayah
            onLongPressPage(target)
        }
    }
}

/** Where the page and the tafsir stand in this window, `null` where the tafsir fills it. */
@Composable
internal fun tafsirBesidePage(): TafsirBesidePage? {
    val rails = railsPadding()
    return tafsirBesidePage(
        LocalWindowShape.current,
        leftRoom = rails.calculateLeftPadding(LayoutDirection.Ltr),
        rightRoom = rails.calculateRightPadding(LayoutDirection.Ltr),
        rightInset = cutoutSide,
    )
}

/**
 * Room around the tafsir list when it fills the window: above and below it for the bars ([tafsirListRoom]); at the
 * sides for the rails, or for a notch or a Dynamic Island in landscape ([cutoutSide]).
 */
@Composable
private fun tafsirListPadding(): PaddingValues {
    val room = listRoom()
    if (readerChrome(LocalWindowShape.current).rails) {
        val rails = railsPadding()
        return PaddingValues.Absolute(
            left = rails.calculateLeftPadding(LayoutDirection.Ltr),
            top = room.top,
            right = rails.calculateRightPadding(LayoutDirection.Ltr),
            bottom = room.bottom,
        )
    }
    val side = cutoutSide
    return PaddingValues(start = side, top = room.top, end = side, bottom = room.bottom)
}

@Composable
private fun listRoom(): TafsirListRoom {
    val density = LocalDensity.current
    val top = with(density) { WindowInsets.stableStatusBars.getTop(this).toDp() }
    val bottom = with(density) { WindowInsets.stableNavigationBars.getBottom(this).toDp() }
    return tafsirListRoom(readerChrome(LocalWindowShape.current), top, bottom)
}

/**
 * A pager that turns in step with [leader]: it opens on the same page, follows it once both stand still, and leads
 * it when it is the one turned ([stepMove]).
 */
@Composable
private fun rememberPagerInStep(leader: PagerState): PagerState {
    val follower =
        remember(leader) {
            PagerState(currentPage = Snapshot.withoutReadObservation { leader.currentPage }) { leader.pageCount }
        }
    LaunchedEffect(leader, follower) {
        keepInStep(leader::standing, follower::standing, leader::turnTo, follower::turnTo)
    }
    return follower
}

/**
 * Turns [pager], the mushaf page beside the vertical text mushaf, with the page in the middle of the text, and takes
 * the text to the page the reader turned it to.
 */
@Composable
private fun PagerInStep(
    pager: PagerState,
    position: ReaderPosition,
) {
    val column = position.column ?: return
    LaunchedEffect(pager, position) {
        keepInStep(
            leader = { position.currentPage.takeUnless { column.moving } },
            follower = pager::standing,
            turnLeader = { position.jump(it) },
            turnFollower = pager::turnTo,
        )
    }
}

/** The page a pager stands still on; `null` while it turns. */
private fun PagerState.standing(): Int? = currentPage.takeUnless { isScrollInProgress }

/** Brings [leader] and [follower] to one page each time both stand still ([stepMove]). They may start apart. */
private suspend fun keepInStep(
    leader: () -> Int?,
    follower: () -> Int?,
    turnLeader: suspend (Int) -> Unit,
    turnFollower: suspend (Int) -> Unit,
) = coroutineScope {
    // Of two that start apart the leader is right.
    var inStep: Int? = null
    snapshotFlow { leader()?.let { on -> follower()?.let { on to it } } }
        .filterNotNull()
        .collect { (onLeader, onFollower) ->
            val move = stepMove(inStep ?: onFollower, onLeader, onFollower)
            if (move != null) {
                val turn = if (move.tafsirFollows) turnFollower else turnLeader
                // A drag on the pager being turned cancels the turn. Its own coroutine ends then, not this one, and
                // the pager the reader dragged leads once both stand still again.
                launch { turn(move.to) }.join()
            }
            inStep = move?.to ?: onLeader
        }
}

/** Slides to a neighbouring page, jumps to a farther one, as the recitation does ([ReaderPosition.follow]). */
private suspend fun PagerState.turnTo(page: Int) {
    if (abs(currentPage - page) == 1) animateScrollToPage(page) else scrollToPage(page)
}
