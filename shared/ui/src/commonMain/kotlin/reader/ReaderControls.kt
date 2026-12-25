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
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.WindowShape
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.hifz.HifzStep
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGuide
import kotlinx.coroutines.launch

/**
 * The bars around the page, for the shape of the window ([readerChrome]): a phone held upright keeps the top bar and
 * the toolbar at its foot; a wide or a short window has rails at its sides ([ReaderRails]) and only the row of a
 * running session at its foot ([SessionRow]); the tabletop pose has the toolbar, with the items of the top bar, below
 * the fold. Memorization has its own controls, laid out for the window too ([PracticeChrome]).
 *
 * Every layout shares the same state: what the bars open, the page they show and the session they control come from
 * the reader, so folding, unfolding or turning the device only moves them.
 */
@Composable
internal fun BoxScope.ReaderControls(
    barsVisible: Boolean,
    toggleBars: () -> Unit,
    hideBars: () -> Unit,
    mode: ReaderMode,
    practice: Memorization?,
    position: ReaderPosition,
    pageGuide: PageGuide?,
    volumeButtons: Boolean,
    obscured: Boolean,
    popups: ReaderPopups,
    session: SessionControls?,
    actions: ReaderActions,
    openSearch: () -> Unit,
    onOpenSettings: (SettingsSection?) -> Unit,
    onOpenTafsirPicker: () -> Unit,
    selectMode: (ReaderMode) -> Unit,
    endPractice: () -> Unit,
    navigateToPage: (Int) -> Unit,
    sheetRequest: PracticeSheetRequest?,
    sheetRequestDone: () -> Unit,
    portion: HifzStep? = null,
) {
    val shape = LocalWindowShape.current
    val chrome = readerChrome(shape)
    val openSettings = { onOpenSettings(null) }
    val stopScroll: () -> Unit = { position.autoScroll?.stop() }
    val title: @Composable () -> Unit = {
        ModeTitle(mode, onOpenTafsirPicker, selectMode, actions, stopScroll, popups)
    }
    val shown = barsVisible && practice == null
    if (chrome == ReaderChrome.BARS) {
        ReaderTopBar(shown, actions.index, openSearch, openSettings, Modifier.align(Alignment.TopCenter), title)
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
            openSettings = openSettings,
            onNavigateToPage = navigateToPage,
        ) { closeTools ->
            ModeRailButton(mode, onOpenTafsirPicker, selectMode, actions, stopScroll, closeTools, popups)
        }
    }
    // Entering and leaving the memorization swaps one bar for another; whichever comes slides up into place.
    val swapped = rememberSwapped(practice != null)
    if (practice != null) {
        PracticeChrome(
            practice,
            actions.exits(onOpenSettings, endPractice),
            swapped,
            PracticeControls(barsVisible, toggleBars, hideBars),
            paused = obscured || position.moving,
            volumeButtons,
            navigateToPage,
            sheetRequest,
            sheetRequestDone,
            portion,
        )
    } else {
        position.autoScroll?.let { AutoScrollEffect(it, obscured) }
        if (volumeButtons && !obscured) VolumeButtonsTurnPages(position)
        val header: @Composable () -> Unit = {
            TopBarRow(actions.index, openSearch, openSettings, Modifier.fillMaxWidth(), title)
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
    session: SessionControls?,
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
        val split = tabletopSplit(shape)
        val lowerHalf =
            if (split !=
                null
            ) {
                Modifier.height(shape.size.height - split.controlsStart).wrapContentHeight()
            } else {
                Modifier
            }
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

private fun ReaderActions.exits(
    openSettings: (SettingsSection?) -> Unit,
    endPractice: () -> Unit,
) = PracticeExits(index, { openSettings(SettingsSection.MEMORIZATION) }, endPractice, hifz)

@Composable
private fun VolumeButtonsTurnPages(position: ReaderPosition) {
    val scope = rememberCoroutineScope()
    VolumeButtonEffect { forward -> scope.launch { position.turn(forward) } }
}
