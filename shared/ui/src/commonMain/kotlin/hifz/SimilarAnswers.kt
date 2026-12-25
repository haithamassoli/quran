package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.ayahIndex
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.search.SimilarExcerpt
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.core.search.ayahsWith
import com.haithamassoli.aywabayan.core.search.comparePassages
import com.haithamassoli.aywabayan.core.search.cue
import com.haithamassoli.aywabayan.core.search.excerpts
import com.haithamassoli.aywabayan.core.search.readsLike
import com.haithamassoli.aywabayan.core.search.repeatsOf
import com.haithamassoli.aywabayan.ui.designsystem.fadesIn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.ExcerptedCard
import com.haithamassoli.aywabayan.ui.reader.VerseCard
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_first
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_next
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_same
import com.haithamassoli.aywabayan.ui.resources.hifz_ask_similar_same_all
import com.haithamassoli.aywabayan.ui.resources.hifz_similar_hint
import com.haithamassoli.aywabayan.ui.similar.ExcerptRow
import com.haithamassoli.aywabayan.ui.similar.SimilarRule
import com.haithamassoli.aywabayan.ui.similar.SimilarSource
import org.jetbrains.compose.resources.stringResource

/**
 * Two real ayahs that resemble each other: the words the scholars set side by side, or the whole of both where they say
 * nothing of the two. What differs between them, and how to tell them apart, shows only after the choice.
 */
