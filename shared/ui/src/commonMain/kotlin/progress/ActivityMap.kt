package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.progress.ActiveDay
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.ui.designsystem.MonthNames
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.MinuteForms
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.WeekFromSaturday
import com.haithamassoli.aywabayan.ui.hifz.WeekdayLetters
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.progress_day
import com.haithamassoli.aywabayan.ui.resources.progress_day_after
import com.haithamassoli.aywabayan.ui.resources.progress_day_and_recited
import com.haithamassoli.aywabayan.ui.resources.progress_day_before
import com.haithamassoli.aywabayan.ui.resources.progress_day_none
import com.haithamassoli.aywabayan.ui.resources.progress_day_read
import com.haithamassoli.aywabayan.ui.resources.progress_day_recited
import com.haithamassoli.aywabayan.ui.resources.progress_map
import com.haithamassoli.aywabayan.ui.resources.wird_less
import com.haithamassoli.aywabayan.ui.resources.wird_more
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/**
 * «النشاط»: the days of the last year, each in the colour of its level, and what was done on the one [chosen], an index
 * of [days]. It says what happened and nothing of a day without anything: no streak to lose.
 *
 * @param scroll 0 is at the newest week, so the map opens there and stays there when its window is resized.
 */
@Composable
internal fun ActivityMap(
    days: List<ActiveDay>,
    chosen: Int,
    scroll: ScrollState,
    choose: (Int) -> Unit,
) {
    RoundCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The days grow with the text of the system, for the letters beside them to fit their rows. Not without an
            // end: larger ones would leave a few weeks in view.
            val density = LocalDensity.current
            val scale = density.fontScale.coerceIn(1f, MOST_SCALE)
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                Weeks(days, chosen, scroll, scale, choose)
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChosenDay(days[chosen], days.last().day, Modifier.weight(1f))
                Legend()
            }
        }
    }
}

@Composable
private fun Weeks(
    days: List<ActiveDay>,
    chosen: Int,
    scroll: ScrollState,
    scale: Float,
    choose: (Int) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Content)
    val ink = AyWaBayanThemeTokens.colors.secondaryText
    val months = MonthNames.map { stringResource(it) }
    val names = remember(measurer, style, days, months) { days.monthNames(months) { measurer.measure(it, style) } }
    val density = LocalDensity.current
    val head = remember(measurer, style) { measurer.lineHeight(style) }
    val grid =
        remember(density, days.size, head) {
            with(density) {
                DayGrid(days.size, (Cell * scale).toPx(), Gap.toPx(), head + HeadGap.toPx(), Outlined.toPx())
            }
        }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val letters = WeekFromSaturday.map { stringResource(WeekdayLetters[it]) }
        val drawn = remember(measurer, style, letters) { letters.map { measurer.measure(it, style) } }
        Canvas(Modifier.size(with(density) { drawn.maxOf { it.size.width }.toDp() }, grid.heightIn(density))) {
            // Every second one: they would run into each other in rows this low.
            for (row in drawn.indices step 2) {
                val letter = drawn[row]
                val at = Offset(size.width - letter.size.width, grid.top(row) + (grid.cell - letter.size.height) / 2)
                drawText(letter, ink, at)
            }
        }
        Box(Modifier.weight(1f).horizontalScroll(scroll, reverseScrolling = true)) {
            Days(days, chosen, grid, names, ink, choose)
        }
    }
}

