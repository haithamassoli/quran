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
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.hintedGrade
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What has been done with the question so far, kept through a rotation: the take itself is not, and starts again. In
 * one place for the whole question, since on its side the phone puts the parts of the screen elsewhere, and what a part
 * remembered for itself would be gone.
 */
@Serializable
internal data class QuestionDone(
    val revealed: Boolean = false,
    /** Whether the reader chose rightly, in a question with choices. */
    val chosen: Boolean? = null,
    val heard: HifzHeard? = null,
    /** How many words of the answer the reader had shown to them. */
    val hints: Int = 0,
    /** Where the ayah is has been asked for. */
    val placed: Boolean = false,
    /** The ayahs touched so far, where they are to be put in order. */
    val picked: List<Int> = emptyList(),
    /** The reader grades the answer themselves, instead of what the microphone made of it. */
    val changing: Boolean = false,
    /** The sheet of an exam, once something of it was changed. */
    val prompts: Int? = null,
    val openings: Int? = null,
) {
    /** The answer is on the screen: asked for, or recited. */
    val answered get() = revealed || heard != null

    /**
     * The reader did nothing with it yet, and it can be left for another. Not once a word was shown: asked again it
     * would come without the word, which would then have cost nothing.
     */
    val untouched get() = !answered && chosen == null && hints == 0

    /** The best a reader who was shown words can say of the answer, and the microphone too. */
    val grades: List<HifzStrength> get() = Grades.filter { it <= hintedGrade(HifzStrength.STRONG, hints) }
}

@Stable
internal class QuestionState(
    done: MutableState<QuestionDone>,
) {
    var done by done

    fun change(change: QuestionDone.() -> QuestionDone) {
        done = done.change()
    }
}

@Composable
internal fun rememberQuestionState(revealed: Boolean): QuestionState {
    val done = rememberSaveable(stateSaver = DoneSaver) { mutableStateOf(QuestionDone(revealed)) }
    return remember(done) { QuestionState(done) }
}

private val DoneSaver =
    Saver<QuestionDone, String>(
        save = { Json.encodeToString(it) },
        restore = { Json.decodeFromString<QuestionDone>(it) },
    )
