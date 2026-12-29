package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaView
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdProgress
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdSpan
import com.haithamassoli.aywabayan.core.wird.khatmasDone
import com.haithamassoli.aywabayan.core.wird.wirdProgress
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.MonthNames
import com.haithamassoli.aywabayan.ui.designsystem.components.ChoiceChip
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asPlain
import com.haithamassoli.aywabayan.ui.hifz.DayFormsSubject
import com.haithamassoli.aywabayan.ui.hifz.LateForms
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_begins
import com.haithamassoli.aywabayan.ui.resources.progress_no_day
import com.haithamassoli.aywabayan.ui.resources.progress_nothing
import com.haithamassoli.aywabayan.ui.resources.progress_time
import com.haithamassoli.aywabayan.ui.resources.wird_commitment
import com.haithamassoli.aywabayan.ui.resources.wird_commitment_days
import com.haithamassoli.aywabayan.ui.resources.wird_earlier
import com.haithamassoli.aywabayan.ui.resources.wird_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_early
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_expected
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_late
import com.haithamassoli.aywabayan.ui.resources.wird_khatma_left
import com.haithamassoli.aywabayan.ui.resources.wird_khatmas_done
import com.haithamassoli.aywabayan.ui.resources.wird_last_week
import com.haithamassoli.aywabayan.ui.resources.wird_later
import com.haithamassoli.aywabayan.ui.resources.wird_less_than
import com.haithamassoli.aywabayan.ui.resources.wird_month
import com.haithamassoli.aywabayan.ui.resources.wird_more_than
import com.haithamassoli.aywabayan.ui.resources.wird_pages_read
import com.haithamassoli.aywabayan.ui.resources.wird_percent
import com.haithamassoli.aywabayan.ui.resources.wird_progress_of
import com.haithamassoli.aywabayan.ui.resources.wird_range
import com.haithamassoli.aywabayan.ui.resources.wird_same_as
import com.haithamassoli.aywabayan.ui.resources.wird_share
import com.haithamassoli.aywabayan.ui.resources.wird_this_week
import com.haithamassoli.aywabayan.ui.resources.wird_time_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_week
import com.haithamassoli.aywabayan.ui.resources.wird_year
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/**
 * «تقدّمي»: one wird over a week, a month or a year, and the khatma as a whole. In one column the chart is between what
 * is chosen and the figures; where the window is wide it is the [second] part, beside them.
 */
@Composable
internal fun ColumnScope.WirdProgressSection(
    now: WirdShown,
    look: WirdLook,
    change: (WirdLook) -> Unit,
    second: Boolean,
    openDay: (Int) -> Unit,
) {
    // One that was given up still has its past.
    val wirds = remember(now) { now.record.known() }
    val one = look.one?.takeIf { it in wirds } ?: wirds.first()
    val (_, span, ago) = look
    val progress =
        remember(now, one, span, ago) { wirdProgress(now.record, one.kind, span, ago, now.today, one.surah) }
    val wide = LocalWindowShape.current.wide
    if (second) {
        if (wide) Chart(progress, look, now.today, change, openDay)
        return
    }
    if (wirds.size > 1) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (each in wirds) ChoiceChip(each.name(), each == one) { change(look.copy(one = each)) }
        }
    }
    ConnectedChoices(
        listOf(
            stringResource(Res.string.wird_week),
            stringResource(Res.string.wird_month),
            stringResource(Res.string.wird_year),
        ),
        span.ordinal,
        { change(look.copy(span = WirdSpan.entries[it], ago = 0)) },
    )
    if (!wide) Chart(progress, look, now.today, change, openDay)
    Figures(progress)
    Compared(progress)
    KhatmaCard(now)
}

@Composable
private fun ColumnScope.Chart(
    progress: WirdProgress,
    look: WirdLook,
    today: Int,
    change: (WirdLook) -> Unit,
    openDay: (Int) -> Unit,
) {
    val (_, span, ago) = look
    PeriodBar(progress, span, ago, today) { change(look.copy(ago = it)) }
    RoundCard(Modifier.fadesInOn(span to ago)) {
        when (span) {
            WirdSpan.WEEK -> WeekBars(progress, today, openDay)
            WirdSpan.MONTH -> MonthDays(progress, today, openDay)
            WirdSpan.YEAR -> YearBars(progress, today)
        }
    }
}

/** The wirds the record knows of, now or once; the reading for one that has only days. */
private fun WirdRecord.known(): List<WirdOne> =
    buildList {
        if (khatmaDays.isNotEmpty()) add(WirdOne(WirdKind.KHATMA))
        if (reading.isNotEmpty()) add(WirdOne(WirdKind.READING))
        if (tafsir.isNotEmpty()) add(WirdOne(WirdKind.TAFSIR))
        surahs.keys.sorted().mapTo(this) { WirdOne(WirdKind.SURAH, it) }
    }.ifEmpty { listOf(WirdOne(WirdKind.READING)) }

