package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.HifzRow
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.Quiet
import com.haithamassoli.aywabayan.ui.hifz.SecondaryButton
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.hifz.joinedShape
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_back_any
import com.haithamassoli.aywabayan.ui.resources.wird_back_on
import com.haithamassoli.aywabayan.ui.resources.wird_back_tomorrow
import com.haithamassoli.aywabayan.ui.resources.wird_by_hand
import com.haithamassoli.aywabayan.ui.resources.wird_day_by_hand
import com.haithamassoli.aywabayan.ui.resources.wird_day_nothing
import com.haithamassoli.aywabayan.ui.resources.wird_pages
import com.haithamassoli.aywabayan.ui.resources.wird_pause
import com.haithamassoli.aywabayan.ui.resources.wird_pause_hint
import com.haithamassoli.aywabayan.ui.resources.wird_pause_open
import com.haithamassoli.aywabayan.ui.resources.wird_pause_three
import com.haithamassoli.aywabayan.ui.resources.wird_pause_today
import com.haithamassoli.aywabayan.ui.resources.wird_pause_week
import com.haithamassoli.aywabayan.ui.resources.wird_progress_of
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
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            Pauses.forEachIndexed { index, (label, days) ->
                HifzRow(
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
                    shape = joinedShape(index, Pauses.size),
                )
            }
        }
    }
}

/** One day of the week, the month or the strip of today. */
@Composable
internal fun DaySheet(
    now: WirdShown,
    day: Int,
    open: (WirdSheet) -> Unit,
    close: () -> Unit,
) {
    val on = remember(now, day) { wirdOn(now.record, day, now.today) }
    val weekday = stringResource(WeekdayNames[weekdayOf(day)])
    WirdSheetFrame(weekday, dateText(day, now.today), close) {
        val lines =
            on.stands.map { it.kind.label to it.dayLine() } +
                if (on.stands.none { it.pages } && on.read.allPages > 0) {
                    listOf(Res.string.wird_pages to counted(on.read.allPages, PageForms))
                } else {
                    emptyList()
                }
        if (lines.isEmpty() && on.read.readSeconds == 0 && on.read.tafsirSeconds == 0) {
            Quiet(stringResource(Res.string.wird_day_nothing))
        }
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            lines.forEachIndexed { index, (label, line) ->
                HifzRow(stringResource(label), line, onClick = null, shape = joinedShape(index, lines.size))
            }
        }
        on.read.byHand(tafsir = false)?.let { Quiet(stringResource(Res.string.wird_day_by_hand, it)) }
        SecondaryButton(
            stringResource(Res.string.wird_by_hand),
            {
                open(
                    WirdSheet.Hand(day, on.stands.firstOrNull { it.kind != WirdKind.TAFSIR }?.kind ?: WirdKind.READING),
                )
            },
            Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun WirdStand.dayLine(): String =
    when {
        target > 0 -> {
            stringResource(
                Res.string.wird_progress_of,
                value.toArabicIndicDigits(),
                counted(target, formsAfter(pages)),
            )
        }

        value > 0 || state == WirdState.OPEN -> {
            counted(value, formsOf(pages))
        }

        else -> {
            stringResource(state.said ?: Res.string.wird_rest)
        }
    }

@Composable
internal fun WirdSheetFrame(
    title: String,
    line: String,
    close: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalSheet(onDismiss = close, containerColor = AyWaBayanThemeTokens.colors.groupedBackground) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                SheetTitle(title)
                Text(
                    line,
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            content()
        }
    }
}

private val Pauses: List<Pair<StringResource, Int?>> =
    listOf(
        Res.string.wird_pause_today to 1,
        Res.string.wird_pause_three to 3,
        Res.string.wird_pause_week to DAYS_IN_WEEK,
        Res.string.wird_pause_open to null,
    )
