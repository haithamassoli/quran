package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.hifz.string
import com.haithamassoli.aywabayan.ui.reader.Recitation.Phase
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.quiz_again
import com.haithamassoli.aywabayan.ui.resources.quiz_end
import com.haithamassoli.aywabayan.ui.resources.quiz_mastered
import com.haithamassoli.aywabayan.ui.resources.quiz_score
import com.haithamassoli.aywabayan.ui.resources.recite_privacy
import com.haithamassoli.aywabayan.ui.resources.recite_start
import com.haithamassoli.aywabayan.ui.resources.similar_count
import com.haithamassoli.aywabayan.ui.resources.similar_reveal
import com.haithamassoli.aywabayan.ui.resources.tools_review
import com.haithamassoli.aywabayan.ui.resources.tools_review_hint
import com.haithamassoli.aywabayan.ui.study.AyahCard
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
    val row = deck.order.getOrNull(cursor)?.let(deck.rows::get)
    PracticeSheet(Res.string.tools_review, close) {
        val arriving = Modifier.fadesInOn(cursor, 12.dp)
        if (row == null) {
            Text(stringResource(Res.string.quiz_end))
            Text(
                stringResource(
                    Res.string.quiz_score,
                    score.toArabicIndicDigits(),
                    deck.order.size.toArabicIndicDigits(),
                ),
            )
        } else {
            Text(
                stringResource(
                    Res.string.similar_count,
                    (cursor + 1).toArabicIndicDigits(),
                    deck.order.size.toArabicIndicDigits(),
                ),
                style = MaterialTheme.typography.labelLarge,
            )
            key(cursor) {
                Question(row, recite, arriving) { mastered ->
                    if (mastered) practice.master(row.key) else practice.confirmSpot(row.key.toString())
                    if (mastered) score++
                    cursor++
                }
            }
        }
    }
}

@Composable
private fun Question(
    row: SearchableAyah,
    recite: (Passage) -> Unit,
    modifier: Modifier = Modifier,
    next: (Boolean) -> Unit,
) {
    var revealed by remember { mutableStateOf(false) }
    Column(
        // The answer takes its room smoothly, and the buttons under it move aside for it.
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .animateContentSize(MaterialTheme.motionScheme.defaultEffectsSpec()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(recitationPlace(row.key), style = MaterialTheme.typography.titleMedium)
        if (revealed) {
            AyahCard(row.text, row.key, Modifier.fadesIn(AnswerRise))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { next(true) }) { Text(stringResource(Res.string.quiz_mastered)) }
                TextButton(onClick = { next(false) }) { Text(stringResource(Res.string.quiz_again)) }
            }
        } else {
            Text(stringResource(Res.string.tools_review_hint))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { revealed = true }) { Text(stringResource(Res.string.similar_reveal)) }
                TextButton(onClick = { recite(Passage(row.key.surah, row.key.ayah, row.key.ayah)) }) {
                    Text(stringResource(Res.string.recite_start))
                }
            }
            Text(stringResource(Res.string.recite_privacy), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** How far an answer travels to its place when the reader asks for it. */
private val AnswerRise = 8.dp
