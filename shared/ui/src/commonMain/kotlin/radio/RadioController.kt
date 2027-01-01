package com.haithamassoli.aywabayan.ui.radio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import com.haithamassoli.aywabayan.core.radio.RadioMedia
import com.haithamassoli.aywabayan.core.radio.RadioProgram
import com.haithamassoli.aywabayan.core.radio.RadioPrograms
import com.haithamassoli.aywabayan.core.radio.nowPlaying
import com.haithamassoli.aywabayan.data.radio.RadioLibrary
import com.haithamassoli.aywabayan.data.radio.RadioPreferences
import com.haithamassoli.aywabayan.ui.listening.LastingVoice
import com.haithamassoli.aywabayan.ui.listening.PlaybackTurn
import com.haithamassoli.aywabayan.ui.listening.SleepTimer
import com.haithamassoli.aywabayan.ui.listening.TransportControls
import com.haithamassoli.aywabayan.ui.listening.attempt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import kotlin.time.TimeMark
import kotlin.time.TimeSource

@Immutable
internal data class RadioState(
    /** What was heard last is known. */
    val ready: Boolean = false,
    /** What is heard, or what the play button begins. */
    val program: RadioProgram = RadioPrograms.first,
    /** It was played since the app started, and there is something to go back to. */
    val begun: Boolean = false,
    /** Asked to play: it is heard, or [loading]. */
    val playing: Boolean = false,
    val loading: Boolean = false,
    /** A recording or a video that is paused and still there, with the last frame of its picture; see [RadioPlayer.hold]. */
    val held: Boolean = false,
    val failure: RadioFailure? = null,
    /** What the station says it broadcasts now, where that says something. */
    val now: String? = null,
    /** The ids of the starred programs, also of those this version does not know. */
    val favorites: Set<String> = emptySet(),
    val timer: SleepTimer = SleepTimer.OFF,
    /** The width of the picture for a height of one, once there is a picture. */
    val ratio: Float? = null,
) {
    /** It sounds: what moves with the voice may move. */
    val heard get() = playing && !loading

    /** There is a picture to see, or about to be. Without one the cover stands there rather than a black box. */
    val pictured get() = program.media.picture && (playing || held)
}

/**
 * «الإذاعة», for as long as the app lives, as the recitation is: both go on behind other screens and under a locked one,
 * one at a time ([PlaybackTurn]).
 *
 * A station is heard live or not at all: a pause closes its connection, and playing goes on with what is broadcast then.
 * A recording or a video keeps its place. What is lost on the way is asked for again for [PATIENCE], also out of a pocket:
 * nobody is there to press the button again.
 *
 * TooManyFunctions is suppressed: as with the recitation, the system's transport and the screen share one owner.
 */
