package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.goalOn
import com.haithamassoli.aywabayan.core.wird.surahDays
import com.haithamassoli.aywabayan.ui.designsystem.components.IconTile
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.hifz.ConfirmDialog
import com.haithamassoli.aywabayan.ui.hifz.HifzPanes
import com.haithamassoli.aywabayan.ui.hifz.HifzScaffold
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.navigation.WirdAddRoute
import com.haithamassoli.aywabayan.ui.navigation.WirdEditRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_add_more
import com.haithamassoli.aywabayan.ui.resources.wird_edit
import com.haithamassoli.aywabayan.ui.resources.wird_end
import com.haithamassoli.aywabayan.ui.resources.wird_end_hint
import com.haithamassoli.aywabayan.ui.resources.wird_end_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_end_yes
import com.haithamassoli.aywabayan.ui.resources.wird_open
import com.haithamassoli.aywabayan.ui.resources.wird_paused
import com.haithamassoli.aywabayan.ui.resources.wird_reminder_title
import com.haithamassoli.aywabayan.ui.resources.wird_week_sum
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** «تعديل الأوراد»: the wirds there are, the way to add one, and their one reminder. */
@Composable
internal fun WirdPlansScreen(
    doors: WirdDoors,
    viewModel: WirdViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    val title = stringResource(Res.string.wird_edit)
    if (now == null) {
        HifzScaffold(title, doors.back) {}
        return
    }
    HifzPanes(title, doors.back, foot = null, first = {
        JoinedRows(now.current + null) { one, shape ->
            if (one == null) {
                AddWirdRow(doors, shape)
            } else {
                RoundRow(
                    one.name(),
                    now.asks(one),
                    onClick = { doors.open(WirdEditRoute(one.kind, one.surah)) },
                    shape = shape,
                    leading = { IconTile(one.kind.icon, mirrored = one.kind == WirdKind.TAFSIR) },
                )
            }
        }
    }, second = {
        SectionTitle(Res.string.wird_reminder_title)
        RoundGroup { WirdReminderRows(now.current) }
    })
}

/** The way to another wird, at the end of a list of those there are. */
@Composable
internal fun AddWirdRow(
    doors: WirdDoors,
    shape: Shape,
) {
    RoundRow(
        stringResource(Res.string.wird_add_more),
        line = null,
        onClick = { doors.open(WirdAddRoute) },
        shape = shape,
        leading = { IconTile(Res.drawable.ic_add) },
    )
}

/**
 * «القراءة: ١٥ دقيقة في اليوم», the names alone when there are several, that they are paused, or `null` when there is none.
 */
@Composable
internal fun WirdShown.asked(): String? {
    val names = current.map { it.name() }
    // In what it was planned: a juz a day is not the same pages every day.
    val portion = record.khatma?.run { khatmaPortion(rate, quarters) }
    val one =
        when (val only = current.singleOrNull()) {
            null -> null

            // What it asks of a day: the list of wirds says how far it is.
            WirdOne(
                WirdKind.KHATMA,
            ),
            -> portion?.run { stringResource(Res.string.wird_a_day, counted(count, unit.forms)) }

            else -> asks(only)
        }
    return when {
        names.isEmpty() -> null
        on.paused -> stringResource(Res.string.wird_paused)
        one != null -> "${names.single()}: $one"
        else -> names.joinToString("، ")
    }
}

/** What a wird asks of a week, in a line: «١٥ دقيقة في اليوم», «٣ س و١٥ د في الأسبوع». */
@Composable
internal fun WirdShown.asks(one: WirdOne): String? {
    val kind = one.kind
    val goal = record.goalOn(kind, today)
    val khatma = khatma
    return when {
        one.surah != null -> {
            daysText(record.surahDays(one.surah, today))
        }

        kind == WirdKind.KHATMA && khatma != null -> {
            progressText(khatma.read, khatma.pages, pages = true)
        }

        goal == null -> {
            null
        }

        goal.unit == WirdUnit.OPEN -> {
            stringResource(Res.string.wird_open)
        }

        goal.amounts.toSet().size == 1 -> {
            stringResource(
                Res.string.wird_a_day,
                counted(goal.amounts.first(), formsOf(goal.unit == WirdUnit.PAGES)),
            )
        }

        goal.unit == WirdUnit.PAGES -> {
            stringResource(Res.string.wird_week_sum, counted(goal.amounts.sum(), PageForms))
        }

        else -> {
            stringResource(Res.string.wird_week_sum, timeText(goal.amounts.sum()))
        }
    }
}

/** Gives the wird up, after a question: it cannot be taken back with its place. */
@Composable
internal fun EndWird(
    kind: WirdKind,
    end: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = { asking = true },
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.padding(top = 8.dp),
    ) { Text(stringResource(Res.string.wird_end)) }
    if (asking) {
        ConfirmDialog(
            stringResource(Res.string.wird_end),
            stringResource(if (kind == WirdKind.KHATMA) Res.string.wird_end_khatma else Res.string.wird_end_hint),
            stringResource(Res.string.wird_end_yes),
            stringResource(Res.string.saved_cancel),
            { asking = false },
            {
                asking = false
                end()
            },
        )
    }
}
