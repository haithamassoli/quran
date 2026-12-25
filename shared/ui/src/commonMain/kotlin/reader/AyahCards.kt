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
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.similar_empty
import com.haithamassoli.aywabayan.ui.resources.similar_suggested
import com.haithamassoli.aywabayan.ui.similar.SimilarCardView
import com.haithamassoli.aywabayan.ui.similar.SimilarSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val cards by produceState<List<ExcerptedCard>?>(null, ayah, data) {
        value = withContext(Dispatchers.Default) { data.cards(ayah, asked) }
    }
    val shown = cards ?: return
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(shown) { card ->
            SimilarCardView(card, ayah, { other ->
                val pairs = data.pairs(card.card, ayah)
                open(OpenPairs(pairs, pairs.indexOfFirst { it.second.key == other }))
            })
        }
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

/** The reader should know what no scholar has looked at. */
@Composable
internal fun SuggestedHeading() {
    Text(
        stringResource(Res.string.similar_suggested),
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
