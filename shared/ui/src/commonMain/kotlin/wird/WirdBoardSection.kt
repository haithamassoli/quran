package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.wird.WirdBoard
import com.haithamassoli.aywabayan.core.wird.WirdSpan
import com.haithamassoli.aywabayan.core.wird.WirdSquare
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.core.wird.whole
import com.haithamassoli.aywabayan.core.wird.wirdBoard
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.WeekdayLetters
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.progress_no_day
import com.haithamassoli.aywabayan.ui.resources.wird_ahead
import com.haithamassoli.aywabayan.ui.resources.wird_day_add
import com.haithamassoli.aywabayan.ui.resources.wird_dots
import com.haithamassoli.aywabayan.ui.resources.wird_none_then
import com.haithamassoli.aywabayan.ui.resources.wird_progress
import com.haithamassoli.aywabayan.ui.resources.wird_year_days
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * All the wirds over a period: in a week each on each of its days, in a month how many of them every day had, and over
 * a year the days on which all of them were done.
 */
@Composable
internal fun ColumnScope.AllWirds(
    now: WirdShown,
    look: WirdLook,
    change: (WirdLook) -> Unit,
    second: Boolean,
    open: (WirdSheet) -> Unit,
) {
    val today = now.today
    val board = remember(now, look.span, look.ago) { wirdBoard(now.record, look.span, look.ago, today) }
    // The day under the calendar is one of its own days.
    val day = (look.day ?: today).takeIf { look.span == WirdSpan.MONTH && it in board.first..board.last }
    if (!second) PeriodBar(board.first, board.last, board.earlier, look, today, change)
    if (second == LocalWindowShape.current.wide) {
        RoundCard(Modifier.fadesInOn(look.span to look.ago)) {
            when (look.span) {
                WirdSpan.WEEK -> {
                    WeekTable(board, today) { change(look.copy(one = it)) }
                }

                WirdSpan.MONTH -> {
                    MonthDots(board, today, day) { change(look.copy(day = it)) }
                }

                WirdSpan.YEAR -> {
                    val days = board.days.map { it.day to it.whole.done }
                    MonthBars(days, today, numbered = true) {
                        if (it == 0) stringResource(Res.string.progress_no_day) else counted(it, DayForms)
                    }
                    MonthsHint(Res.string.wird_year_days)
                }
            }
        }
    }
    if (second) return
    if (day != null) ChosenDay(now, day, open)
    Figures(board.run { WirdFigures(done, asked, commitment, minutes + tafsir, read) })
    KhatmaCard(now)
}

/** The wirds of the [day] that is chosen in the calendar, and the way to add what was read on it. */
@Composable
private fun ChosenDay(
    now: WirdShown,
    day: Int,
    open: (WirdSheet) -> Unit,
) {
    val agenda = remember(now, day) { now.agenda(day) }
    DayHead(agenda, now.today)
    DayRows(agenda, now.today, open)
    if (day <= now.today) {
        SecondaryButton(
            stringResource(Res.string.wird_day_add),
            { open(WirdSheet.Day(day)) },
            Modifier.fillMaxWidth(),
        )
    }
}

/** A row for each wird and a column for each day. The name of a wird leads to it alone. */
@Composable
private fun WeekTable(
    board: WirdBoard,
    today: Int,
    choose: (WirdOne) -> Unit,
) {
    if (board.lines.isEmpty()) {
        Hint(stringResource(Res.string.wird_none_then))
        return
    }
    val height = tableRowHeight(board.lines.size)
    Column {
        Row(Modifier.height(IntrinsicSize.Min).clearAndSetSemantics {}) {
            Spacer(Modifier.width(nameWidth()))
            for (day in board.first..board.last) DayTitle(day, day == today, Modifier.weight(1f))
        }
        for (line in board.lines) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val one = WirdOne(line.kind, line.surah)
            val name = one.name()
            Row(Modifier.height(IntrinsicSize.Min).heightIn(min = height)) {
                Box(
                    Modifier
                        .width(nameWidth())
                        .fillMaxHeight()
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClickLabel = stringResource(Res.string.wird_progress)) { choose(one) }
                        .padding(end = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                line.cells.forEachIndexed { at, stand ->
                    val day = board.first + at
                    val label =
                        listOfNotNull(
                            name,
                            stringResource(WeekdayNames[weekdayOf(day)]),
                            stand.saidOn(day, today) ?: stringResource(Res.string.wird_ahead).takeIf { stand.pending },
                        ).joinToString("، ")
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(todayColumn(day == today))
                            .clearAndSetSemantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) { CellMark(stand, day > today, minOf(CellSize, height - 4.dp)) }
                }
            }
        }
    }
}

