package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.MemorizedAyahs
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.similar_elsewhere
import com.haithamassoli.aywabayan.ui.resources.similar_empty
import com.haithamassoli.aywabayan.ui.resources.similar_mine
import com.haithamassoli.aywabayan.ui.resources.similar_suggested
import com.haithamassoli.aywabayan.ui.similar.FoldRow
import com.haithamassoli.aywabayan.ui.similar.SimilarCardView
import com.haithamassoli.aywabayan.ui.similar.SimilarSource
import com.haithamassoli.aywabayan.ui.similar.rememberMemorized
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What the table has on [ayah], then what its wording suggests besides. */
@Composable
internal fun AyahCards(
    ayah: AyahKey,
    data: PageComparisons,
    asked: ComparisonRequest,
    modifier: Modifier = Modifier,
    open: (OpenPairs) -> Unit,
) {
    val group = data.groups[ayah]
    if (group == null) {
        Text(stringResource(Res.string.similar_empty), modifier.padding(20.dp))
        return
    }
    val memorized = rememberMemorized()
    val cards by produceState<DividedCards?>(null, ayah, data, memorized) {
        if (memorized == null) return@produceState
        value = withContext(Dispatchers.Default) { data.cards(ayah, asked).divided(ayah, memorized) }
    }
    val shown = cards ?: return
    // What the reader asked to see is never behind a fold.
    var unfolded by rememberSaveable { mutableStateOf(shown.hides(ayah, asked)) }
    val card: @Composable (ExcerptedCard) -> Unit = { card ->
        SimilarCardView(card, ayah, { other ->
            val pairs = data.pairs(card.card, ayah)
            open(OpenPairs(pairs, pairs.indexOfFirst { it.second.key == other }))
        })
    }
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (shown.mine.isNotEmpty()) {
            item { CardsHeading(Res.string.similar_mine) }
            items(shown.mine) { card(it) }
            if (shown.elsewhere.isNotEmpty()) {
                item { ElsewhereRow(shown.places, unfolded) { unfolded = !unfolded } }
            }
        }
        if (shown.mine.isEmpty() || unfolded) items(shown.elsewhere) { card(it) }
        if (group.suggestions.isNotEmpty()) {
            item { SuggestedHeading() }
            item {
                GroupedCard {
                    group.suggestions.forEachIndexed { index, pair ->
                        if (index > 0) CardDivider()
                        SuggestionRow(pair.second) {
                            open(OpenPairs(group.suggestions, index, suggested = true))
                        }
                    }
                }
            }
        }
        item { SimilarSource(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) }
    }
}

/**
 * The cards of an ayah: those with a place the reader memorized beside the ayah itself, and the others. Of the places
 * of the first only the ayah and the memorized show until the reader asks for all: they stand under «في محفوظك».
 */
internal class DividedCards(
    val mine: List<ExcerptedCard>,
    val elsewhere: List<ExcerptedCard>,
    /** How many places [elsewhere] sets beside the ayah; two cards may have one of them. */
    val places: Int,
)

internal fun List<ExcerptedCard>.divided(
    ayah: AyahKey,
    memorized: MemorizedAyahs,
): DividedCards {
    val (mine, elsewhere) = partition { it.card.others(ayah, memorized::contains).isNotEmpty() }
    val others = elsewhere.flatMap { it.card.places }.map { it.ayah }.toSet() - ayah
    return DividedCards(mine.map { it.memorizedFirst(ayah, memorized) }, elsewhere, places = others.size)
}

private fun ExcerptedCard.memorizedFirst(
    ayah: AyahKey,
    memorized: MemorizedAyahs,
): ExcerptedCard {
    val (mine, others) = excerpts.partition { it.place.ayah == ayah || it.place.ayah in memorized }
    return ExcerptedCard(card, mine + others, minOf(mine.size, FIRST_PLACES))
}

/** Whether what the reader [asked] to see of [ayah] is among the folded cards alone: its card, or its word's. */
internal fun DividedCards.hides(
    ayah: AyahKey,
    asked: ComparisonRequest,
): Boolean {
    val word = asked.word?.takeIf { it.ayah == ayah }

    // Without a word the two are as far.
    fun List<ExcerptedCard>.closest() =
        word?.let { minOfOrNull { card -> card.card.distanceTo(word) } } ?: Int.MAX_VALUE
    return elsewhere.any { it.card == asked.card } || elsewhere.closest() < mine.closest()
}

/** «مواضع أخرى»: what the reader has not memorized waits behind it. */
@Composable
private fun ElsewhereRow(
    count: Int,
    open: Boolean,
    toggle: () -> Unit,
) = GroupedCard {
    FoldRow(stringResource(Res.string.similar_elsewhere, count.toArabicIndicDigits()), open, toggle)
}

/** The reader should know what no scholar has looked at. */
@Composable
internal fun SuggestedHeading() = CardsHeading(Res.string.similar_suggested)

@Composable
private fun CardsHeading(text: StringResource) {
    Text(
        stringResource(text),
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).semantics { heading() },
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun SuggestionRow(
    ayah: SearchableAyah,
    onClick: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(
            recitationPlace(ayah.key),
            color = AyWaBayanThemeTokens.colors.tint,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            ayah.text,
            fontFamily = rememberQuranFont(),
            fontSize = 21.sp,
            lineHeight = 38.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
