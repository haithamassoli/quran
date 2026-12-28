package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.Choice
import com.haithamassoli.aywabayan.ui.designsystem.components.NumberRangeFields
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.listen_choose
import com.haithamassoli.aywabayan.ui.resources.listen_from
import com.haithamassoli.aywabayan.ui.resources.listen_range
import com.haithamassoli.aywabayan.ui.resources.listen_to
import com.haithamassoli.aywabayan.ui.resources.recite_surah
import org.jetbrains.compose.resources.stringResource

/**
 * The passage of «استمع وردّد» by its surah and its ayahs: for one the page does not print, or that runs over more pages
 * than the handles reach.
 */
@Composable
internal fun ListenPassageSheet(
    passage: Passage,
    close: () -> Unit,
    choose: (Passage) -> Unit,
) {
    var chosen by rememberSaveable { mutableIntStateOf(passage.surah) }
    val surah = Surahs.all[chosen - 1]
    // Another surah has other ayahs: it begins with its first few.
    val start = if (chosen == passage.surah) passage else Passage(chosen, 1, minOf(surah.ayahCount, FIRST_LESSON))
    val first = key(chosen) { rememberTextFieldState(start.from.toArabicIndicDigits()) }
    val last = key(chosen) { rememberTextFieldState(start.to.toArabicIndicDigits()) }
    val from = practiceNumber(first.text, surah.ayahCount) ?: 0
    val to = practiceNumber(last.text, surah.ayahCount) ?: 0
    val valid = from > 0 && to >= from
    PracticeSheet(Res.string.listen_choose, close, toBottomEdge = true) {
        // In a low window, over the keyboard or in large text the button would otherwise be out of reach.
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(practiceSheetFoot()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Choice(surah, Surahs.all, { stringResource(Res.string.recite_surah, it.nameArabic) }) { chosen = it.number }
            NumberRangeFields(first, Res.string.listen_from, last, Res.string.listen_to)
            if (!valid) {
                Text(
                    stringResource(Res.string.listen_range, surah.ayahCount.toArabicIndicDigits()),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = { choose(Passage(chosen, from, to)) },
                shapes = ButtonDefaults.shapes(),
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(Res.string.listen_choose)) }
        }
    }
}

private const val FIRST_LESSON = 5
