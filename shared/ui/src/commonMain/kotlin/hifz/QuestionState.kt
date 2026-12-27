package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.haithamassoli.aywabayan.core.hifz.HifzHeard
import kotlinx.serialization.json.Json

/** What has been done with the question so far, kept through a rotation: the take itself is not, and starts again. */
@Stable
internal class QuestionState(
    revealed: MutableState<Boolean>,
    chosen: MutableState<Boolean?>,
    heard: MutableState<HifzHeard?>,
) {
    var revealed by revealed

    /** Whether the reader chose rightly, in a question with choices. */
    var chosen by chosen
    var heard by heard

    /** The answer is on the screen: asked for, or recited. */
    val answered get() = revealed || heard != null
}

@Composable
internal fun rememberQuestionState(revealed: Boolean): QuestionState {
    val shown = rememberSaveable { mutableStateOf(revealed) }
    val chosen = rememberSaveable { mutableStateOf<Boolean?>(null) }
    val heard = rememberSaveable(stateSaver = HeardSaver) { mutableStateOf<HifzHeard?>(null) }
    return remember(shown, chosen, heard) { QuestionState(shown, chosen, heard) }
}

private val HeardSaver =
    Saver<HifzHeard?, String>(
        save = { heard -> heard?.let { Json.encodeToString(it) } },
        restore = { Json.decodeFromString<HifzHeard>(it) },
    )
