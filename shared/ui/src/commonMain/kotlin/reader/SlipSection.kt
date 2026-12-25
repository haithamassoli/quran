package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.SimilarSlip
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.similar_slip_move
import com.haithamassoli.aywabayan.ui.resources.similar_slip_word
import com.haithamassoli.aywabayan.ui.resources.similar_slip_word_many
import com.haithamassoli.aywabayan.ui.resources.similar_slips
import com.haithamassoli.aywabayan.ui.resources.similar_slips_back
import com.haithamassoli.aywabayan.ui.resources.similar_title
import com.haithamassoli.aywabayan.ui.similar.rememberSimilarTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** The slips of the take under review; empty until the table is read, and for good when it cannot be. */
@Composable
internal fun rememberSlips(review: TakeReview): List<SimilarSlip> {
    val table = rememberSimilarTable()
    val slips by produceState(emptyList(), review, table, review.dismissed) {
        value = table?.let { withContext(Dispatchers.Default) { review.slips(it) } }.orEmpty()
    }
    return slips
}

/** «المتشابهات في تلاوتك»: each place the reader left for one like it, or missed a word that tells it apart, and how the scholars tell the two apart. [back] when «حفظي» will ask about them. */
internal fun LazyListScope.slipSection(
    slips: List<SimilarSlip>,
    back: Boolean,
    open: (SimilarSlip) -> Unit,
) {
    if (slips.isEmpty()) return
    item {
        Text(
            stringResource(Res.string.similar_slips),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium.asHeading(),
        )
        if (back) {
            Text(
                stringResource(Res.string.similar_slips_back),
                color = AyWaBayanThemeTokens.colors.secondaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    items(slips) { slip -> SlipCard(slip) { open(slip) } }
}

@Composable
private fun SlipCard(
    slip: SimilarSlip,
    onClick: () -> Unit,
) {
    val opens = stringResource(Res.string.similar_title)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.clickable(onClickLabel = opens, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(slip.text(), style = MaterialTheme.typography.titleSmall)
            slip.card.notes.firstOrNull { it.rule.isNotEmpty() }?.let {
                Text(
                    it.rule,
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun SimilarSlip.text(): String {
    val left = recitationPlace(from)
    val moved = to
    if (moved != null) return stringResource(Res.string.similar_slip_move, left, recitationPlace(moved))
    val other =
        card.places
            .map { it.ayah }
            .filter { it != from }
            .singleOrNull()
    return if (other == null) {
        stringResource(Res.string.similar_slip_word_many, left)
    } else {
        stringResource(Res.string.similar_slip_word, left, recitationPlace(other))
    }
}
