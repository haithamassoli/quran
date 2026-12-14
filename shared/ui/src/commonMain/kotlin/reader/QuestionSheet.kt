package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.practice.quizSimilar
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.comparePassages
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.ui.designsystem.displayDigits
import com.haithamassoli.aywabayan.ui.designsystem.displayNumber
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.quiz_again
import com.haithamassoli.aywabayan.ui.resources.quiz_end
import com.haithamassoli.aywabayan.ui.resources.quiz_mastered
import com.haithamassoli.aywabayan.ui.resources.quiz_recite_first
import com.haithamassoli.aywabayan.ui.resources.quiz_recite_second
import com.haithamassoli.aywabayan.ui.resources.quiz_score
import com.haithamassoli.aywabayan.ui.resources.recite_privacy
import com.haithamassoli.aywabayan.ui.resources.recite_start
import com.haithamassoli.aywabayan.ui.resources.similar_count
import com.haithamassoli.aywabayan.ui.resources.similar_reveal
import com.haithamassoli.aywabayan.ui.resources.tools_review_hint
import com.haithamassoli.aywabayan.ui.study.AyahCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** Preserve the question cursor when switching to a microphone take, including across page changes. */
@Composable
internal fun QuestionSheet(
    deck: Questions,
    practice: Memorization,
    close: () -> Unit,
    recite: (Passage) -> Unit,
) {
    var score by remember(deck) { mutableIntStateOf(0) }
    var cursor by remember(deck) { mutableIntStateOf(0) }
    if (practice.recitation.phase != Recitation.Phase.IDLE) return
    val kind = deck.request.kind
    val index = deck.order.getOrNull(cursor)
    PracticeSheet(kind.label, close) {
        if (index == null) {
            Text(stringResource(Res.string.quiz_end))
            Text(
                stringResource(
                    Res.string.quiz_score,
                    score.displayNumber(),
                    deck.order.size.displayNumber(),
                ),
            )
        } else {
            Text(
                stringResource(
                    Res.string.similar_count,
                    (cursor + 1).displayNumber(),
                    deck.order.size.displayNumber(),
                ),
                style = MaterialTheme.typography.labelLarge,
            )
            key(cursor) {
                Question(deck, index, practice, recite) { mastered ->
                    if (mastered) score++
                    cursor++
                }
            }
        }
    }
}

@Composable
private fun Question(
    deck: Questions,
    index: Int,
    practice: Memorization,
    recite: (Passage) -> Unit,
    next: (Boolean) -> Unit,
) {
    val kind = deck.request.kind
    val row = deck.rows[index]
    var revealed by remember { mutableStateOf(false) }
    val second = questionPartner(deck, index)
    if (kind == DrillKind.SIMILAR && second == null) {
        CircularProgressIndicator()
        return
    }
    val answers = if (kind == DrillKind.NEXT) listOfNotNull(second) else listOfNotNull(row, second)
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (kind == DrillKind.SIMILAR && second != null) {
            val diff = remember(row, second) { comparePassages(row.text, second.text) }
            VerseCard(row, diff.first, !revealed)
            VerseCard(second, diff.second, !revealed)
        } else {
            Prompt(row, revealed, kind)
            if (revealed && second != null) {
                Prompt(second, true, kind)
            }
        }
        if (revealed) {
            Grade { mastered ->
                answers.forEach {
                    if (mastered) practice.master(it.key) else practice.confirmSpot(it.key.toString())
                }
                next(mastered)
            }
        } else {
            if (kind == DrillKind.WEAK) Text(stringResource(Res.string.tools_review_hint))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { revealed = true }) { Text(stringResource(Res.string.similar_reveal)) }
                ReciteAnswers(questionPassages(kind, answers), recite)
            }
            Text(stringResource(Res.string.recite_privacy).displayDigits(), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReciteAnswers(
    passages: List<Passage>,
    recite: (Passage) -> Unit,
) {
    passages.forEachIndexed { index, passage ->
        val label =
            when {
                passages.size == 1 -> Res.string.recite_start
                index == 0 -> Res.string.quiz_recite_first
                else -> Res.string.quiz_recite_second
            }
        TextButton(onClick = { recite(passage) }) { Text(stringResource(label)) }
    }
}

/** The voice engine accepts one continuous range. Offer separate takes for two distinct locations. */
internal fun questionPassages(
    kind: DrillKind,
    answers: List<SearchableAyah>,
): List<Passage> {
    val target = answers.first().key
    val last = answers.last().key
    return if (kind == DrillKind.BRIDGE && target.surah == last.surah) {
        listOf(Passage(target.surah, target.ayah, last.ayah))
    } else {
        answers.map { Passage(it.key.surah, it.key.ayah, it.key.ayah) }
    }
}

@Composable
private fun Grade(grade: (Boolean) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { grade(true) }) { Text(stringResource(Res.string.quiz_mastered)) }
        TextButton(onClick = { grade(false) }) { Text(stringResource(Res.string.quiz_again)) }
    }
}

@Composable
private fun Prompt(
    row: SearchableAyah,
    revealed: Boolean,
    kind: DrillKind,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(recitationPlace(row.key), style = MaterialTheme.typography.titleMedium)
        if (revealed || kind == DrillKind.NEXT) {
            AyahCard(row.text, row.key)
        } else if ((kind == DrillKind.COMPLETE || kind == DrillKind.BRIDGE) && ' ' in row.text.trim()) {
            Text(
                row.text.trim().substringBefore(' '),
                fontFamily = rememberPackFont(PackFont.HAFS),
                fontSize = 24.sp,
                lineHeight = 44.sp,
            )
        }
    }
}

@Composable
private fun questionPartner(
    deck: Questions,
    index: Int,
): SearchableAyah? {
    val kind = deck.request.kind
    val partner by produceState<SearchableAyah?>(null, deck, index) {
        if (kind == DrillKind.SIMILAR) {
            value = withContext(Dispatchers.Default) { deck.rows.getOrNull(quizSimilar(deck.texts, index)) }
        }
    }
    return when (kind) {
        DrillKind.SIMILAR -> partner
        DrillKind.NEXT, DrillKind.BRIDGE -> deck.rows[index + 1]
        else -> null
    }
}
