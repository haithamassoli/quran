package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.haithamassoli.aywabayan.core.mushaf.LineType
import com.haithamassoli.aywabayan.core.mushaf.Mushaf
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.RecitationEvent.Failure
import com.haithamassoli.aywabayan.ui.reader.rendering.PageHit
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.follow_voice
import com.haithamassoli.aywabayan.ui.resources.follow_voice_end
import com.haithamassoli.aywabayan.ui.resources.follow_voice_intro
import com.haithamassoli.aywabayan.ui.resources.follow_voice_preparing
import com.haithamassoli.aywabayan.ui.resources.follow_voice_privacy
import com.haithamassoli.aywabayan.ui.resources.follow_voice_retry
import com.haithamassoli.aywabayan.ui.resources.follow_voice_start
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.recite_at
import com.haithamassoli.aywabayan.ui.resources.recite_cancel
import com.haithamassoli.aywabayan.ui.resources.recite_done
import com.haithamassoli.aywabayan.ui.resources.recite_listening
import com.haithamassoli.aywabayan.ui.resources.recite_loading
import com.haithamassoli.aywabayan.ui.resources.recite_searching
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * «تتبّع التلاوة»: the reader recites from anywhere, and the reading, tajweed or text mushaf follows, the recited word
 * tinted and the page turned to it. It is the memorization's model ([Recitation]) on the whole Quran, without its
 * test: Tilawa's notes are dropped, no word is hidden, and nothing is kept once it ends.
 *
 * The engine lives only while the session does ([VoiceFollowHost]): it reloads from the device in a moment, and the
 * microphone and the model are never held by a reader who is only reading. A take is never started again on its own,
 * after the app comes back or the screen is made again; only a tap starts one.
 *
 * @param introduced whether the reader has seen the explanation of the download and the privacy, here or in the
 *   memorization, which share it.
 */
@Stable
internal class VoiceFollow(
    private val introduced: () -> Boolean,
    private val introduce: () -> Unit,
) {
    enum class Phase { IDLE, INTRO, LOADING, LISTENING, FAILED }

    var phase by mutableStateOf(Phase.IDLE)
        private set

    /** Its bar stays at the foot of the page from the tap until ✕, also while the model loads. */
    val running get() = phase == Phase.LOADING || phase == Phase.LISTENING
    var progress by mutableFloatStateOf(0f)
        private set
    var failure by mutableStateOf<Failure?>(null)
        private set

    /**
     * The last word Tilawa locked on, numbered as on the printed page. It stays while Tilawa holds or looks for the
     * next one, so the tint does not flicker between two words.
     */
    var word by mutableStateOf<WordRef?>(null)
        private set

    /**
     * The page of [word], once looked up; the recited ayah is highlighted there. A new ayah keeps the page of the last
     * one until its own is known: the highlight does not blink off at each ayah, and a page that does not print the
     * new ayah draws nothing for it meanwhile.
     */
    var page by mutableStateOf<Int?>(null)
        private set

    /** Tilawa lost the place, or hesitates between similar passages. The page waits for a lock. */
    var searching by mutableStateOf(false)
        private set

    /** A take is due as soon as the engine is there: after a tap, the explanation or another attempt. */
    var pending by mutableStateOf(false)
        private set

    private var take = 0
    private var engine: Reciter? = null
    private var begin: () -> Unit = {}

    /**
     * The button: starts at once, or explains first. A running session is not restarted. [begin] runs once the session
     * starts, not when the explanation is cancelled: it stops what else moves the page.
     */
    fun request(begin: () -> Unit = {}) {
        if (phase != Phase.IDLE) return
        this.begin = begin
        if (introduced()) prepare() else phase = Phase.INTRO
    }

    /** «بدء التتبّع» in the explanation. */
    fun accept() {
        if (phase != Phase.INTRO) return
        introduce()
        prepare()
    }

    /** «حاول مجددًا» after a failure. */
    fun retry() {
        if (phase == Phase.FAILED) prepare()
    }

    private fun prepare() {
        begin()
        // A retry starts afresh: the failed take's word is no longer where the reader is, and its late events are
        // dropped.
        take++
        word = null
        page = null
        failure = null
        progress = 0f
        searching = false
        phase = Phase.LOADING
        pending = true
    }

    fun start(engine: Reciter) {
        if (!pending) return
        pending = false
        this.engine = engine
        val id = ++take
        engine.start(TakeRequest(passage = null)) { event -> if (take == id) receive(event) }
    }

    /** ✕, Back, another session or mode, or the app leaving the screen. Late events of the take are dropped. */
    fun end() {
        take++
        pending = false
        engine?.cancel()
        engine = null
        begin = {}
        word = null
        page = null
        searching = false
        failure = null
        progress = 0f
        phase = Phase.IDLE
    }

    fun located(
        word: WordRef,
        page: Int?,
    ) {
        if (this.word == word) this.page = page
    }

    private fun receive(event: RecitationEvent) {
        when (event) {
            is RecitationEvent.Loading -> {
                progress = event.fraction.coerceIn(0f, 1f)
            }

            RecitationEvent.Listening -> {
                phase = Phase.LISTENING
            }

            is RecitationEvent.Searching -> {
                searching = true
            }

            is RecitationEvent.Heard -> {
                val heard = printedWord(event.surah, event.ayah, event.word) ?: return
                searching = false
                word = heard
            }

            // A follow is not a test: whatever Tilawa thinks of the word is not shown. It ends with the screen, and asked
            // for no recording.
            is RecitationEvent.Check, is RecitationEvent.Withdrawn, RecitationEvent.ScreenOnly,
            is RecitationEvent.Recorded,
            -> {}

            RecitationEvent.StopRequested, RecitationEvent.Ended -> {
                end()
            }

            is Failure -> {
                engine = null
                failure = event
                phase = Phase.FAILED
            }
        }
    }
}

