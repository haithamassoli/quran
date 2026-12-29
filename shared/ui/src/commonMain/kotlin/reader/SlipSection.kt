package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.SimilarSlip
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.joinedShape
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.similar_slip_move
import com.haithamassoli.aywabayan.ui.resources.similar_slip_word
import com.haithamassoli.aywabayan.ui.resources.similar_slip_word_many
import com.haithamassoli.aywabayan.ui.resources.similar_slips
import com.haithamassoli.aywabayan.ui.resources.similar_slips_back
import com.haithamassoli.aywabayan.ui.resources.similar_title
import com.haithamassoli.aywabayan.ui.similar.SimilarTables
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The slips of the take under review; `null` until the table is read, and none when it cannot be. */
@Composable
internal fun rememberSlips(review: TakeReview): List<SimilarSlip>? {
    val tables = koinInject<SimilarTables>()
    val slips by produceState<List<SimilarSlip>?>(null, review, review.dismissed) {
        value = tables.load()?.let { withContext(Dispatchers.Default) { review.slips(it) } }.orEmpty()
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
        Column(Modifier.padding(top = SectionGap, bottom = 6.dp)) {
            ReviewHeading(stringResource(Res.string.similar_slips))
            if (back) Quiet(stringResource(Res.string.similar_slips_back))
        }
    }
    itemsIndexed(slips) { index, slip -> SlipCard(slip, joinedShape(index, slips.size)) { open(slip) } }
}

@Composable
private fun SlipCard(
    slip: SimilarSlip,
    shape: Shape,
    onClick: () -> Unit,
) {
    val opens = stringResource(Res.string.similar_title)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.clickable(onClickLabel = opens, onClick = onClick).padding(16.dp),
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
