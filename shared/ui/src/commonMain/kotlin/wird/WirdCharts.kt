package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdBar
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdProgress
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.MonthNames
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.WeekFromSaturday
import com.haithamassoli.aywabayan.ui.hifz.WeekdayLetters
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_legend_done
import com.haithamassoli.aywabayan.ui.resources.wird_legend_missed
import com.haithamassoli.aywabayan.ui.resources.wird_legend_part
import com.haithamassoli.aywabayan.ui.resources.wird_year_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_year_pages
import com.haithamassoli.aywabayan.ui.resources.wird_year_tafsir
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A bar for each day, over what was asked of it. A tap on one opens the day. */
@Composable
internal fun WeekBars(
    progress: WirdProgress,
    today: Int,
    openDay: (Int) -> Unit,
) {
    val most = progress.bars.maxOf { maxOf(it.value, it.target) }.coerceAtLeast(1)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (bar in progress.bars) {
            val name = stringResource(WeekdayNames[weekdayOf(bar.day)])
            val said = bar.said(progress.pages)
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = bar.day <= today) { openDay(bar.day) }
                    .clearAndSetSemantics { contentDescription = spoken(name, said) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Bar(bar.value / most.toFloat(), bar.target / most.toFloat(), 30.dp)
                BarLabel(stringResource(WeekdayLetters[weekdayOf(bar.day)]), bar.day == today)
            }
        }
    }
}

/** Twelve bars, each a month's total of one wird. */
@Composable
internal fun ColumnScope.YearBars(
    progress: WirdProgress,
    today: Int,
) {
    MonthBars(progress.bars.map { it.day to it.value }, today) { counted(it, formsOf(progress.pages)) }
    MonthsHint(
        when {
            progress.kind == WirdKind.TAFSIR -> Res.string.wird_year_tafsir
            progress.pages -> Res.string.wird_year_pages
            else -> Res.string.wird_year_minutes
        },
    )
}

/**
 * A bar for each of [months], as the first day of it and its amount, which [said] puts in words.
 *
 * @param numbered whether the amounts stand over the bars, where they are few enough of digits to.
 */
@Composable
internal fun MonthBars(
    months: List<Pair<Int, Int>>,
    today: Int,
    numbered: Boolean = false,
    said: @Composable (Int) -> String,
) {
    val most = months.maxOf { it.second }.coerceAtLeast(1)
    val now = LocalDate.fromEpochDays(today)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        months.forEachIndexed { index, (day, amount) ->
            val label = spoken(stringResource(MonthNames[index]), said(amount))
            Column(
                Modifier.weight(1f).clearAndSetSemantics { contentDescription = label },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (numbered) BarLabel(if (amount == 0) "" else amount.toArabicIndicDigits(), now = true)
                Bar(amount / most.toFloat(), 0f, 18.dp)
                val first = LocalDate.fromEpochDays(day)
                BarLabel((index + 1).toArabicIndicDigits(), first.year == now.year && first.month == now.month)
            }
        }
    }
}

@Composable
internal fun MonthsHint(text: StringResource) {
    Text(
        stringResource(text),
        Modifier.fillMaxWidth().padding(top = 8.dp),
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Bar(
    share: Float,
    asked: Float,
    width: Dp,
) {
    val scheme = MaterialTheme.colorScheme
    val height by animateFloatAsState(share, MaterialTheme.motionScheme.slowEffectsSpec())
    Box(Modifier.height(BarsHeight).widthIn(max = width).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        if (asked > 0) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(asked).background(scheme.surfaceVariant, BarShape))
        }
        if (share > 0) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(height.coerceIn(0f, 1f))
                    .heightIn(min = 6.dp)
                    .background(scheme.primary, BarShape),
            )
        }
    }
}

@Composable
private fun BarLabel(
    label: String,
    now: Boolean,
) {
    Text(
        label,
        color = with(AyWaBayanThemeTokens.colors) { if (now) text else secondaryText },
        style = MaterialTheme.typography.run { if (now) labelLargeEmphasized else labelMedium },
        maxLines = 1,
    )
}

/** «١٠ من ١٥ دقيقة», or what the day was when nothing was asked of it. */
@Composable
private fun WirdBar.said(pages: Boolean): String? =
    when {
        state == WirdState.MISSED && value == 0 -> stringResource(Res.string.wird_legend_missed)
        target > 0 -> progressText(value, target, pages)
        value > 0 -> counted(value, formsOf(pages))
        else -> state.said?.let { stringResource(it) }
    }

/** The days of a month under those of the week, each in the colour of how it went. */
@Composable
internal fun MonthDays(
    progress: WirdProgress,
    today: Int,
    openDay: (Int) -> Unit,
) {
    // Lower on a phone on its side, where five weeks would else not be seen at once.
    val low = LocalWindowShape.current.sideways
    Column(verticalArrangement = Arrangement.spacedBy(if (low) 2.dp else 6.dp)) {
        MonthGrid(progress.first, progress.bars, if (low) 2.dp else 6.dp) {
            MonthDay(it, progress, today, if (low) 36.dp else 40.dp, openDay)
        }
        Legend()
    }
}

/** The [days] of a month from its [first] on, in the columns of their weekdays from Saturday. */
@Composable
internal fun <T> MonthGrid(
    first: Int,
    days: List<T>,
    gap: Dp,
    cell: @Composable (T) -> Unit,
) {
    val cells = List(first - weekStart(first)) { null } + days
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            for (day in WeekFromSaturday) {
                Text(
                    stringResource(WeekdayLetters[day]),
                    Modifier.weight(1f),
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
        for (week in cells.chunked(DAYS_IN_WEEK)) {
            Row(Modifier.fillMaxWidth()) {
                for (at in 0 until DAYS_IN_WEEK) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        week.getOrNull(at)?.let { cell(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthDay(
    bar: WirdBar,
    progress: WirdProgress,
    today: Int,
    height: Dp,
    openDay: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = AyWaBayanThemeTokens.colors
    val (fill, ink) =
        when (bar.state) {
            WirdState.DONE -> scheme.primary to scheme.onPrimary
            WirdState.PART -> scheme.primaryContainer to scheme.onPrimaryContainer
            WirdState.MISSED -> scheme.surfaceVariant to colors.text
            else if bar.value > 0 -> scheme.primaryContainer to scheme.onPrimaryContainer
            else -> Color.Transparent to if (bar.day == today) colors.text else colors.secondaryText
        }
    val date = dateText(bar.day, today)
    val said = bar.said(progress.pages)
    Box(
        Modifier
            .size(width = 40.dp, height = height)
            .clip(RoundedCornerShape(12.dp))
            .background(fill)
            .then(
                if (bar.day == today) Modifier.border(2.dp, scheme.primary, RoundedCornerShape(12.dp)) else Modifier,
            ).clickable(enabled = bar.day <= today) { openDay(bar.day) }
            .clearAndSetSemantics { contentDescription = spoken(date, said) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            (bar.day - progress.first + 1).toArabicIndicDigits(),
            color = ink,
            style = MaterialTheme.typography.run { if (bar.day == today) labelLargeEmphasized else labelLarge },
        )
    }
}

@Composable
private fun Legend() {
    val scheme = MaterialTheme.colorScheme
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
    ) {
        for ((label, color) in listOf(
            Res.string.wird_legend_done to scheme.primary,
            Res.string.wird_legend_part to scheme.primaryContainer,
            Res.string.wird_legend_missed to scheme.surfaceVariant,
        )) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).background(color, RoundedCornerShape(5.dp)))
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private val BarsHeight = 144.dp
private val BarShape = RoundedCornerShape(10.dp)
