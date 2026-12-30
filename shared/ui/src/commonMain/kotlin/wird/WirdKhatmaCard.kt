package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaView
import com.haithamassoli.aywabayan.core.wird.khatmasDone
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.LateForms
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_begins
import com.haithamassoli.aywabayan.ui.resources.wird_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_early
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_expected
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_late
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_left
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_done
import com.haithamassoli.aywabayan.ui.resources.wird_percent
import org.jetbrains.compose.resources.stringResource

/** How far the khatma is, and the day it ends at the reader's pace; then those finished before it. */
@Composable
internal fun KhatmaCard(now: WirdShown) {
    val khatma = now.khatma
    val finished = now.record.khatmasDone
    if (khatma != null && khatma.finished == null) {
        RoundCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val none = khatma.percent == 0
                Text(
                    stringResource(if (none) Res.string.progress_khatma_begins else Res.string.wird_khatma),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                if (!none) {
                    Text(
                        stringResource(Res.string.wird_percent, khatma.percent.toArabicIndicDigits()),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { khatma.read / khatma.pages.toFloat() },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .height(10.dp)
                        .clearAndSetSemantics {},
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                drawStopIndicator = {},
            )
            Text(
                listOfNotNull(
                    stringResource(Res.string.wird_khatma_left, counted(khatma.left, PageForms)),
                    khatma.expectedText(now.today),
                ).joinToString(" "),
                color = AyWaBayanThemeTokens.colors.secondaryText,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
    if (finished > 0) {
        RoundCard {
            Text(
                stringResource(Res.string.wird_khatmas_done, counted(finished, KhatmaForms)),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** Late only ever as a date: there is nothing to make up for. */
@Composable
private fun WirdKhatmaView.expectedText(today: Int): String? {
    val day = expected ?: return null
    val on = dateText(day, today)
    val late = end?.let { day - it } ?: 0
    return when {
        late > 0 -> stringResource(Res.string.wird_khatma_late, on, counted(late, LateForms))
        late < 0 -> stringResource(Res.string.wird_khatma_early, on, counted(-late, LateForms))
        else -> stringResource(Res.string.wird_khatma_expected, on)
    }
}