/** The recited ayah, drawn on its page as the recited ayah of a listening is. */
internal val VoiceFollow.selection: PageSelection?
    get() {
        val ayah = word?.ayah ?: return null
        return page?.let { PageSelection(it, PageHit.Ayah(ayah)) }
    }

/**
 * The page to show while [word], printed on this page, is recited: this one, or the next once its last printed word
 * is heard. The reader reads from the page, so the next one opens before its first word is due rather than after,
 * when the voice would already have had to find it without the text. Of two facing pages the turn after the right
 * one stays in the pair; the last page has nothing after it.
 */
internal fun MushafPage.pageAfter(word: WordRef): Int {
    val last =
        lines
            .lastOrNull { it.type == LineType.TEXT && it.words.isNotEmpty() }
            ?.words
            ?.last()
            ?.word
    return if (word == last && number < Mushaf.PAGE_COUNT) number + 1 else number
}

/** The reader's [VoiceFollow], ended wherever another mode or a recitation takes over. */
@Composable
internal fun rememberVoiceFollow(
    viewModel: ReaderViewModel,
    mode: ReaderMode,
    position: ReaderPosition,
): VoiceFollow {
    val voice =
        remember(viewModel) {
            VoiceFollow({ viewModel.recitationIntroduced }, { viewModel.recitationIntroduced = true })
        }
    VoiceFollowHost(voice, position, viewModel.pages, viewModel::onJump)
    // However the mode changes (the menu, a shortcut, memorization reopened), the voice is not followed where the
    // mode does not offer it.
    LaunchedEffect(mode, voice) { if (!mode.followsVoice) voice.end() }
    return voice
}

/**
 * The engine, the dialogs and the page turns of [follow], composed only while it runs: leaving the composition (the
 * session ended, or the reader left for another screen) releases the microphone and the model.
 */