@Suppress("TooManyFunctions")
internal class RadioController(
    private val library: RadioLibrary,
    private val turn: PlaybackTurn,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val timeSource: TimeSource = TimeSource.Monotonic,
    createPlayer: (TransportControls) -> RadioPlayer = { createRadioPlayer(it, library::securely) },
) : TransportControls,
    LastingVoice {
    private val player by lazy { createPlayer(this) }
    private val mutable = MutableStateFlow(RadioState())
    val state = mutable.asStateFlow()
    private var current by mutable::value
    private var saved = RadioPreferences()

    /** What the player says of a program opened before the last one is not about what is heard. */
    private var generation = 0

    /** Where a recording or a video goes on. */
    private var kept = Duration.ZERO

    /** Since when it is lost, and how often it was asked for since. */
    private var lost: TimeMark? = null
    private var tries = 0
    private var heardSince: TimeMark? = null
    private var retry: Job? = null

    /** Runs while it is asked to play and nothing is heard. */
    private var patience: Job? = null
    private var deadline: TimeMark? = null
    private var timing: Job? = null

    init {
        scope.launch {
            library.saved.collect {
                saved = it
                val last = RadioPrograms.find(it.last).takeUnless { current.ready || current.begun }
                current = current.copy(ready = true, favorites = it.favorites, program = last ?: current.program)
            }
        }
    }

    override val sounding get() = current.playing
    override val hasNext get() = RadioPrograms.after(current.program) != null
    override val hasPrevious get() = RadioPrograms.before(current.program) != null

    /** Heard from now on, unless it is already. */
    fun play(program: RadioProgram) {
        if (program == current.program) return play()
        kept = Duration.ZERO
        begin(program)
    }

    override fun play() {
        if (current.playing) return
        if (current.held) {
            turn.take(this)
            current = current.copy(playing = true, held = false, failure = null)
            player.resume()
        } else {
            begin(current.program)
        }
    }

    fun toggle() = if (current.playing) pause() else play()

    override fun pause() {
        if (!current.playing) return
        val held = current.heard && !current.program.media.live
        if (held) {
            player.hold()
        } else {
            forgetOpen()
            patience?.cancel()
            player.release()
        }
        current = current.copy(playing = false, loading = false, held = held)
    }

    override fun giveWay() {
        forgetOpen()
        patience?.cancel()
        player.stop()
        current = current.copy(playing = false, loading = false, held = false)
    }

    /** Its picture is out of sight: it would be fetched, decoded and paid for without anybody watching. */
    fun leavePicture() {
        if (current.begun && current.program.media.picture) giveWay()
    }

    override fun next() {
        RadioPrograms.after(current.program)?.let(::play)
    }

    override fun previous() {
        RadioPrograms.before(current.program)?.let(::play)
    }

    override fun seekTo(place: Duration) {
        if (current.program.media.live) return
        kept = place
        if (current.playing || current.held) player.seekTo(place)
    }

    /** How far into a recording or a video it is. Asked for rather than told, as only an open screen shows it. */
    fun place(): Duration =
        if (current.playing ||
            current.held
        ) {
            player.place.takeIf { it > Duration.ZERO } ?: kept
        } else {
            kept
        }

    fun length(): Duration? = player.length

    fun toggleFavorite(program: RadioProgram) {
        // Told from what is saved: a second press may come before the first one shows.
        update {
            it.copy(
                favorites =
                    if (program.id in
                        it.favorites
                    ) {
                        it.favorites - program.id
                    } else {
                        it.favorites + program.id
                    },
            )
        }
    }

    /** The voice stops when it is over. It runs on through a pause and a change of station. */
    fun setTimer(timer: SleepTimer) {
        timing?.cancel()
        deadline = null
        current = current.copy(timer = timer)
        if (timer.minutes == 0) return
        val length = timer.minutes.minutes
        deadline = timeSource.markNow() + length
        timing =
            scope.launch {
                delay(length)
                deadline = null
                current = current.copy(timer = SleepTimer.OFF)
                silence()
            }
    }

    /** Also what the system has paused for a call: it would play again once that is over. */
    private fun silence() {
        when {
            current.playing -> pause()
            current.held -> player.hold()
            current.begun -> player.release()
        }
    }

    fun remainingMinutes(): Int? =
        deadline?.let { ceil(-it.elapsedNow().toDouble(DurationUnit.MINUTES)).toInt().coerceAtLeast(0) }

    @Composable
    fun Picture(modifier: Modifier = Modifier) = player.Picture(modifier)

    private fun update(change: (RadioPreferences) -> RadioPreferences) {
        scope.launch { attempt { library.update(change) } }
    }

    private fun begin(program: RadioProgram) {
        turn.take(this)
        lost = null
        heardSince = null
        current =
            current.copy(
                program = program,
                begun = true,
                playing = true,
                loading = true,
                held = false,
                failure = null,
                now = null,
                ratio = null,
            )
        patience?.cancel()
        expectSound()
        open()
    }

    /**
     * Gives it up once nothing was heard for [PATIENCE]. Not left to the next failure: a connection that brings a little
     * now and then never fails, and never sounds.
     */
    private fun expectSound() {
        if (patience?.isActive == true) return
        patience =
            scope.launch {
                delay(PATIENCE)
                fail(RadioFailure.CONNECTION)
            }
    }

    private fun open() {
        retry?.cancel()
        player.play(current.program, kept, Events(++generation))
        // What it announced before the connection broke off holds until it says something else.
        current.now?.let(player::describe)
    }

    /** Nothing that was asked for is waited for any more, and the place stays. */
    private fun forgetOpen() {
        if (!current.program.media.live) kept = place()
        generation++
        retry?.cancel()
    }

    private fun fail(failure: RadioFailure) {
        giveWay()
        current = current.copy(failure = failure)
    }

    /** Asks for it again, each time after a longer wait, until it has been gone for [PATIENCE]. */
    private fun recover() {
        // One that comes back for a few seconds and breaks off again was never found.
        val steady = heardSince?.let { it.elapsedNow() > STEADY } == true
        val since = lost.takeUnless { steady } ?: timeSource.markNow().also { tries = 0 }
        lost = since
        heardSince = null
        if (since.elapsedNow() > PATIENCE) return fail(RadioFailure.CONNECTION)
        forgetOpen()
        current = current.copy(loading = true)
        expectSound()
        val wait = (1 shl tries++).coerceAtMost(LONGEST_WAIT).seconds
        retry =
            scope.launch {
                delay(wait)
                open()
            }
    }

    private inner class Events(
        private val token: Int,
    ) : RadioEvents {
        private val valid get() = token == generation

        override fun heard() {
            if (!valid) return
            patience?.cancel()
            if (heardSince == null) heardSince = timeSource.markNow()
            current = current.copy(loading = false)
            val program = current.program
            // What is offered next time has to sound from the screen that offers it.
            if (program.id != saved.last && !program.media.picture) update { it.copy(last = program.id) }
        }

        override fun waiting() {
            if (!valid || !current.playing) return
            current = current.copy(loading = true)
            expectSound()
        }

        override fun ended() {
            if (!valid) return
            if (current.program.media.live) return recover()
            kept = Duration.ZERO
            val goesOn = current.playing && current.program.media == RadioMedia.RECORDING
            val next = if (goesOn) RadioPrograms.after(current.program) else null
            if (next != null) {
                begin(next)
            } else {
                generation++
                patience?.cancel()
                player.release()
                current = current.copy(playing = false, loading = false, held = false)
            }
        }

        override fun failed(failure: RadioFailure) {
            if (!valid) return
            when {
                // What is held goes on loading. It is asked for again once the reader plays it, and not by itself.
                !current.playing -> {
                    forgetOpen()
                    player.release()
                    current = current.copy(held = false)
                }

                failure == RadioFailure.CONNECTION -> {
                    recover()
                }

                else -> {
                    fail(failure)
                }
            }
        }

        override fun title(text: String) {
            if (!valid) return
            val program = current.program
            val now = program.nowPlaying(text)
            if (now == current.now) return
            current = current.copy(now = now)
            player.describe(now ?: program.detail)
        }

        override fun picture(ratio: Float) {
            if (valid) current = current.copy(ratio = ratio)
        }
    }

    private companion object {
        /** A tunnel or a change from Wi-Fi to the phone's network is over by then; what is not costs the battery. */
        val PATIENCE = 30.seconds
        val STEADY = 30.seconds

        /** In seconds. */
        const val LONGEST_WAIT = 8
    }
}
