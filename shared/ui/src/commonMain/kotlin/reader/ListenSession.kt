package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.practice.repeatStep
import com.haithamassoli.aywabayan.data.listening.RecitationClip
import com.haithamassoli.aywabayan.ui.listening.attempt
import com.haithamassoli.aywabayan.ui.study.panel.PlaybackState
import com.haithamassoli.aywabayan.ui.study.panel.WordAudioPlayer
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.ceil
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal data class ListenOptions(
    val passage: Passage,
    val reciter: String = Reciters.all.first().id,
    val each: Int = 3,
    val rounds: Int = 1,
    val gap: Int = 2,
    val hide: Boolean = true,
)

/**
 * One clip per step: an ayah's own file, or its stretch of the surah's file. The effect running play() owns that
 * player, including cancellation on pause, background or dismissal. An interrupted clip resumes at its start so we
 * never skip an unheard ayah.
 */
internal class ListenSession(
    val options: ListenOptions,
) {
    private var index by mutableIntStateOf(0)

    /** What sounds now. */
    private var clip: WordAudioPlayer? = null

    /**
     * How much of the ayah has been heard, from 0 to 1. No state tells when it grows: ask again while it plays. Paused it
     * is 0, for the ayah then starts over, and that is a state: who read it last is told.
     */
    val progress: Float get() = if (paused) 0f else clip?.progress ?: 0f

    /** What the step on now runs in: to go to another ayah cuts it short, and [play] goes on from there. */
    private var running: Job? = null
    val step get() = with(options) { repeatStep(passage.from, passage.to, each, rounds, index) }
    var paused by mutableStateOf(false)
    var failed by mutableStateOf(false)
        private set
    var waiting by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set

    /** The seconds left to repeat the ayah, while [waiting]. */
    var left by mutableIntStateOf(0)
        private set

    /** The reader went on before an ayah was heard as often as chosen. */
    var skipped by mutableStateOf(false)
        private set

    /**
     * To the first repetition of the next ayah, or of the one before. In order: past the last ayah of the passage comes
     * its next round, and past the last round the end. Before the first ayah there is none, so it starts over. What
     * the reader paused stays paused, but a failure that stopped it does not hold the next ayah back.
     */
    fun turn(forward: Boolean) {
        if (step == null) return
        val ayah = index / options.each + if (forward) 1 else -1
        index = ayah.coerceAtLeast(0) * options.each
        if (forward) skipped = true
        if (failed) paused = false
        failed = false
        running?.cancel()
    }

    suspend fun play(
        create: () -> WordAudioPlayer,
        resolve: suspend (String, AyahKey) -> RecitationClip,
    ) {
        failed = false
        while (!paused && step != null) {
            coroutineScope {
                launch(start = CoroutineStart.UNDISPATCHED) {
                    running = coroutineContext.job
                    hear(create, resolve)
                }
            }
        }
    }

    /** One step: the ayah, then the time to repeat it. */
    private suspend fun hear(
        create: () -> WordAudioPlayer,
        resolve: suspend (String, AyahKey) -> RecitationClip,
    ) {
        val current = step ?: return
        loading = true
        // Cancelled while the timings load (a pause, the app in the background): loading must not outlive it.
        val clip =
            try {
                attempt { resolve(options.reciter, AyahKey(options.passage.surah, current.ayah)) }
            } finally {
                loading = false
            }
        if (clip == null || !stream(create(), clip)) {
            failed = true
            paused = true
            return
        }
        waiting = true
        try {
            for (second in options.gap downTo 1) {
                left = second
                delay(1.seconds)
            }
            index++
        } finally {
            waiting = false
        }
    }

    private suspend fun stream(
        player: WordAudioPlayer,
        clip: RecitationClip,
    ): Boolean {
        loading = true
        this.clip = player
        try {
            player.play(clip.source, clip.start, clip.end)
            // A terminal callback may arrive before a collector sees PLAYING on a very short ayah.
            val result =
                withTimeoutOrNull(LOAD_TIMEOUT) { player.state.first { it != PlaybackState.LOADING } }
            loading = false
            val end =
                if (result == PlaybackState.PLAYING) {
                    withTimeoutOrNull(CLIP_TIMEOUT) { player.state.first { it != PlaybackState.PLAYING } }
                } else {
                    result
                }
            return end == PlaybackState.IDLE
        } finally {
            this.clip = null
            player.release()
            loading = false
        }
    }
}

/** The network may stall after the first frame, even when the player reports no error. */
private val LOAD_TIMEOUT = 25.seconds
private val CLIP_TIMEOUT = 10.minutes

/** How many of the [words] of an ayah show while [fraction] of it does: the first ones, up to all of them. */
internal fun shownWords(
    words: Int,
    fraction: Double,
): Int = ceil(words * fraction).toInt()

internal fun reciterName(id: String): String = Reciters.require(id).name