@Composable
internal fun VoiceFollowHost(
    follow: VoiceFollow,
    position: ReaderPosition,
    pages: ReaderPages,
    onJump: (Int) -> Unit,
) {
    if (follow.phase == VoiceFollow.Phase.IDLE) return
    val engine = rememberReciter()
    DisposableEffect(follow, engine) { onDispose(follow::end) }
    // As the memorization's take: in the background the voice cannot be followed, and the microphone must not stay on.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { follow.end() }
    LaunchedEffect(follow, engine, follow.pending) { if (follow.pending) follow.start(engine) }
    val recordJump by rememberUpdatedState(onJump)
    LaunchedEffect(follow, position, pages) {
        snapshotFlow { follow.word }.filterNotNull().collect { word ->
            val page = pages.pageOf(word)
            follow.located(word, page)
            val shown = page?.let { pages.load(it)?.page?.pageAfter(word) ?: it } ?: return@collect
            // Never against a finger on the page; the next word tries again. Each turn ends before the next word,
            // and in a coroutine of its own: a finger that stops the turn cancels the turn, not the following. A word
            // heard while the page was looked up has its own turn to come.
            if (follow.word != word || position.shows(shown - 1) || position.moving) return@collect
            launch { position.follow(shown - 1) { recordJump(shown) } }.join()
        }
    }
    when (follow.phase) {
        VoiceFollow.Phase.INTRO -> FollowIntro(follow)
        VoiceFollow.Phase.FAILED -> FollowFailure(follow)
        else -> Unit
    }
}

@Composable
private fun FollowIntro(follow: VoiceFollow) {
    AlertDialog(
        textContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = follow::end,
        iconContentColor = AyWaBayanThemeTokens.colors.tint,
        icon = { Icon(painterResource(Res.drawable.ic_recite), null) },
        title = { Text(stringResource(Res.string.follow_voice)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.follow_voice_intro))
                Text(stringResource(Res.string.follow_voice_privacy), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(shapes = ButtonDefaults.shapes(), onClick = follow::accept) {
                Text(stringResource(Res.string.follow_voice_start))
            }
        },
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = follow::end) {
                Text(stringResource(Res.string.recite_cancel))
            }
        },
    )
}

@Composable
private fun FollowFailure(follow: VoiceFollow) {
    AlertDialog(
        textContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = follow::end,
        title = { Text(stringResource(Res.string.follow_voice)) },
        text = { Text(stringResource(failureMessage(follow.failure))) },
        confirmButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = follow::end) {
                Text(stringResource(Res.string.recite_done))
            }
        },
        // Permission refused in the system settings needs a visit there first; another attempt asks again.
        dismissButton = {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = follow::retry) {
                Text(stringResource(Res.string.follow_voice_retry))
            }
        },
    )
}

/** One row at the foot of the page: ✕, the microphone and what the follow hears. */
@Composable
internal fun VoiceFollowBar(follow: VoiceFollow) {
    val colors = AyWaBayanThemeTokens.colors
    SessionBar(follow::end, stringResource(Res.string.follow_voice_end)) {
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                followStatus(follow),
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                color = colors.text,
                style = MaterialTheme.typography.labelLargeEmphasized,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (follow.phase == VoiceFollow.Phase.LOADING) {
                LoadingIndicator(Modifier.size(36.dp), color = colors.tint)
            } else {
                Icon(
                    painterResource(Res.drawable.ic_recite),
                    stringResource(Res.string.follow_voice),
                    Modifier.size(24.dp),
                    tint = colors.tint,
                )
            }
            Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable
private fun followStatus(follow: VoiceFollow): String {
    val percent = (follow.progress * PERCENT).toInt()
    val ayah = follow.word?.ayah
    return when {
        follow.phase == VoiceFollow.Phase.LOADING && percent in 1 until PERCENT -> {
            stringResource(Res.string.recite_loading, percent.toArabicIndicDigits())
        }

        follow.phase == VoiceFollow.Phase.LOADING -> {
            stringResource(Res.string.follow_voice_preparing)
        }

        follow.searching && ayah == null -> {
            stringResource(Res.string.recite_searching)
        }

        ayah == null -> {
            stringResource(Res.string.recite_listening)
        }

        else -> {
            stringResource(Res.string.recite_at, ayah.surahInfo.nameArabic, ayah.ayah.toArabicIndicDigits())
        }
    }
}

private const val PERCENT = 100
