package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.askedWords
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.alsoBegins
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_about_ayahs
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
 * What is asked about and the answer to it on one card, which stays the same from the question to its marks: the words
 * still to say stand under bars, one for each line, so that how much is wanted is seen and not counted, and come out
 * where they stood as the microphone hears them. In an [exam] none comes out: the bar takes a colour, and the reader
 * knows only that they are followed.
 *
 * While the reader thinks they can ask where the ayah is, which costs nothing, or for a word of the answer, which the
 * grade remembers.
 */
@Composable
internal fun AnswerCard(
    posed: PosedQuestion,
    state: QuestionState,
    take: AnswerTake?,
    follow: AnswerFollow,
    lines: Int,
    exam: Boolean,
) {
    val question = posed.question
    val words = posed.words
    val done = state.done
    val view = AnswerView(words, done, take, exam)
    val asked = remember(posed, lines) { question.askedWords(words.count, words.given, lines).last + 1 }
    val until = view.until(asked)
    val line = remember(posed, until) { AnswerLine(words, until) }
    FollowAnswer(follow, view.running, view.spot?.takeIf { it in line.places }?.let(line::range))
    RoundCard {
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AnswerPlace(posed, done)
            val after = question.kind == HifzQuestionKind.JOIN || question.kind == HifzQuestionKind.SURAHS
            if (after) AskedBy(posed.row)
            // A long answer would push what can be done with it off the card.
            AnswerText(line, view::look, view.at, follow, maxLines = if (view.short) MOST_LINES else Int.MAX_VALUE)
            // The ayah asked for comes before the one it is asked by.
            if (question.kind == HifzQuestionKind.PREVIOUS) AskedBy(posed.row)
            if (done.hints > 0 && !done.answered) HintsCount(words.text(view.shown - 1))
        }
        // An examiner tells the words and counts it: in an exam no button does.
        if (!done.answered && !view.running) Helps(posed, state, word = !exam && view.shown < words.count)
    }
}

/** How much of an answer is on the screen now, and which word of it the page keeps in sight. */
private class AnswerView(
    private val words: AnswerWords,
    private val done: QuestionDone,
    take: AnswerTake?,
    private val exam: Boolean,
) {
    val running = take?.running == true && !done.answered
    private val read = if (running) take?.read.orEmpty() else emptySet()
    val at = take?.at.takeIf { running }

    /** How many of the first words show without being said. */
    val shown = words.given + done.hints
    val short get() = !done.answered && !running && shown <= FEW_WORDS

    /** The word heard last, and after the take the first that went wrong. */
    val spot get() = at ?: done.heard?.faults?.minOrNull()

    /** How many words are on the card. Who goes on past what was [asked] sees that they are followed there too. */
    fun until(asked: Int) = if (done.answered) words.count else maxOf(asked, shown, (read.maxOrNull() ?: 0) + 1)

    fun look(place: Int): WordLook =
        when {
            done.answered -> lookOf(place, done.heard)
            place < shown -> WordLook.SHOWN
            place !in read -> WordLook.HIDDEN
            exam -> WordLook.SAID
            else -> WordLook.SHOWN
        }
}

/** Where the answer stands once it is known, and before that where the ayah asked about does. */
@Composable
private fun AnswerPlace(
    posed: PosedQuestion,
    done: QuestionDone,
) {
    if (done.answered) {
        Hint(answerPlace(posed))
    } else if (posed.placeable && (done.placed || posed.common)) {
        Hint(recitationPlace(posed.row.key))
    }
}

@Composable
private fun AskedBy(row: SearchableAyah) = QuranText(row.text, Modifier.fillMaxWidth(), size = AnswerSize)

@Composable
private fun HintsCount(word: String) {
    val counts = stringResource(Res.string.hifz_word_counts)
    Hint(
        counts,
        Modifier.semantics {
            liveRegion = LiveRegionMode.Polite
            // The word is up in the ayah, and the button that told it keeps the focus.
            contentDescription = "$word. $counts"
        },
    )
}

/** «الملك ٣–٥». */
@Composable
private fun answerPlace(posed: PosedQuestion): String {
    val first = posed.rows[posed.question.first].key
    val last = posed.rows[posed.question.last].key
    return if (first == last) {
        recitationPlace(first)
    } else {
        stringResource(
            Res.string.hifz_about_ayahs,
            surahName(first.surah),
            first.ayah.toArabicIndicDigits(),
            last.ayah.toArabicIndicDigits(),
        )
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

private const val MOST_LINES = 7

/** As many words shown as fill three lines or so: the answer of who asked for more is read, and not only begun. */
private const val FEW_WORDS = 15
