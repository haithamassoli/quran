package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.NumberBadge
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_order_again
import com.haithamassoli.aywabayan.ui.resources.hifz_place
import com.haithamassoli.aywabayan.ui.resources.hifz_question_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_right
import com.haithamassoli.aywabayan.ui.resources.hifz_wrong
import com.haithamassoli.aywabayan.ui.resources.ic_check
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What is asked about, then, on request, the ayahs of the answer. */
@Composable
internal fun RecalledAnswer(
    question: HifzQuestion,
    rows: List<SearchableAyah>,
    revealed: Boolean,
) {
    val row = rows[question.ayah]
    val opening = question.kind == HifzQuestionKind.CONTINUE || question.kind == HifzQuestionKind.COMPLETE
    when {
        question.kind == HifzQuestionKind.FIRST -> {
            Unit
        }

        // The answer begins with these words, so the whole of it takes their place.
        opening && revealed -> {
            Unit
        }

        opening -> {
            // Many ayahs begin alike, and the reader should not have to guess which is meant.
            Quiet(stringResource(Res.string.hifz_place, surahName(row.key.surah), row.page.toArabicIndicDigits()))
            QuranCard(row.text.openingWords(question.kind))
        }

        else -> {
            QuranCard(row.text)
        }
    }
    if (!revealed) {
        Quiet(stringResource(Res.string.hifz_question_hint))
        return
    }
    Column(Modifier.fadesIn(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (index in question.first..question.last) {
            val answer = rows[index]
            Quiet(recitationPlace(answer.key))
            QuranCard(answer.text)
        }
    }
}

/** [row] with where it is, as the question is where else; then every other place, under the text they share. */
@Composable
internal fun RepeatedAnswer(
    row: SearchableAyah,
    repeats: List<SearchableAyah>,
    revealed: Boolean,
) {
    Quiet(recitationPlace(row.key))
    QuranCard(row.text)
    if (!revealed) {
        Quiet(stringResource(Res.string.hifz_question_hint))
        return
    }
    Column(Modifier.fadesIn(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Quiet(repeats.map { recitationPlace(it.key) }.joinToString("، "))
        QuranCard(repeats.first().text)
    }
}

/**
 * Never enough words to give the answer away, and always the Quran's own. Two at least where the ayah has them:
 * «فَإِذَا» alone begins too many ayahs to be a question.
 */
private fun String.openingWords(kind: HifzQuestionKind): String {
    val words = withoutQuranMarks().split(' ')
    val shown = minOf(if (kind == HifzQuestionKind.COMPLETE) COMPLETE_CUE else CUE_WORDS, (words.size + 1) / 2)
    return words.take(shown).joinToString(" ")
}

@Composable
internal fun OrderAnswer(
    question: HifzQuestion,
    rows: List<SearchableAyah>,
    chosen: Boolean?,
    choose: (Boolean) -> Unit,
) {
    var picked by rememberSaveable { mutableStateOf("") }
    val order = picked.split(',').mapNotNull { it.toIntOrNull() }
    // Once it is answered the ayahs stand in their right order.
    val shown = if (chosen == null) question.options else question.options.sorted()
    for (index in shown) {
        val place = (if (chosen == null) order.indexOf(index) else shown.indexOf(index)).takeIf { it >= 0 }
        QuranCard(
            rows[index].text,
            badge = place?.plus(1)?.toArabicIndicDigits(),
            onClick =
                {
                    val next = order + index
                    picked = next.joinToString(",")
                    if (next.size == question.options.size) choose(next == next.sorted())
                }.takeIf { chosen == null && index !in order },
        )
    }
    if (chosen == null && order.isNotEmpty()) {
        TextButton(onClick = { picked = "" }) { Text(stringResource(Res.string.hifz_order_again)) }
    }
}

@Composable
internal fun PlaceAnswer(
    question: HifzQuestion,
    row: SearchableAyah,
    chosen: Boolean?,
    choose: (Boolean) -> Unit,
) {
    QuranCard(row.text)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        question.options.forEachIndexed { index, surah ->
            val right = chosen != null && surah == row.key.surah
            HifzRow(
                surahName(surah),
                null,
                onClick = { choose(surah == row.key.surah) }.takeIf { chosen == null },
                shape = joinedShape(index, question.options.size),
                trailing = { if (right) RightMark() },
            )
        }
    }
}

@Composable
private fun RightMark() {
    Icon(
        painterResource(Res.drawable.ic_check),
        stringResource(Res.string.hifz_right),
        tint = AyWaBayanThemeTokens.colors.tint,
    )
}

@Composable
internal fun Verdict(right: Boolean) {
    val look = (if (right) HifzStrength.STRONG else HifzStrength.FAIR).look()
    Row(
        Modifier
            .fillMaxWidth()
            .background(look.fill, RoundedCornerShape(16.dp))
            .padding(12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        look.mark?.let { Icon(painterResource(it), null, tint = look.ink) }
        Text(stringResource(if (right) Res.string.hifz_right else Res.string.hifz_wrong))
    }
}

/**
 * The text of an ayah on a card, in the mushaf's script; [badge] is its place in the order the reader gives, and with
 * [goesOn] there is more of it to recite.
 */
@Composable
internal fun QuranCard(
    text: String,
    badge: String? = null,
    goesOn: Boolean = false,
    color: Color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
    onClick: (() -> Unit)? = null,
) {
    HifzCard(onClick = onClick, color = color) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                val scheme = MaterialTheme.colorScheme
                NumberBadge(badge, scheme.primary, scheme.onPrimary)
            }
            Text(
                buildAnnotatedString {
                    append(text.withoutQuranMarks())
                    // The mushaf's font has no ellipsis.
                    if (goesOn) withStyle(SpanStyle(fontFamily = FontFamily.Default)) { append("\u00A0…") }
                },
                Modifier.weight(1f),
                fontFamily = rememberQuranFont(),
                fontSize = 24.sp,
                lineHeight = 48.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val CUE_WORDS = 5
private const val COMPLETE_CUE = 3
