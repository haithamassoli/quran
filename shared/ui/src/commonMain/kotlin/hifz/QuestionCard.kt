package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.lines
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.alsoBegins
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_where
import com.haithamassoli.aywabayan.ui.resources.hifz_word
import com.haithamassoli.aywabayan.ui.resources.hifz_word_counts
import com.haithamassoli.aywabayan.ui.resources.hifz_word_label
import com.haithamassoli.aywabayan.ui.resources.ic_hint
import com.haithamassoli.aywabayan.ui.resources.ic_visibility
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * What is asked about, with a bar for each line of the answer still hidden: how much is wanted is seen and not
 * counted. While the reader thinks they can ask where the ayah is, which costs nothing, or for a word of the answer
 * ([helped]), which the grade remembers.
 */
@Composable
internal fun HiddenAnswer(
    posed: PosedQuestion,
    state: QuestionState,
    lines: Int,
    helped: Boolean,
    waiting: Boolean,
) {
    val question = posed.question
    val done = state.done
    val shown = posed.words.given + done.hints
    HifzCard {
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (posed.placeable && (done.placed || posed.common)) Hint(recitationPlace(posed.row.key))
            val after = question.kind == HifzQuestionKind.JOIN || question.kind == HifzQuestionKind.SURAHS
            if (after) QuranText(posed.row.text, Modifier.fillMaxWidth(), size = AskedSize)
            if (shown > 0) QuranText(posed.words.first(shown), Modifier.fillMaxWidth(), size = AskedSize)
            HiddenLines(posed.hiddenLines(lines, shown))
            // The ayah asked for comes before the one it is asked by.
            if (question.kind ==
                HifzQuestionKind.PREVIOUS
            ) {
                QuranText(posed.row.text, Modifier.fillMaxWidth(), size = AskedSize)
            }
            if (done.hints > 0) {
                val counts = stringResource(Res.string.hifz_word_counts)
                val said = "${posed.words.text(shown - 1)}. $counts"
                Hint(
                    counts,
                    Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        // The word is up in the ayah, and the button that told it keeps the focus.
                        contentDescription = said
                    },
                )
            }
        }
        if (waiting) Helps(posed, state, word = helped && shown < posed.words.count)
    }
}

@Composable
private fun Helps(
    posed: PosedQuestion,
    state: QuestionState,
    word: Boolean,
) {
    Row(Modifier.fillMaxWidth()) {
        if (posed.placeable && !state.done.placed && !posed.common) {
            Help(
                Res.drawable.ic_visibility,
                stringResource(Res.string.hifz_where),
                { state.change { copy(placed = true) } },
            )
        }
        // At its end of the row, also when the other is gone: it is pressed again and again.
        Spacer(Modifier.weight(1f))
        if (word) {
            val label = stringResource(Res.string.hifz_word_label)
            Help(
                Res.drawable.ic_hint,
                stringResource(Res.string.hifz_word),
                {
                    // A second press can come before the button is gone.
                    state.change {
                        if (posed.words.given + hints <
                            posed.words.count
                        ) {
                            copy(hints = hints + 1)
                        } else {
                            this
                        }
                    }
                },
                Modifier.semantics { contentDescription = label },
            )
        }
    }
}

@Composable
private fun Help(
    icon: DrawableResource,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(onClick = onClick, shapes = ButtonDefaults.shapes(), modifier = modifier) {
        Icon(painterResource(icon), null, Modifier.padding(end = 8.dp).size(20.dp))
        Text(label, style = MaterialTheme.typography.titleSmall)
    }
}

/** The last one ends early, as a recitation does. */
@Composable
private fun HiddenLines(count: Int) {
    val color = MaterialTheme.colorScheme.surfaceVariant
    Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(count) { index ->
            Box(
                Modifier
                    .fillMaxWidth(if (index == count - 1) SHORT_LINE else 1f)
                    .height(28.dp)
                    .background(color, RoundedCornerShape(10.dp)),
            )
        }
    }
}

/** The lines of the answer that the words [shown] leave, up to [MOST_BARS]; [asked] is how much of it is to be recited. */
private fun PosedQuestion.hiddenLines(
    asked: Int,
    shown: Int,
): Int {
    val left = words.count - shown
    if (left <= 0) return 0
    val lines = if (question.kind == HifzQuestionKind.CONTINUE) minOf(question.lines, asked) else question.lines
    return ((lines * left + words.count - 1) / words.count).coerceIn(1, MOST_BARS)
}

/** Asked where it is, these would have their answer in the place itself. */
internal val HifzQuestion.placeable: Boolean
    get() =
        when (kind) {
            HifzQuestionKind.CONTINUE, HifzQuestionKind.COMPLETE -> true
            HifzQuestionKind.PREVIOUS, HifzQuestionKind.JOIN -> true
            else -> false
        }

/**
 * Whether another ayah begins with what is on the screen of the one it asks by. The reader cannot know which is meant,
 * so its place is told from the start and is no help.
 */
internal fun HifzQuestion.alsoBegins(
    rows: List<SearchableAyah>,
    words: AnswerWords,
): Boolean = alsoBegins(ayah, if (opens) words.first(words.given) else rows[ayah].text, rows.map { it.text })

/** Larger than the ayahs of an answer: a few words are all there is to read. */
private val AskedSize = 28.sp
private const val MOST_BARS = 5
private const val SHORT_LINE = 0.6f
