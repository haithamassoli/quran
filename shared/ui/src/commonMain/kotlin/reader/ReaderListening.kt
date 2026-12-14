package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.listening.ListeningController
import com.haithamassoli.aywabayan.ui.listening.ListeningOptions
import com.haithamassoli.aywabayan.ui.listening.ListeningSheet
import com.haithamassoli.aywabayan.ui.listening.ListeningState
import com.haithamassoli.aywabayan.ui.listening.StepButton
import com.haithamassoli.aywabayan.ui.listening.playbackToggled
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_expand
import com.haithamassoli.aywabayan.ui.resources.listen_pause
import com.haithamassoli.aywabayan.ui.resources.listen_reader
import com.haithamassoli.aywabayan.ui.resources.listening_mode
import com.haithamassoli.aywabayan.ui.resources.listening_play
import com.haithamassoli.aywabayan.ui.resources.listening_return
import com.haithamassoli.aywabayan.ui.resources.listening_stop
import com.haithamassoli.aywabayan.ui.resources.pack_retry
import com.haithamassoli.aywabayan.ui.resources.study_audio_failed
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The recitation over the mushaf. The page turns with it while the reader stays on the page being recited. Turning
 * away never stops it and it never pulls the reader back: the bar offers the way back instead.
 */
@Stable
internal class ReaderListening(
    private val controller: ListeningController,
    state: State<ListeningState>,
    following: MutableState<Boolean>,
) {
    val state by state
    var following by following
        private set

    /** The page of the recited ayah; null until it is looked up. */
    var page by mutableStateOf<Int?>(null)
        private set

    val ayah get() = state.key.takeIf { state.active }

    /** The recited ayah, drawn on its page as a selected one. */
    val selection: PageSelection?
        get() {
            val number = page ?: return null
            return ayah?.let { PageSelection(number, PageHit.Ayah(it)) }
        }

    fun listen(from: AyahKey) {
        following = true
        controller.playFrom(from)
    }

    /** A recitation started in the listening mode begins where that mode was left, not on this page. */
    fun leaveToListeningMode() {
        if (!state.active) following = false
    }

    /** The controls of the recitation, for the foot of the page. */
    fun controls(
        returnToAyah: () -> Unit,
        openListening: () -> Unit,
    ): (@Composable () -> Unit)? {
        if (ayah == null) return null
        return { ListeningBar(this, returnToAyah, openListening) }
    }

    fun close() = controller.close()

    fun pause() = controller.pause()

    fun locate(page: Int?) {
        this.page = page
    }

    /** @param shows whether a page is on screen: beside another one it is not the current page. */
    fun onPageSettled(shows: (Int) -> Boolean) {
        page?.let { following = shows(it) }
    }
}

/** @param follow false in the tafsir mode, where the reader studies at their own pace. */
@Composable
internal fun rememberReaderListening(
    position: ReaderPosition,
    pages: ReaderPages,
    follow: Boolean,
    onJump: (Int) -> Unit,
): ReaderListening {
    val controller = koinInject<ListeningController>()
    val state = controller.state.collectAsStateWithLifecycle()
    val following = rememberSaveable { mutableStateOf(false) }
    val listening = remember(controller) { ReaderListening(controller, state, following) }
    val recordJump by rememberUpdatedState(onJump)
    LaunchedEffect(listening.ayah, position, follow) {
        val page = listening.ayah?.let { pages.pageOf(it) }
        listening.locate(page)
        if (page != null && follow && listening.following) position.follow(page - 1) { recordJump(page) }
    }
    LaunchedEffect(position) {
        snapshotFlow { position.settledPage }.collect { listening.onPageSettled { page -> position.shows(page - 1) } }
    }
    return listening
}

@Composable
internal fun ListeningBar(
    listening: ReaderListening,
    returnToAyah: () -> Unit,
    openListening: () -> Unit,
) {
    val controller = koinInject<ListeningController>()
    val state = listening.state
    val colors = AyWaBayanThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    var choosing by rememberSaveable { mutableStateOf(false) }
    SessionBar(listening::close, stringResource(Res.string.listening_stop)) {
        RecitedAyah(
            state,
            away = !listening.following,
            returnToAyah,
            chooseReciter = { choosing = true },
            Modifier.weight(1f),
        )
        StepButton(previous = true, state.key.ayah > 1, controller::previousAyah, colors.tint)
        SessionPlayButton(
            state.playing,
            stringResource(
                when {
                    state.playing -> Res.string.listen_pause
                    state.failed -> Res.string.pack_retry
                    else -> Res.string.listening_play
                },
            ),
            loading = state.loading,
        ) {
            haptics.playbackToggled(state)
            controller.toggle()
        }
        val last = state.key.ayah == state.key.surahInfo.ayahCount
        StepButton(previous = false, !last, controller::nextAyah, colors.tint)
        IconButton(onClick = openListening, shapes = IconButtonDefaults.shapes()) {
            Icon(
                painterResource(Res.drawable.ic_expand),
                stringResource(Res.string.listening_mode),
                tint = colors.tint,
            )
        }
    }
    if (choosing) ListeningOptions(ListeningSheet.RECITER, state, controller) { choosing = false }
}

/** The ayah over its reciter, which a tap changes. Away from the recited page the tap goes back to it instead. */
@Composable
private fun RecitedAyah(
    state: ListeningState,
    away: Boolean,
    returnToAyah: () -> Unit,
    chooseReciter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val action = stringResource(if (away) Res.string.listening_return else Res.string.listen_reader)
    Column(
        modifier
            .fillMaxHeight()
            .clickable(onClickLabel = action, role = Role.Button, onClick = if (away) returnToAyah else chooseReciter)
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            state.key.arabicReference(),
            color = colors.text,
            style = MaterialTheme.typography.labelLargeEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            when {
                state.failed -> stringResource(Res.string.study_audio_failed)
                away -> action
                else -> stringResource(reciterLabel(state.reciter.id))
            },
            // The secondary colour of the dark themes is too faint for a name worth reading.
            color = if (away || state.failed) colors.tint else colors.text.copy(alpha = 0.76f),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Starts from the first ayah of the page on screen. */
@Composable
internal fun rememberListenFromPage(
    position: ReaderPosition,
    pages: ReaderPages,
    start: (AyahKey) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    return {
        scope.launch {
            val first =
                pages
                    .load(position.currentPage + 1)
                    ?.page
                    ?.ayahs
                    ?.firstOrNull()
            first?.let { start(it.key) }
        }
    }
}
