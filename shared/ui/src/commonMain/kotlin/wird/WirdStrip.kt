package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdAgenda
import com.haithamassoli.aywabayan.core.wird.WirdWhole
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.core.wird.whole
import com.haithamassoli.aywabayan.ui.designsystem.LargestFirst
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.WeekdayLetters
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_done_of
import com.haithamassoli.aywabayan.ui.resources.wird_today
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** The seven days of this week from Saturday, each a ring of how much of all its wirds was read. A tap shows the day. */
@Composable
internal fun WeekStrip(
    now: WirdShown,
    shown: Int,
    choose: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().selectableGroup()) {
        for (agenda in now.week) {
            StripDay(agenda, now.today, agenda.day == shown, { choose(agenda.day) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StripDay(
    agenda: WirdAgenda,
    today: Int,
    chosen: Boolean,
    choose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    val type = MaterialTheme.typography
    val isToday = agenda.day == today
    val label = agenda.whole.spokenOn(agenda.day, today)
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (chosen) colors.secondaryGroupedBackground else Color.Transparent)
            .selectable(chosen, role = Role.RadioButton, onClick = choose)
            .padding(vertical = 6.dp)
            .clearAndSetSemantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val style = if (isToday) type.labelLargeEmphasized else type.labelLarge
        Text(
            stringResource(if (isToday) Res.string.wird_today else WeekdayLetters[weekdayOf(agenda.day)]),
            Modifier.padding(horizontal = 2.dp),
            color = if (isToday) MaterialTheme.colorScheme.primary else colors.secondaryText,
            style = style,
            maxLines = 1,
            autoSize = LargestFirst(smallest = 8.sp, largest = style.fontSize),
        )
        // A day that asks for nothing has no ring to fill: an empty one would look like a debt.
        val track = if (agenda.whole.asked == 0) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant
        SmallRing(agenda.share, 36.dp, 4.dp, track) {
            Text(
                dayOfMonth(agenda.day),
                Modifier.widthIn(max = 24.dp),
                color = colors.text,
                style = type.labelLargeEmphasized,
                maxLines = 1,
                // The ring does not grow with the text of the system.
                autoSize = LargestFirst(smallest = 8.sp, largest = type.labelLargeEmphasized.fontSize),
            )
        }
    }
}

/** An open wird asks for nothing, so anything read fills the ring of a day of it alone. */
private val WirdAgenda.share: Float
    get() = if (whole.asked == 0) items.maxOfOrNull { it.stand.share } ?: 0f else whole.share.toFloat()

/** «الأربعاء ٣٠ ديسمبر، اليوم، تم ٢ من ٤». */
@Composable
internal fun WirdWhole.spokenOn(
    day: Int,
    today: Int,
): String {
    val date = "${stringResource(WeekdayNames[weekdayOf(day)])} ${dateText(day, today)}"
    // In words nothing done is «تم ٠ من ٤», which on the screen would look like a dot.
    val said = if (day <= today && asked > 0) doneText() else countOn(day, today)
    return spoken(if (day == today) spoken(date, stringResource(Res.string.wird_today)) else date, said)
}

/** «تم ٢ من ٤», and only «٤ أوراد» while nothing of the day was done. */
@Composable
internal fun WirdWhole.countOn(
    day: Int,
    today: Int,
): String? =
    when {
        asked == 0 -> state.said?.let { stringResource(it) }
        day > today || done == 0 -> counted(asked, WirdForms)
        else -> doneText()
    }

@Composable
private fun WirdWhole.doneText(): String =
    stringResource(Res.string.wird_done_of, done.toArabicIndicDigits(), asked.toArabicIndicDigits())

internal fun dayOfMonth(day: Int): String = LocalDate.fromEpochDays(day).day.toArabicIndicDigits()