/** One canvas and one press for all the days: a year of them would be 371 nodes, and as many stops of a screen reader. */
@Composable
private fun Days(
    days: List<ActiveDay>,
    chosen: Int,
    grid: DayGrid,
    names: List<Pair<Int, TextLayoutResult>>,
    ink: Color,
    choose: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val levels = rememberLevelColors()
    val outline = AyWaBayanThemeTokens.colors.text
    val map = stringResource(Res.string.progress_map)
    val before = stringResource(Res.string.progress_day_before)
    val after = stringResource(Res.string.progress_day_after)
    val press by rememberUpdatedState(choose)

    fun step(
        name: String,
        to: Int,
    ) = CustomAccessibilityAction(name) {
        choose(to)
        true
    }.takeIf { to in days.indices }
    Canvas(
        Modifier
            .size(with(density) { grid.width.toDp() }, grid.heightIn(density))
            .pointerInput(grid) { detectTapGestures { press(grid.nearest(it)) } }
            .semantics {
                contentDescription = map
                customActions =
                    listOfNotNull(
                        step(before, chosen - 1),
                        step(after, chosen + 1),
                    )
            },
    ) {
        val round = CornerRadius(grid.cell * ROUNDING)
        days.forEachIndexed { index, day ->
            drawRoundRect(levels[day.level], grid.corner(index), Size(grid.cell, grid.cell), round)
        }
        drawOutline(grid, chosen, outline)
        for ((index, name) in names) {
            // One that begins in the newest week has no room to its left, and there is some at its right.
            val left = (grid.columnEnd(index) - name.size.width).coerceAtLeast(0f)
            drawText(name, ink, Offset(left, 0f))
        }
    }
}

/** Around the day and not on it, so that it is seen on every level. */
private fun DrawScope.drawOutline(
    grid: DayGrid,
    index: Int,
    color: Color,
) {
    val line = OutlineWidth.toPx()
    val out = OutlineGap.toPx() + line / 2
    val side = grid.cell + 2 * out
    drawRoundRect(
        color,
        grid.corner(index) - Offset(out, out),
        Size(side, side),
        CornerRadius(grid.cell * ROUNDING + out),
        Stroke(line),
    )
}

/** The name of each month over the week its first day is in, by the index of that day. */
private fun List<ActiveDay>.monthNames(
    months: List<String>,
    measure: (String) -> TextLayoutResult,
): List<Pair<Int, TextLayoutResult>> =
    mapIndexedNotNull { index, active ->
        val date = LocalDate.fromEpochDays(active.day)
        if (date.day == 1) index to measure(months[date.month.ordinal]) else null
    }

private fun DayGrid.heightIn(density: Density): Dp = with(density) { height.toDp() }

@Composable
private fun ChosenDay(
    day: ActiveDay,
    today: Int,
    modifier: Modifier = Modifier,
) {
    // Said when another day is chosen, as the map itself has one description for all of them.
    Column(modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        val weekday = stringResource(WeekdayNames[weekdayOf(day.day)])
        Text(
            stringResource(Res.string.progress_day, weekday, dateText(day.day, today)),
            style = MaterialTheme.typography.titleSmallEmphasized,
        )
        Hint(day.text())
    }
}

/** «١٥ دقيقة، ٥ صفحات، وسمّعت». */
@Composable
private fun ActiveDay.text(): String {
    val amounts =
        listOfNotNull(
            if (minutes > 0) counted(minutes, MinuteForms) else null,
            if (pages > 0) counted(pages, PageForms) else null,
        )
    val read =
        amounts.ifEmpty {
            // A level beyond the one of a recitation: something was read, though too little or elsewhere to be counted.
            if (level > (if (recited) 1 else 0)) listOf(stringResource(Res.string.progress_day_read)) else emptyList()
        }
    return when {
        read.isEmpty() -> {
            stringResource(if (recited) Res.string.progress_day_recited else Res.string.progress_day_none)
        }

        recited -> {
            (read + stringResource(Res.string.progress_day_and_recited)).joinToString("، ")
        }

        else -> {
            read.joinToString("، ")
        }
    }
}

@Composable
private fun Legend() {
    Row(
        Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Hint(stringResource(Res.string.wird_less), Modifier.padding(end = 2.dp))
        for (color in rememberLevelColors()) {
            Box(Modifier.size(12.dp).background(color, RoundedCornerShape(4.dp)))
        }
        Hint(stringResource(Res.string.wird_more), Modifier.padding(start = 2.dp))
    }
}

private fun TextMeasurer.lineHeight(style: TextStyle): Float = measure("س", style).size.height.toFloat()

private val Cell = 16.dp
private val Gap = 3.dp
private val HeadGap = 6.dp
private val OutlineGap = 1.dp
private val OutlineWidth = 2.dp

/** The room of the outline beside a day at the edge of the map. */
private val Outlined = OutlineGap + OutlineWidth
private const val ROUNDING = 0.3f
private const val MOST_SCALE = 1.5f
