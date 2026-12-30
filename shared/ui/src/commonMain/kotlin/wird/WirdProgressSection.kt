package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdProgress
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdSpan
import com.haithamassoli.aywabayan.core.wird.today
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
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.progress_no_day
import com.haithamassoli.aywabayan.ui.resources.progress_nothing
import com.haithamassoli.aywabayan.ui.resources.progress_pages
import com.haithamassoli.aywabayan.ui.resources.progress_time
import com.haithamassoli.aywabayan.ui.resources.wird_all
import com.haithamassoli.aywabayan.ui.resources.wird_commitment
import com.haithamassoli.aywabayan.ui.resources.wird_commitment_days
import com.haithamassoli.aywabayan.ui.resources.wird_earlier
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
 * «تقدّمي»: all the wirds together or one of them, over a week, a month or a year, and the khatma as a whole. In one
 * column the chart is between what is chosen and the figures; where the window is wide it is the [second] part, beside
 * them, with the height to itself: a phone on its side shows a whole week or month of it.
 */
@Composable
internal fun ColumnScope.WirdProgressSection(
    now: WirdShown,
    look: WirdLook,
    change: (WirdLook) -> Unit,
    second: Boolean,
    open: (WirdSheet) -> Unit,
) {
    // One that was given up still has its past.
    val wirds = remember(now) { now.record.known() }
    // Of a single wird, all of them together would say less than it does alone.
    val one = look.one?.takeIf { it in wirds } ?: wirds.singleOrNull()
    val wide = LocalWindowShape.current.wide
    if (!second) {
        if (wirds.size > 1) WirdChips(wirds, one) { change(look.copy(one = it)) }
        ConnectedChoices(
            listOf(
                stringResource(Res.string.wird_week),
                stringResource(Res.string.wird_month),
                stringResource(Res.string.wird_year),
            ),
            look.span.ordinal,
            { change(look.copy(span = WirdSpan.entries[it], ago = 0, day = null)) },
        )
    }
    if (one == null) {
        AllWirds(now, look, change, second, open)
        return
    }
    val (_, span, ago) = look
    val progress =
        remember(now, one, span, ago) { wirdProgress(now.record, one.kind, span, ago, now.today, one.surah) }
    if (!second) {
        PeriodBar(progress.first, progress.last, progress.earlier, look, now.today, change)
    }
    if (second == wide) Chart(progress, look, now.today) { open(WirdSheet.Day(it)) }
    if (!second) {
        Figures(progress.figures)
        Compared(progress)
        KhatmaCard(now)
    }
}

/** «كل الأوراد» and each of them, on one line however many they are: the chart under them is what is looked at. */
@Composable
private fun WirdChips(
    wirds: List<WirdOne>,
    chosen: WirdOne?,
    choose: (WirdOne?) -> Unit,
) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (each in listOf(null) + wirds) {
            val selected = each == chosen
            val place = remember { BringIntoViewRequester() }
            // It can be chosen in the table under it, while its chip is out of sight.
            LaunchedEffect(selected) { if (selected && each != null) place.bringIntoView() }
            Box(Modifier.bringIntoViewRequester(place)) {
                ChoiceChip(each?.name() ?: stringResource(Res.string.wird_all), selected) { choose(each) }
            }
        }
    }
}

@Composable
private fun Chart(
    progress: WirdProgress,
    look: WirdLook,
    today: Int,
    openDay: (Int) -> Unit,
) {
    RoundCard(Modifier.fadesInOn(look.span to look.ago)) {
        when (look.span) {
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
internal fun PeriodBar(
    first: Int,
    last: Int,
    earlier: Boolean,
    look: WirdLook,
    today: Int,
    change: (WirdLook) -> Unit,
) {
    val ago = look.ago
    val move: (Int) -> Unit = { change(look.copy(ago = it, day = null)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepArrow(Res.string.wird_earlier, earlier, back = true) { move(ago + 1) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            val (title, line) = periodText(first, last, look, today)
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
    first: Int,
    last: Int,
    look: WirdLook,
    today: Int,
): Pair<String, String?> {
    val date = LocalDate.fromEpochDays(first)
    val year = date.year.toArabicIndicDigits()
    return when (look.span) {
        WirdSpan.WEEK -> {
            val range =
                stringResource(Res.string.wird_range, dateText(first, today), dateText(last, today))
            when (look.ago) {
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

/** What was read over a period, and on how many of the days that asked for it. */
internal class WirdFigures(
    val done: Int,
    val asked: Int,
    val commitment: Int?,
    val minutes: Int,
    val read: Int,
    /** Minutes with the tafsir alone, of which no pages are counted. */
    val tafsir: Boolean = false,
)

private val WirdProgress.figures: WirdFigures
    get() = WirdFigures(done, asked, commitment, minutes, read, kind == WirdKind.TAFSIR)

/** How faithful the reader was, and how much they read. */
@Composable
internal fun Figures(figures: WirdFigures) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (figures.asked > 0) {
            val percent = figures.commitment
            val days =
                stringResource(
                    Res.string.wird_progress_of,
                    figures.done.toArabicIndicDigits(),
                    figures.asked.toArabicIndicDigits(),
                )
            // A percentage of three days says more than they do, so few days are only counted.
            if (figures.done == 0) {
                Figure(stringResource(Res.string.progress_no_day), stringResource(Res.string.wird_commitment))
            } else if (percent == null) {
                Figure(days, stringResource(Res.string.wird_commitment))
            } else {
                Figure(
                    stringResource(Res.string.wird_percent, percent.toArabicIndicDigits()),
                    stringResource(
                        Res.string.wird_commitment_days,
                        counted(figures.done, DayFormsSubject),
                        figures.asked.toArabicIndicDigits(),
                    ),
                )
            }
        }
        Figure(
            when {
                figures.minutes > 0 -> timeText(figures.minutes)

                // Pages turned in less than a minute are told alone. They are of the mushaf, not of a tafsir.
                figures.read > 0 && !figures.tafsir -> counted(figures.read, PageForms)

                else -> stringResource(Res.string.progress_nothing)
            },
            when {
                figures.tafsir -> stringResource(Res.string.wird_time_tafsir)
                figures.read == 0 -> stringResource(Res.string.progress_time)
                figures.minutes == 0 -> stringResource(Res.string.progress_pages)
                else -> stringResource(Res.string.wird_pages_read, counted(figures.read, formsAfter(pages = true)))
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

private const val HALF_TURN = 180f
