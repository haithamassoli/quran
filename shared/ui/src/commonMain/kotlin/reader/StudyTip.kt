package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.data.settings.PageMode
import com.haithamassoli.aywabayan.data.settings.ReaderNavigationSettings
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.designsystem.components.GestureTip
import com.haithamassoli.aywabayan.ui.designsystem.components.roomAbove
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_touch
import com.haithamassoli.aywabayan.ui.resources.reader_study_tip
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirReadingViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The tip that teaches the two gestures of the mushaf page and of the text mushaf, once: a long press on a word studies it, a tap on an
 * ayah number opens the ayah's actions. One card for the reader, not one per page, so turning pages neither repeats
 * nor moves it. It stands under the top bar, and moves up into the bar's place while the bars are hidden; beside
 * rails it keeps clear of them. [StudyTipState] says whether the reader still needs it, [studyTipShown] whether
 * it may show now.
 *
 * @param visible the reader still needs it and nothing else is over the page.
 * @param barsVisible whether the top bar, where there is one, is shown.
 */
@Composable
internal fun BoxScope.StudyTip(
    visible: Boolean,
    barsVisible: Boolean,
    onClose: () -> Unit,
) {
    val chrome = readerChrome(LocalWindowShape.current)
    val edges = railEdges()
    val bar = if (chrome == ReaderChrome.BARS && barsVisible) BarHeight else 0.dp
    val top = animateDpAsState(edges.top + bar + TipGap, MaterialTheme.motionScheme.defaultSpatialSpec())
    val left = if (chrome.rails) railRoom(edges.left) else edges.left + TipGap
    val right = if (chrome.rails) railRoom(edges.right) else edges.right + TipGap
    GestureTip(
        visible = visible,
        body = stringResource(Res.string.reader_study_tip),
        icon = painterResource(Res.drawable.ic_touch),
        onClose = onClose,
        modifier =
            Modifier.align(Alignment.TopCenter).absolutePadding(left = left, right = right).roomAbove { top.value },
    )
}

/**
 * Whether the study tip shows over the reader in [mode] now, if the reader still needs it ([pending]): only in the
 * reading and tajweed modes and the text mushaf, where both gestures work, and while nothing else is over the page
 * ([obscured]: the search, the drawer, a sheet, the text mushaf's own tip) or moves it ([scrolling]), nor over
 * an ayah a link or a search has just pointed out ([pointing]).
 */
internal fun studyTipShown(
    pending: Boolean,
    mode: ReaderMode,
    obscured: Boolean,
    scrolling: Boolean,
    pointing: Boolean = false,
): Boolean = pending && mode in StudyTipModes && !obscured && !scrolling && !pointing

private val StudyTipModes = setOf(ReaderMode.READING, ReaderMode.TAJWEED, ReaderMode.TEXT)

/** The text mushaf teaches the pinch first, in the same place: the study tip waits until that one is closed. */
@Composable
internal fun pinchTipPending(mode: ReaderMode): Boolean {
    if (mode != ReaderMode.TEXT) return false
    val seen by koinViewModel<TafsirReadingViewModel>().tipsSeen.collectAsStateWithLifecycle()
    return seen?.contains(PageMode.TEXT) != true
}

/**
 * Whether the study tip may still show ([pending]), and its closing ([close]). False until the setting is read, so a
 * tip already seen never flashes in, and false at once when closed, even should the setting fail to save.
 */
internal class StudyTipState(
    private val settings: ReaderNavigationSettings,
    private val scope: CoroutineScope,
    private val logger: Logger,
) {
    private val closed = MutableStateFlow(false)

    val pending: StateFlow<Boolean> =
        settings.studyTipSeen
            .combine(closed) { seen, shut -> !seen && !shut }
            .catch { e ->
                logger.w(e) { "Could not read the study tip" }
                emit(false)
            }.stateIn(scope, SharingStarted.Eagerly, initialValue = false)

    /** The reader closed the tip, or no longer needs it. It never shows again. */
    fun close() {
        if (closed.value) return
        closed.value = true
        scope.launch { logger.attempt("remember the study tip") { settings.markStudyTipSeen() } }
    }
}

/** Between the tip and the top bar, and the sides of the window. */
private val TipGap = 12.dp

/**
 * The menus the bars and the side rails open over the page (the mode menu, the tools). They are the bar's own state, out
 * of the reader's sight, so each says here while it is open: the study tip stands where the mode menu drops, and on a
 * phone on its side where the tools begin, and must give way to them.
 */
internal class ReaderPopups {
    private var open by mutableIntStateOf(0)

    val any: Boolean get() = open > 0

    /** Counts this popup as open while [open] holds. */
    @Composable
    fun Track(open: Boolean) {
        if (open) {
            DisposableEffect(Unit) {
                this@ReaderPopups.open++
                onDispose { this@ReaderPopups.open-- }
            }
        }
    }
}
