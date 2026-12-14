package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.practice.recitationUrl
import com.haithamassoli.aywabayan.core.practice.reciterIds
import com.haithamassoli.aywabayan.core.practice.repeatStep
import com.haithamassoli.aywabayan.ui.study.panel.PlaybackState
import com.haithamassoli.aywabayan.ui.study.panel.WordAudioPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal data class ListenOptions(
    val passage: Passage,
    val reciter: String = reciterIds().first(),
    val each: Int = 3,
    val rounds: Int = 1,
    val gap: Int = 2,
    val hide: Boolean = true,
)

/**
 * One streaming clip per step. The effect running play() owns that player, including cancellation on pause,
 * background or dismissal. An interrupted clip resumes at its start so we never skip an unheard ayah.
 */
internal class ListenSession(
    val options: ListenOptions,
) {
    private var index by mutableIntStateOf(0)
    val step get() = with(options) { repeatStep(passage.from, passage.to, each, rounds, index) }
    var paused by mutableStateOf(false)
    var failed by mutableStateOf(false)
        private set
    var waiting by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set

    suspend fun play(create: () -> WordAudioPlayer) {
        failed = false
        while (!paused) {
            val current = step ?: return
            val url = recitationUrl(options.reciter, options.passage.surah, current.ayah)
            if (!stream(create(), url)) {
                failed = true
                paused = true
                break
            }
            waiting = true
            try {
                delay(options.gap.seconds)
                index++
            } finally {
                waiting = false
            }
        }
    }

    private suspend fun stream(
        player: WordAudioPlayer,
        url: String,
    ): Boolean {
        loading = true
        try {
            player.toggle(url)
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
            player.release()
            loading = false
        }
    }
}

/** The network may stall after the first frame, even when the player reports no error. */
private val LOAD_TIMEOUT = 25.seconds
private val CLIP_TIMEOUT = 10.minutes

/** Omit hidden words from accessibility text as well. Keep all the original marks on the words that remain. */
internal fun listeningPrompt(
    text: String,
    fraction: Double,
): String {
    if (fraction >= 1.0) return text
    val words = text.trim().split(' ')
    val visible = kotlin.math.ceil(words.size * fraction).toInt()
    return words.mapIndexed { index, word -> if (index < visible) word else "ـــ" }.joinToString(" ")
}
