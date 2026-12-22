package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.practice.dailyPages
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.DailyPlan
import com.haithamassoli.aywabayan.ui.designsystem.components.DialogTextField
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.daily_check
import com.haithamassoli.aywabayan.ui.resources.daily_edit
import com.haithamassoli.aywabayan.ui.resources.daily_empty
import com.haithamassoli.aywabayan.ui.resources.daily_far
import com.haithamassoli.aywabayan.ui.resources.daily_fresh
import com.haithamassoli.aywabayan.ui.resources.daily_hint
import com.haithamassoli.aywabayan.ui.resources.daily_invalid
import com.haithamassoli.aywabayan.ui.resources.daily_later
import com.haithamassoli.aywabayan.ui.resources.daily_near
import com.haithamassoli.aywabayan.ui.resources.daily_open
import com.haithamassoli.aywabayan.ui.resources.daily_progress
import com.haithamassoli.aywabayan.ui.resources.daily_restart
import com.haithamassoli.aywabayan.ui.resources.daily_save
import com.haithamassoli.aywabayan.ui.resources.daily_start
import com.haithamassoli.aywabayan.ui.resources.daily_title
import com.haithamassoli.aywabayan.ui.resources.daily_weak
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** The schedule follows local calendar days, including on nights when the clock moves forward or back. */
internal fun localDay() =
    Clock.System
        .now()
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .date
        .toEpochDays()
        .toInt()

/** [localDay], turning at midnight on a screen left open. */
@Composable
internal fun rememberLocalDay(): Int {
    val today by produceState(localDay()) {
        while (true) {
            delay(1.minutes)
            value = localDay()
        }
    }
    return today
}

@Composable
internal fun DailySheet(
    practice: Memorization,
    close: () -> Unit,
    navigate: (Int) -> Unit,
    review: () -> Unit,
) {
    val today = rememberLocalDay()
    val plan = practice.options.dailyPlan
    var editing by remember { mutableStateOf(plan == null) }
    val save: (DailyPlan) -> Unit = {
        practice.configure(practice.options.copy(dailyPlan = it))
        editing = false
    }
    PracticeSheet(Res.string.daily_title, close) {
        val arriving = Modifier.fadesInOn(editing)
        if (editing || plan == null) {
            PlanForm(plan, practice.page, today, save, arriving) { editing = false }
        } else {
            val count = practice.weakSpots().size
            Row(arriving.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { editing = true }) { Text(stringResource(Res.string.daily_edit)) }
                TextButton(onClick = review, enabled = count > 0) {
                    Text(stringResource(Res.string.daily_weak, count.toArabicIndicDigits()))
                }
            }
            Checklist(plan, today, navigate, save, arriving)
        }
    }
}

/** Changing only the review quotas preserves the current lesson and today's ticks. */
internal fun DailyPlan.adjusted(
    before: DailyPlan?,
    today: Int,
): DailyPlan =
    if (before?.startPage == startPage && before.fresh == fresh) {
        this
    } else {
        copy(startDay = today, checkedDay = today, checked = emptySet())
    }

internal fun DailyPlan.completed(today: Int): Set<Int> = if (checkedDay == today) checked else emptySet()

@Composable
private fun PlanForm(
    plan: DailyPlan?,
    page: Int,
    today: Int,
    save: (DailyPlan) -> Unit,
    modifier: Modifier = Modifier,
    cancel: () -> Unit,
) {
    var draft by remember { mutableStateOf(plan ?: DailyPlan(page, today)) }
    val pageField = rememberTextFieldState(draft.startPage.toArabicIndicDigits())
    val start = practicePageNumber(pageField.text)
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.daily_hint), style = MaterialTheme.typography.bodyMedium)
        DialogTextField(
            pageField,
            stringResource(Res.string.daily_start),
            TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        if (start == null) Text(stringResource(Res.string.daily_invalid), color = MaterialTheme.colorScheme.error)
        NumberChoice(Res.string.daily_fresh, draft.fresh, 1..MAX_NEW) { draft = draft.copy(fresh = it) }
        NumberChoice(Res.string.daily_near, draft.near, 0..MAX_NEAR) { draft = draft.copy(near = it) }
        NumberChoice(Res.string.daily_far, draft.far, 0..MAX_FAR) { draft = draft.copy(far = it) }
        if (plan != null && (start != plan.startPage || draft.fresh != plan.fresh)) {
            Text(stringResource(Res.string.daily_restart), style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = { if (start != null) save(draft.copy(startPage = start).adjusted(plan, today)) },
            enabled = start != null,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.daily_save)) }
        if (plan != null) TextButton(onClick = cancel) { Text(stringResource(Res.string.saved_cancel)) }
    }
}

@Composable
private fun ColumnScope.Checklist(
    plan: DailyPlan,
    today: Int,
    navigate: (Int) -> Unit,
    save: (DailyPlan) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = dailyPages(plan.startPage, plan.fresh, plan.near, plan.far, (today - plan.startDay).coerceAtLeast(0))
    val groups =
        listOf(
            Res.string.daily_fresh to pages.fresh,
            Res.string.daily_near to pages.near,
            Res.string.daily_far to pages.far,
        )
    val all = groups.flatMap { it.second }
    val checked = plan.completed(today)
    if (all.isEmpty()) {
        Text(stringResource(Res.string.daily_empty))
    } else {
        Text(
            stringResource(
                Res.string.daily_progress,
                all.count { it in checked }.toArabicIndicDigits(),
                all.size.toArabicIndicDigits(),
            ),
        )
        LazyColumn(modifier.fillMaxWidth()) {
            groups.forEach { (title, numbers) ->
                if (numbers.isNotEmpty()) {
                    item { Text(stringResource(title), style = MaterialTheme.typography.titleMedium) }
                    items(numbers, key = { it }) { page ->
                        DailyPage(page, page in checked, navigate) { done ->
                            val next = if (done) checked + page else checked - page
                            save(plan.copy(checkedDay = today, checked = next))
                        }
                    }
                }
            }
            val reviewing = plan.near > 0 || plan.far > 0
            if (reviewing && pages.near.isEmpty() && pages.far.isEmpty()) {
                item { Text(stringResource(Res.string.daily_later), style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun DailyPage(
    page: Int,
    checked: Boolean,
    navigate: (Int) -> Unit,
    onCheckedChange: (Boolean) -> Unit,
) {
    val number = page.toArabicIndicDigits()
    val label = stringResource(Res.string.daily_check, number)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { navigate(page) }) { Text(stringResource(Res.string.daily_open, number)) }
        Checkbox(checked, onCheckedChange, Modifier.semantics { contentDescription = label })
    }
}

private const val MAX_NEW = 10
private const val MAX_NEAR = 20
private const val MAX_FAR = 30
