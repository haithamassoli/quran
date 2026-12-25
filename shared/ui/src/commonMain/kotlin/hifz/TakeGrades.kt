package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.ButtonLabel
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.largeText
import com.haithamassoli.aywabayan.ui.designsystem.components.tonalColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reader.ReviewHeading
import com.haithamassoli.aywabayan.ui.reader.TakeReview
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_take_add
import com.haithamassoli.aywabayan.ui.resources.hifz_take_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_take_new
import com.haithamassoli.aywabayan.ui.resources.hifz_take_title
import com.haithamassoli.aywabayan.ui.resources.ic_add
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What a take says of the memorization, in its review: a grade for each part it covered, already recorded, which the
 * reader can change. What is not in the record waits for their word.
 */
@Composable
internal fun TakeGrades(
    review: TakeReview,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReviewHeading(stringResource(Res.string.hifz_take_title))
        for (result in review.results) {
            val place = placeOf(result.part.item).string()
            HifzCard {
                if (result.counts) {
                    Text(place, style = MaterialTheme.typography.titleSmall)
                    ConnectedChoices(
                        Grades.map { stringResource(it.label) },
                        Grades.indexOf(result.recitation.grade),
                        { review.grade(result.part, Grades[it]) },
                    )
                    Hint(Res.string.hifz_take_hint)
                } else {
                    NewPart(place) { review.add(result.part) }
                }
            }
        }
    }
}

/** The question and its answer on one line; the answer goes under it where the text is too large for both. */
@Composable
private fun NewPart(
    place: String,
    add: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column(if (largeText) Modifier.fillMaxWidth() else Modifier.weight(1f)) {
            Text(place, style = MaterialTheme.typography.titleSmall)
            Hint(Res.string.hifz_take_new)
        }
        FilledTonalButton(onClick = add, shapes = ButtonDefaults.shapes(), colors = tonalColors()) {
            ButtonLabel(Res.drawable.ic_add, stringResource(Res.string.hifz_take_add))
        }
    }
}

/** At the edge of the title over it, where [Quiet] stands a little inside. */
@Composable
private fun Hint(text: StringResource) {
    Text(
        stringResource(text),
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.bodyMedium,
    )
}
