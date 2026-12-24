package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzAdvice
import com.haithamassoli.aywabayan.core.hifz.HifzAdviceKind
import com.haithamassoli.aywabayan.core.hifz.HifzPath
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.MushafUnits
import com.haithamassoli.aywabayan.core.hifz.halved
import com.haithamassoli.aywabayan.core.hifz.mushaf
import com.haithamassoli.aywabayan.core.hifz.state
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.HifzTestRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_advice_ask
import com.haithamassoli.aywabayan.ui.resources.hifz_advice_half
import com.haithamassoli.aywabayan.ui.resources.hifz_advice_recent
import com.haithamassoli.aywabayan.ui.resources.hifz_advice_round
import com.haithamassoli.aywabayan.ui.resources.hifz_advice_same
import com.haithamassoli.aywabayan.ui.resources.hifz_advice_stop
import com.haithamassoli.aywabayan.ui.resources.hifz_advice_weak
import com.haithamassoli.aywabayan.ui.resources.hifz_check_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_check_start
import com.haithamassoli.aywabayan.ui.resources.hifz_check_title
import com.haithamassoli.aywabayan.ui.resources.hifz_dismiss
import com.haithamassoli.aywabayan.ui.resources.hifz_juz
import com.haithamassoli.aywabayan.ui.resources.hifz_juz_test
import com.haithamassoli.aywabayan.ui.resources.hifz_juz_test_start
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** At most one at a time: two pieces of advice under a portion are noise. */
@Composable
internal fun Suggestions(
    now: HifzNow,
    changes: HifzChanges,
    doors: HifzDoors,
) {
    val view = now.view
    // For this visit only: a reader who puts it off is asked again another day, not on every tab.
    var later by rememberSaveable { mutableStateOf(false) }
    val juz = view.juzToTest
    val advice = view.advice
    val unsure = remember(now) { now.record.untestedJuzs() }
    when {
        // A reader who was away is welcomed back with a suggestion of its own.
        view.today.paused || (view.away != null && view.today.done == 0) -> {
            Unit
        }

        advice != null -> {
            Advice(advice, now, changes)
        }

        later -> {
            Unit
        }

        unsure.isNotEmpty() && now.record.plan.path in setOf(HifzPath.CONTINUE, HifzPath.RESTORE) -> {
            Suggestion(Res.string.hifz_check_title, stringResource(Res.string.hifz_check_hint)) {
                val first = stringResource(Res.string.hifz_juz, unsure.first().toArabicIndicDigits())
                TextButton(onClick = { doors.open(HifzTestRoute(placementOf(unsure.first()))) }) {
                    Text(stringResource(Res.string.hifz_check_start, first))
                }
                TextButton(onClick = { later = true }) { Text(stringResource(Res.string.hifz_dismiss)) }
            }
        }

        juz != null -> {
            val name = stringResource(Res.string.hifz_juz, juz.toArabicIndicDigits())
            Suggestion(null, stringResource(Res.string.hifz_juz_test, name)) {
                TextButton(onClick = { doors.open(HifzTestRoute(juzTestOf(juz))) }) {
                    Text(stringResource(Res.string.hifz_juz_test_start))
                }
                TextButton(onClick = { later = true }) { Text(stringResource(Res.string.hifz_dismiss)) }
            }
        }
    }
}

/** Three ways on, the last of them to change nothing. The app advises; the reader decides. */
@Composable
private fun Advice(
    advice: HifzAdvice,
    now: HifzNow,
    changes: HifzChanges,
) {
    val why =
        when (advice.kind) {
            HifzAdviceKind.ROUND -> {
                stringResource(
                    Res.string.hifz_advice_round,
                    counted(advice.minutes, MinuteFormsAfter),
                )
            }

            HifzAdviceKind.WEAK -> {
                stringResource(Res.string.hifz_advice_weak)
            }

            HifzAdviceKind.RECENT -> {
                stringResource(Res.string.hifz_advice_recent)
            }
        }
    Suggestion(Res.string.hifz_advice_ask, why) {
        TextButton(onClick = { changes.changePlan { it.copy(newFrom = now.today + DAYS_OFF) } }) {
            Text(stringResource(Res.string.hifz_advice_stop))
        }
        // Half of three lines is no lesson: then stopping it is the lighter choice.
        if (now.record.plan.halved != null) {
            TextButton(onClick = { changes.changePlan { it.halved ?: it } }) {
                Text(stringResource(Res.string.hifz_advice_half))
            }
        }
        TextButton(onClick = { changes.changePlan { it.copy(adviceFrom = now.today + DAYS_SILENT) } }) {
            Text(stringResource(Res.string.hifz_advice_same))
        }
    }
}

@Composable
internal fun Suggestion(
    title: StringResource?,
    line: String,
    actions: @Composable () -> Unit,
) {
    HifzCard {
        if (title != null) Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Text(
            line,
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) { actions() }
    }
}

/** The ajza' of which something was said to be known and never recited here. */
internal fun HifzRecord.untestedJuzs(): List<Int> {
    val pages = units.filter { it.state.strength == HifzStrength.UNTESTED }.mapTo(mutableSetOf()) { it.mushaf.page }
    return (1..MushafUnits.JUZS).filter { juz -> MushafUnits.pagesOfJuz(juz).any { it in pages } }
}

private const val DAYS_OFF = 7
private const val DAYS_SILENT = 14