/** The period in words between the way back and the way forward. */
@Composable
private fun PeriodBar(
    progress: WirdProgress,
    span: WirdSpan,
    ago: Int,
    today: Int,
    move: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepArrow(Res.string.wird_earlier, progress.earlier, back = true) { move(ago + 1) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            val (title, line) = periodText(progress, span, ago, today)
            Text(
                title,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMediumEmphasized,
                textAlign = TextAlign.Center,
            )
            if (line != null) {
                Text(
                    line,
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        StepArrow(Res.string.wird_later, ago > 0, back = false) { move(ago - 1) }
    }
}

@Composable
private fun periodText(
    progress: WirdProgress,
    span: WirdSpan,
    ago: Int,
    today: Int,
): Pair<String, String?> {
    val date = LocalDate.fromEpochDays(progress.first)
    val year = date.year.toArabicIndicDigits()
    return when (span) {
        WirdSpan.WEEK -> {
            val range =
                stringResource(Res.string.wird_range, dateText(progress.first, today), dateText(progress.last, today))
            when (ago) {
                0 -> stringResource(Res.string.wird_this_week) to range
                1 -> stringResource(Res.string.wird_last_week) to range
                else -> range to null
            }
        }

        WirdSpan.MONTH -> {
            stringResource(MonthNames[date.month.ordinal]) to year
        }

        WirdSpan.YEAR -> {
            year to null
        }
    }
}

@Composable
private fun StepArrow(
    label: StringResource,
    enabled: Boolean,
    back: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, shapes = IconButtonDefaults.shapes()) {
        Icon(
            painterResource(Res.drawable.ic_study_chevron),
            stringResource(label),
            Modifier.mirroredInRtl().rotate(if (back) HALF_TURN else 0f),
            tint = with(AyWaBayanThemeTokens.colors) { if (enabled) tint else tertiaryText },
        )
    }
}

/** How faithful the reader was, and how much they read. */
@Composable
private fun Figures(progress: WirdProgress) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (progress.asked > 0) {
            val percent = progress.commitment
            val days =
                stringResource(
                    Res.string.wird_progress_of,
                    progress.done.toArabicIndicDigits(),
                    progress.asked.toArabicIndicDigits(),
                )
            // A percentage of three days says more than they do, so few days are only counted.
            if (progress.done == 0) {
                Figure(stringResource(Res.string.progress_no_day), stringResource(Res.string.wird_commitment))
            } else if (percent == null) {
                Figure(days, stringResource(Res.string.wird_commitment))
            } else {
                Figure(
                    stringResource(Res.string.wird_percent, percent.toArabicIndicDigits()),
                    stringResource(
                        Res.string.wird_commitment_days,
                        counted(progress.done, DayFormsSubject),
                        progress.asked.toArabicIndicDigits(),
                    ),
                )
            }
        }
        val tafsir = progress.kind == WirdKind.TAFSIR
        Figure(
            if (progress.minutes == 0) stringResource(Res.string.progress_nothing) else timeText(progress.minutes),
            when {
                tafsir -> stringResource(Res.string.wird_time_tafsir)
                progress.read == 0 -> stringResource(Res.string.progress_time)
                else -> stringResource(Res.string.wird_pages_read, counted(progress.read, formsAfter(pages = true)))
            },
        )
    }
}

/** A number in large, over what it counts. */
@Composable
internal fun RowScope.Figure(
    value: String,
    line: String,
) {
    RoundCard(Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {}) {
        Text(value, style = MaterialTheme.typography.headlineSmallEmphasized.asPlain())
        Hint(line)
    }
}

/** The same stretch of the period before, and how much of what was asked is there: 10 minutes of 15 are not nothing. */
@Composable
private fun Compared(progress: WirdProgress) {
    val before = progress.before
    val share = progress.share?.takeIf { it > 0 }
    if (before == null && share == null) return
    RoundCard {
        if (share != null) {
            Text(
                stringResource(
                    Res.string.wird_share,
                    stringResource(Res.string.wird_percent, share.toArabicIndicDigits()),
                ),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (before != null) {
            val more = progress.total - before
            val amount = counted(abs(more), formsAfter(progress.pages))
            Text(
                when {
                    more > 0 -> stringResource(Res.string.wird_more_than, amount)
                    more < 0 -> stringResource(Res.string.wird_less_than, amount)
                    else -> stringResource(Res.string.wird_same_as)
                },
                color = AyWaBayanThemeTokens.colors.secondaryText,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/** How far the khatma is, and the day it ends at the reader's pace; then those finished before it. */
@Composable
private fun KhatmaCard(now: WirdShown) {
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

private const val HALF_TURN = 180f
