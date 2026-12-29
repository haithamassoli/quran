package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_back_any
import com.haithamassoli.aywabayan.ui.resources.wird_back_on
import com.haithamassoli.aywabayan.ui.resources.wird_back_tomorrow
import com.haithamassoli.aywabayan.ui.resources.wird_by_hand
import com.haithamassoli.aywabayan.ui.resources.wird_day_by_hand
import com.haithamassoli.aywabayan.ui.resources.wird_day_nothing
import com.haithamassoli.aywabayan.ui.resources.wird_legend_missed
import com.haithamassoli.aywabayan.ui.resources.wird_pages
import com.haithamassoli.aywabayan.ui.resources.wird_pause
import com.haithamassoli.aywabayan.ui.resources.wird_pause_hint
import com.haithamassoli.aywabayan.ui.resources.wird_pause_open
import com.haithamassoli.aywabayan.ui.resources.wird_pause_three
import com.haithamassoli.aywabayan.ui.resources.wird_pause_today
import com.haithamassoli.aywabayan.ui.resources.wird_pause_week
import com.haithamassoli.aywabayan.ui.resources.wird_rest
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** How long the wirds stop. Each choice says when they come back. */
@Composable
internal fun PauseSheet(
    today: Int,
    pause: (Int?) -> Unit,
    close: () -> Unit,
) {
    WirdSheetFrame(stringResource(Res.string.wird_pause), stringResource(Res.string.wird_pause_hint), close) {
        JoinedRows(Pauses) { (label, days), shape ->
            RoundRow(
                stringResource(label),
                when (days) {
                    null -> stringResource(Res.string.wird_back_any)
                    1 -> stringResource(Res.string.wird_back_tomorrow)
                    else -> stringResource(Res.string.wird_back_on, dayLabel(today + days, today))
                },
                onClick = {
                    close()
                    pause(days)
                },
                shape = shape,
            )
        }
    }
}

/** One day of the week, the month or the strip of today. */
@Composable
internal fun DaySheet(
    now: WirdShown,
    day: Int,
    send: (WirdCommand) -> Unit,
    open: (WirdSheet) -> Unit,
    close: () -> Unit,
) {
    val on = remember(now, day) { wirdOn(now.record, day, now.today) }
    val weekday = stringResource(WeekdayNames[weekdayOf(day)])
    val sideways = LocalWindowShape.current.sideways
    val act =
        @Composable {
            SecondaryButton(
                stringResource(Res.string.wird_by_hand),
                {
                    val counted = on.stands.firstOrNull { it.kind == WirdKind.KHATMA || it.kind == WirdKind.READING }
                    open(WirdSheet.Hand(day, counted?.kind ?: WirdKind.READING))
                },
                Modifier.fillMaxWidth(),
            )
        }
    WirdSheetFrame(weekday, dateText(day, now.today), close, lead = { if (sideways) act() }) {
        // Pages of a surah are its own, and those read of anything else would go unsaid.
        val counts = on.stands.any { it.pages && it.kind != WirdKind.SURAH }
        val pages = on.read.allPages.takeIf { it > 0 && !counts }
        val lines: List<WirdStand?> = on.stands + listOfNotNull(pages).map { null }
        if (lines.isEmpty() && on.read.readSeconds == 0 && on.read.tafsirSeconds == 0) {
            Quiet(stringResource(Res.string.wird_day_nothing))
        }
        JoinedRows(lines) { stand, shape ->
            RoundRow(
                stand?.one?.name() ?: stringResource(Res.string.wird_pages),
                stand?.dayLine() ?: counted(on.read.allPages, PageForms),
                onClick = null,
                shape = shape,
                trailing = { if (stand?.kind == WirdKind.SURAH) SurahCheck(stand, on.read, send) },
            )
        }
        on.read.byHand(tafsir = false)?.let { Quiet(stringResource(Res.string.wird_day_by_hand, it)) }
        if (!sideways) act()
    }
}

@Composable
private fun WirdStand.dayLine(): String =
    when {
        // Of a day that has passed it is only known whether all of it was read.
        kind == WirdKind.SURAH && state != WirdState.DUE -> stringResource(state.said ?: Res.string.wird_rest)

        // «لم تقرأ» and not «لم تبدأ بعد»: the day is over.
        state == WirdState.MISSED && value == 0 -> stringResource(Res.string.wird_legend_missed)

        target > 0 -> progressText(value, target, pages)

        value > 0 -> counted(value, formsOf(pages))

        else -> stringResource(state.said ?: Res.string.wird_rest)
    }

/** A sheet of «وردي»: its title and [lead], then the [content], beside them on a phone on its side. */
@Composable
internal fun WirdSheetFrame(
    title: String,
    line: String,
    close: () -> Unit,
    lead: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalSheet(onDismiss = close, containerColor = AyWaBayanThemeTokens.colors.groupedBackground) {
        SheetColumns(
            gap = 12.dp,
            first = {
                SheetHead(title, line)
                lead()
            },
            modifier = Modifier.padding(horizontal = 16.dp),
            columnPadding = PaddingValues(bottom = 16.dp),
            columnGap = 20.dp,
            second = content,
        )
    }
}

@Composable
private fun SheetHead(
    title: String,
    line: String,
) {
    Column(Modifier.padding(horizontal = 4.dp)) {
        SheetTitle(title)
        Text(
            line,
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

private val Pauses: List<Pair<StringResource, Int?>> =
    listOf(
        Res.string.wird_pause_today to 1,
        Res.string.wird_pause_three to 3,
        Res.string.wird_pause_week to DAYS_IN_WEEK,
        Res.string.wird_pause_open to null,
    )
