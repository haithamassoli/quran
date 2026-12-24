package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.reader.TakeReview
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_take_add
import com.haithamassoli.aywabayan.ui.resources.hifz_take_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_take_new
import com.haithamassoli.aywabayan.ui.resources.hifz_take_title
import org.jetbrains.compose.resources.stringResource

/**
 * What a take says of the memorization, in its review: a grade for each part it covered, already recorded, which the
 * reader can change. What is not in the record waits for their word.
 */
@Composable
internal fun TakeGrades(review: TakeReview) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (result in review.results) {
            val place = placeOf(result.part.item).string()
            HifzCard {
                Text(stringResource(Res.string.hifz_take_title, place), style = MaterialTheme.typography.titleSmall)
                if (result.counts) {
                    ConnectedChoices(
                        Grades.map { stringResource(it.label) },
                        Grades.indexOf(result.recitation.grade),
                        { review.grade(result.part, Grades[it]) },
                    )
                    Quiet(stringResource(Res.string.hifz_take_hint))
                } else {
                    Quiet(stringResource(Res.string.hifz_take_new))
                    TextButton(onClick = { review.add(result.part) }) {
                        Text(stringResource(Res.string.hifz_take_add))
                    }
                }
            }
        }
    }
}