@Composable
internal fun SimilarAnswer(
    question: HifzQuestion,
    rows: List<SearchableAyah>,
    similar: SimilarTable?,
    before: SearchableAyah?,
    chosen: Boolean?,
    choose: (Boolean) -> Unit,
) {
    val row = rows[question.ayah]
    val other = rows[question.first]
    val answer = if (row.key.surah == other.key.surah) minOf(row.key, other.key) else other.key
    val pair = listOf(row, other).sortedBy { it.text.hashCode() }
    val card = remember(row, other, similar) { similar?.placesOf(asked = other, twin = row) }
    when {
        chosen == null -> {
            if (before != null) {
                Quiet(recitationPlace(before.key))
                // On the ground of the page: beside the choices, a card would read as one more of them.
                QuranCard(before.text, color = AyWaBayanThemeTokens.colors.groupedBackground)
            }
            for (option in pair) {
                val excerpt = card?.excerpts?.first { it.place.ayah == option.key }
                QuranCard(excerpt?.plain() ?: option.text, onClick = { choose(option.key == answer) })
            }
        }

        card != null -> {
            ToldApart(card)
        }

        else -> {
            val diff = remember(row, other) { comparePassages(row.text, other.text) }
            Column(Modifier.fadesIn(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VerseCard(row, diff.first, testing = false)
                VerseCard(other, diff.second, testing = false)
            }
        }
    }
}

/** The places of [card] with what tells them apart, and how the scholars do. */
@Composable
private fun ToldApart(card: ExcerptedCard) =
    Column(Modifier.fadesIn(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (excerpt in card.excerpts) AnswerCard { ExcerptRow(excerpt) }
        card.card.notes
            .firstOrNull { it.rule.isNotEmpty() }
            ?.let { AnswerCard { SimilarRule(it.rule) } }
        SimilarSource(Modifier.padding(horizontal = 16.dp))
    }

/** What a question without a cue asks of [asked] beside [twin]; [repeats] and [after] as the page has them. */
@Composable
internal fun similarInstruction(
    asked: AyahKey,
    twin: AyahKey,
    repeats: Int,
    after: Boolean,
): String =
    when {
        repeats > 1 -> stringResource(Res.string.hifz_ask_similar_same_all)
        repeats == 1 -> stringResource(Res.string.hifz_ask_similar_same)
        after -> stringResource(Res.string.hifz_ask_similar_next)
        asked.surah == twin.surah -> stringResource(Res.string.hifz_ask_similar_first)
        else -> stringResource(Res.string.hifz_ask_similar, surahName(asked.surah))
    }

/** How two similar ayahs begin alike, for the reader to go on as in one of them: what a recitation asks of them. */
internal class CueRows(
    val text: String,
    val surah: Int,
    /** The ayah before the one asked for, where the name of its surah would not say which is meant. */
    val before: SearchableAyah?,
)

/**
 * The ayah before the one to choose, for a question that names its surah when the words of the other are there too:
 * either would be right without it. `null` where the name is enough.
 */
internal fun HifzQuestion.before(
    rows: List<SearchableAyah>,
    similar: SimilarTable?,
): SearchableAyah? {
    val (asked, twin) = rows[first] to rows[ayah]
    if (kind != HifzQuestionKind.SIMILAR || asked.key.surah == twin.key.surah || asked.key.ayah == 1) return null
    val excerpt = similar?.placesOf(asked, twin)?.excerpts?.first { it.place.ayah == twin.key }
    val words = excerpt?.words?.joinToString(" ") { it.text } ?: twin.text
    val there = ayahsWith(words, asked.key.surah) { rows[ayahIndex(it.surah, it.ayah)].text }
    return if (there.isEmpty()) null else rows[first - 1]
}

/**
 * The other places of an ayah the Quran repeats: two that read the same cannot be told apart by looking, and any of
 * the others is a right answer. Empty for a question of two that differ.
 */
internal fun HifzQuestion.repeats(rows: List<SearchableAyah>): List<SearchableAyah> =
    if (kind == HifzQuestionKind.SIMILAR && readsLike(rows[ayah].text, rows[first].text)) {
        repeatsOf(ayah, rows.map { it.text }).map(rows::get)
    } else {
        emptyList()
    }

/** `null` where there is no going on from what they share, and one of them can only be chosen. */
internal fun HifzQuestion.cue(
    rows: List<SearchableAyah>,
    similar: SimilarTable,
): CueRows? {
    if (kind != HifzQuestionKind.SIMILAR) return null
    val (asked, twin) = rows[first] to rows[ayah]
    val row = { key: AyahKey -> rows[ayahIndex(key.surah, key.ayah)] }
    val text = { key: AyahKey -> row(key).text }
    return similar.pair(asked.key, twin.key, text)?.cue(asked.key, text)?.let { cue ->
        CueRows(cue.text, asked.key.surah, cue.before?.let(row))
    }
}

@Composable
internal fun CueAnswer(
    cue: CueRows,
    question: HifzQuestion,
    rows: List<SearchableAyah>,
    similar: SimilarTable?,
    revealed: Boolean,
) {
    if (revealed) {
        remember(question, rows, similar) {
            similar?.placesOf(rows[question.first], rows[question.ayah], first = rows[question.first])
        }?.let { ToldApart(it) }
        return
    }
    if (cue.before != null) QuranCard(cue.before.text)
    QuranCard(cue.text, goesOn = true)
    Quiet(stringResource(Res.string.hifz_similar_hint))
}

/** As wide as the choices it takes the place of. */
@Composable
private fun AnswerCard(content: @Composable () -> Unit) =
    Surface(
        shape = MaterialTheme.shapes.large,
        color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )

/**
 * The two places as the table has them, or `null` when it has no card of both, or one whose words read the same: there
 * would be nothing to choose between.
 */
private fun SimilarTable.placesOf(
    asked: SearchableAyah,
    twin: SearchableAyah,
    first: SearchableAyah = twin,
): ExcerptedCard? {
    val text = { key: AyahKey -> listOf(asked, twin).first { it.key == key }.text }
    // The card the question was made from: the first that sets the ayah it asks for apart.
    val card = pair(asked.key, twin.key, text) ?: return null
    val excerpts = card.excerpts(first.key, text)
    return ExcerptedCard(card, excerpts).takeUnless { readsLike(excerpts.first().plain(), excerpts.last().plain()) }
}

private fun SimilarExcerpt.plain(): String {
    val shown = words.joinToString(" ") { it.text }
    return (if (cutBefore) "… " else "") + shown + if (cutAfter) " …" else ""
}
