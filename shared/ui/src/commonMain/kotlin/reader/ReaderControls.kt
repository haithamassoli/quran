package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import kotlinx.coroutines.launch

/**
 * The bars around the page, for the shape of the window ([readerChrome]): a phone held upright keeps the top bar and
 * the toolbar at its foot; a wide or a short window has rails at its sides ([ReaderRails]) and only the row of a
 * running session at its foot ([SessionRow]); the tabletop pose has the toolbar, with the items of the top bar, below
 * the fold. Memorization keeps its own rows in every window.
 *
 * Every layout shares the same state: what the bars open, the page they show and the session they control come from
 * the reader, so folding, unfolding or turning the device only moves them.
 */
@Composable
internal fun BoxScope.ReaderControls(
    barsVisible: Boolean,
    mode: ReaderMode,
    practice: Memorization?,
    position: ReaderPosition,
    pageGuide: PageGuide?,
    volumeButtons: Boolean,
    obscured: Boolean,
    session: (@Composable () -> Unit)?,
    actions: ReaderActions,
    openSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTafsirPicker: () -> Unit,
    selectMode: (ReaderMode) -> Unit,
    endPractice: () -> Unit,
    navigateToPage: (Int) -> Unit,
) {
    val shape = LocalWindowShape.current
    val chrome = readerChrome(shape)
    val stopScroll: () -> Unit = { position.autoScroll?.stop() }
    val title: @Composable () -> Unit = { ModeTitle(mode, onOpenTafsirPicker, selectMode, stopScroll) }
    val shown = barsVisible && practice == null
    if (chrome == ReaderChrome.BARS) {
        ReaderTopBar(shown, actions.index, openSearch, onOpenSettings, Modifier.align(Alignment.TopCenter), title)
    }
    if (chrome.rails) {
        ReaderRails(
            chrome,
            visible = shown,
            currentPage = { position.currentPage + 1 },
            guide = pageGuide,
            actions = actions,
            running = session != null,
            openSearch = openSearch,
            openSettings = onOpenSettings,
            onNavigateToPage = navigateToPage,
        ) { ModeRailButton(mode, onOpenTafsirPicker, selectMode, stopScroll) }
    }
    // Entering and leaving the memorization swaps one bar for another; whichever comes slides up into place.
    val swapped = rememberSwapped(practice != null)
    if (practice != null) {
        val exits = PracticeExits(actions.index, onOpenSettings, exit = endPractice)
        PracticeRows(practice, exits, swapped, paused = obscured || position.moving, volumeButtons, navigateToPage)
    } else {
        position.autoScroll?.let { AutoScrollEffect(it, obscured) }
        if (volumeButtons && !obscured) {
            val scope = rememberCoroutineScope()
            VolumeButtonEffect { forward -> scope.launch { position.turn(forward) } }
        }
        val header: @Composable () -> Unit = {
            TopBarRow(actions.index, openSearch, onOpenSettings, Modifier.fillMaxWidth(), title)
        }
        ReadingFoot(
            shape,
            barsVisible,
            position,
            pageGuide,
            actions,
            session,
            navigateToPage,
            header.takeIf { chrome == ReaderChrome.TABLETOP },
            if (swapped) Modifier.fadesIn(BarHeight / 2) else Modifier,
        )
    }
}

/** The memorization's rows above and below the page, in place of the bars. */
@Composable
private fun BoxScope.PracticeRows(
    practice: Memorization,
    exits: PracticeExits,
    swapped: Boolean,
    paused: Boolean,
    volumeButtons: Boolean,
    navigateToPage: (Int) -> Unit,
) {
    PracticeTopRow(
        practice,
        exits,
        Modifier.align(Alignment.TopCenter).then(if (swapped) Modifier.fadesIn() else Modifier),
    )
    PracticeBar(
        practice,
        paused = paused,
        volumeButtons = volumeButtons,
        navigateToPage,
        exits,
        Modifier.align(Alignment.BottomCenter).then(if (swapped) Modifier.fadesIn(BarHeight / 2) else Modifier),
    )
}

/**
 * What stays at the foot of the page while reading: the toolbar, or with rails only the row of a running session.
 *
 * @param header the top bar's items, in the tabletop pose, which has no top bar.
 */
@Composable
private fun BoxScope.ReadingFoot(
    shape: WindowShape,
    barsVisible: Boolean,
    position: ReaderPosition,
    pageGuide: PageGuide?,
    actions: ReaderActions,
    session: (@Composable () -> Unit)?,
    navigateToPage: (Int) -> Unit,
    header: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val chrome = readerChrome(shape)
    if (chrome.rails) {
        Box(Modifier.matchParentSize().then(modifier)) { SessionRow(chrome, session) }
    } else {
        // In the tabletop pose centred in the lower half, below the fold, where the screen rests on the table and the
        // fingers reach it.
        val fold = shape.horizontalFold?.takeIf { chrome == ReaderChrome.TABLETOP }
        val lowerHalf = if (fold != null) Modifier.height(shape.size.height - fold).wrapContentHeight() else Modifier
        ReaderBottomBar(
            visible = barsVisible,
            currentPage = { position.currentPage + 1 },
            guide = pageGuide,
            actions = actions,
            onNavigateToPage = navigateToPage,
            modifier = Modifier.align(Alignment.BottomCenter).then(lowerHalf).then(modifier),
            session = session,
            header = header,
        )
    }
}

/** Whether [practicing] has changed since the reader opened. The bar it opens with is simply there. */
@Composable
private fun rememberSwapped(practicing: Boolean): Boolean {
    val first = remember { practicing }
    var swapped by remember { mutableStateOf(false) }
    if (practicing != first) swapped = true
    return swapped
}