@Composable
private fun DayTitle(
    day: Int,
    today: Boolean,
    modifier: Modifier = Modifier,
) {
    val type = MaterialTheme.typography
    val color = with(AyWaBayanThemeTokens.colors) { if (today) tint else secondaryText }
    val texts: @Composable () -> Unit = {
        for (text in listOf(stringResource(WeekdayLetters[weekdayOf(day)]), dayOfMonth(day))) {
            Text(
                text,
                color = color,
                style = if (today) type.labelMediumEmphasized else type.labelMedium,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
    }
    val title =
        modifier
            .fillMaxHeight()
            .background(todayColumn(today), RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
            .padding(bottom = 4.dp)
    // Beside each other on a phone on its side, where a second line would push the last wird off the screen.
    if (LocalWindowShape.current.sideways && LocalDensity.current.fontScale <= BESIDE_UP_TO) {
        Row(title, Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { texts() }
    } else {
        Column(title, horizontalAlignment = Alignment.CenterHorizontally) { texts() }
    }
}

/** Under today's cells, so that it is found without reading the dates. */
@Composable
private fun todayColumn(today: Boolean): Color =
    if (today) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = TODAY_SHADE) else Color.Transparent

/** How a wird went on one day: a check, how far it came, an outline while it is still to do, or a dash. */
@Composable
private fun CellMark(
    stand: WirdStand,
    ahead: Boolean,
    size: Dp,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    val mark =
        Modifier
            .padding(2.dp)
            .widthIn(max = size)
            .fillMaxWidth()
            .aspectRatio(1f)
    val asked = stand.state == WirdState.DUE || stand.state == WirdState.PART || stand.state == WirdState.MISSED
    when (stand.state) {
        WirdState.DONE -> {
            Box(mark.background(scheme.primary, shape), contentAlignment = Alignment.Center) {
                Icon(painterResource(Res.drawable.ic_check), null, Modifier.fillMaxSize(CHECK_SHARE), scheme.onPrimary)
            }
        }

        WirdState.OPEN if stand.value > 0 -> {
            Box(mark.background(scheme.primary, shape))
        }

        else if asked && stand.value > 0 -> {
            Box(mark.clip(shape).background(scheme.surfaceVariant), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(stand.share.coerceIn(0f, 1f)).background(scheme.primary))
            }
        }

        WirdState.DUE -> {
            Box(mark.border(2.dp, if (ahead) scheme.outlineVariant else scheme.primary, shape))
        }

        WirdState.PART, WirdState.MISSED -> {
            Box(mark.background(scheme.surfaceVariant, shape))
        }

        WirdState.OPEN, WirdState.REST, WirdState.PAUSED, WirdState.NONE -> {
            Box(Modifier.size(width = 10.dp, height = 3.dp).background(scheme.outlineVariant, CircleShape))
        }
    }
}

/**
 * A row as high as a finger, and on a phone on its side as high as lets the whole table be seen at once: what it is for
 * is to compare the wirds.
 */
@Composable
private fun tableRowHeight(rows: Int): Dp =
    if (LocalWindowShape.current.sideways) {
        ((partHeight() - TableAround) / rows - DividerDefaults.Thickness).coerceIn(LowestRow, HighestRow)
    } else {
        HighestRow
    }

/** What a part of the screen has of the height of a phone on its side, under the bar of the title. */
@Composable
private fun partHeight(): Dp {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val bars = insets.calculateTopPadding() + insets.calculateBottomPadding()
    return LocalWindowShape.current.size.height - bars - TitleBar
}

@Composable
private fun nameWidth(): Dp = NameWidth * LocalDensity.current.fontScale.coerceIn(1f, MOST_NAME)

/** A month with a dot under each day for every wird it asked for, filled once that was done. */
@Composable
private fun MonthDots(
    board: WirdBoard,
    today: Int,
    chosen: Int?,
    choose: (Int) -> Unit,
) {
    val low = LocalWindowShape.current.sideways
    val weeks = (board.last - weekStart(board.first)) / DAYS_IN_WEEK + 1
    val height = if (low) ((partHeight() - CalendarAround) / weeks).coerceIn(LowestDay, HighestRow) else HighestDay
    MonthGrid(board.first, board.days, 0.dp) { square ->
        val at = square.day - board.first
        val asked = board.lines.map { it.cells[at] }.filter { it.target > 0 }
        MonthSquare(square, asked, today, square.day == chosen, height) { choose(square.day) }
    }
    if (!low) {
        Text(
            stringResource(Res.string.wird_dots),
            Modifier.fillMaxWidth().padding(top = 4.dp),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MonthSquare(
    square: WirdSquare,
    asked: List<WirdStand>,
    today: Int,
    chosen: Boolean,
    height: Dp,
    choose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isToday = square.day == today
    val label = square.whole.spokenOn(square.day, today)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(RoundedCornerShape(12.dp))
            .selectable(chosen, role = Role.RadioButton, onClick = choose)
            // Large text fills the square: the mark of the chosen day would touch the dots over it.
            .padding(vertical = 2.dp)
            .clearAndSetSemantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier
                .widthIn(min = 34.dp)
                .background(if (chosen) scheme.primary else Color.Transparent, CircleShape)
                .border(2.dp, if (chosen || isToday) scheme.primary else Color.Transparent, CircleShape)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                dayOfMonth(square.day),
                color = if (chosen) scheme.onPrimary else AyWaBayanThemeTokens.colors.text,
                style = MaterialTheme.typography.run { if (isToday) labelLargeEmphasized else labelLarge },
            )
        }
        FlowRow(
            Modifier.heightIn(min = DotOfDay),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            maxItemsInEachRow = DOTS_IN_ROW,
        ) {
            for (stand in asked) {
                val done = stand.state == WirdState.DONE
                Box(
                    Modifier
                        .size(DotOfDay)
                        .background(if (done) scheme.primary else Color.Transparent, CircleShape)
                        .border(1.dp, if (done) scheme.primary else scheme.outline, CircleShape),
                )
            }
        }
    }
}

private val NameWidth = 88.dp
private const val MOST_NAME = 1.4f
private val CellSize = 28.dp

/** Above this size of the system's text, a letter and a number do not fit beside each other over a cell. */
private const val BESIDE_UP_TO = 1.15f
private const val CHECK_SHARE = 0.7f
private const val TODAY_SHADE = 0.5f

/** The bar over the parts, and what a table or a calendar has around its rows: its card and the line of the days. */
private val TitleBar = 64.dp
private val TableAround = 56.dp
private val CalendarAround = 84.dp
private val HighestRow = 52.dp
private val LowestRow = 28.dp
private val HighestDay = 48.dp
private val LowestDay = 34.dp
private val DotOfDay = 5.dp
private const val DOTS_IN_ROW = 5
