package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.progress.ProgressFigures
import com.haithamassoli.aywabayan.core.progress.ProgressSpan
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.ConnectedChoices
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.joinedShape
import com.haithamassoli.aywabayan.ui.hifz.DayFormsSubject
import com.haithamassoli.aywabayan.ui.hifz.HifzPanes
import com.haithamassoli.aywabayan.ui.hifz.HifzScaffold
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.navigation.ProgressReportRoute
import com.haithamassoli.aywabayan.ui.navigation.Route
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_hifz
import com.haithamassoli.aywabayan.ui.resources.ic_study_share
import com.haithamassoli.aywabayan.ui.resources.ic_wird
import com.haithamassoli.aywabayan.ui.resources.progress_activity
import com.haithamassoli.aywabayan.ui.resources.progress_all
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_left
import com.haithamassoli.aywabayan.ui.resources.progress_known_few
import com.haithamassoli.aywabayan.ui.resources.progress_known_many
import com.haithamassoli.aywabayan.ui.resources.progress_known_one
import com.haithamassoli.aywabayan.ui.resources.progress_known_two
import com.haithamassoli.aywabayan.ui.resources.progress_no_day
import com.haithamassoli.aywabayan.ui.resources.progress_nothing
import com.haithamassoli.aywabayan.ui.resources.progress_nothing_known
import com.haithamassoli.aywabayan.ui.resources.progress_pages
import com.haithamassoli.aywabayan.ui.resources.progress_plans
import com.haithamassoli.aywabayan.ui.resources.progress_recited
import com.haithamassoli.aywabayan.ui.resources.progress_report_title
import com.haithamassoli.aywabayan.ui.resources.progress_start
import com.haithamassoli.aywabayan.ui.resources.progress_time
import com.haithamassoli.aywabayan.ui.resources.progress_title
import com.haithamassoli.aywabayan.ui.resources.progress_wird_start
import com.haithamassoli.aywabayan.ui.resources.settings_hifz_start
import com.haithamassoli.aywabayan.ui.resources.wird_commitment
import com.haithamassoli.aywabayan.ui.resources.wird_commitment_days
import com.haithamassoli.aywabayan.ui.resources.wird_month
import com.haithamassoli.aywabayan.ui.resources.wird_percent
import com.haithamassoli.aywabayan.ui.resources.wird_progress_of
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.resources.wird_week
import com.haithamassoli.aywabayan.ui.resources.wird_year
import com.haithamassoli.aywabayan.ui.wird.Figure
import com.haithamassoli.aywabayan.ui.wird.asked
import com.haithamassoli.aywabayan.ui.wird.timeText
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * «تقدّمي»: what «وردي» and «حفظي» come to together, over a week, a month, a year or all of it, the days it was made of,
 * and what was finished. It only looks back: what there is to do is in the two hubs it leads to.
 */
@Composable
internal fun ProgressScreen(
    back: () -> Unit,
    open: (Route) -> Unit,
    viewModel: ProgressViewModel = koinViewModel(),
) {
    val now = viewModel.now.collectAsStateWithLifecycle().value
    val history = viewModel.history.collectAsStateWithLifecycle().value
    val figures = viewModel.figures.collectAsStateWithLifecycle().value
    val span by viewModel.span.collectAsStateWithLifecycle()
    val title = stringResource(Res.string.progress_title)
    when {
        now == null || history == null || figures == null -> {
            HifzScaffold(title, back) {}
        }

        // From the search of Settings: the card leads elsewhere until there is something to show.
        !now.begun -> {
            HifzScaffold(title, back) {
                Quiet(stringResource(Res.string.progress_start))
                Plans(now, open)
            }
        }

        else -> {
            Progress(title, now, history, figures, span, viewModel::choose, back, open)
        }
    }
}

@Composable
private fun Progress(
    title: String,
    now: ProgressNow,
    history: ProgressHistory,
    figures: ProgressFigures,
    span: ProgressSpan,
    choose: (ProgressSpan) -> Unit,
    back: () -> Unit,
    open: (Route) -> Unit,
) {
    // Out here, as turning the phone moves the parts and each would forget its own. The day itself and not its place
    // in the map, which moves on at the end of a week; none is today, whichever day that becomes.
    var day by rememberSaveable { mutableStateOf<Int?>(null) }
    var all by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val wide = LocalWindowShape.current.wide
    val days: @Composable ColumnScope.() -> Unit = {
        SectionTitle(Res.string.progress_activity)
        val chosen = history.days.indexOfFirst { it.day == day }.takeIf { it >= 0 } ?: history.days.lastIndex
        ActivityMap(history.days, chosen, scroll) { index ->
            day = history.days[index].day.takeIf { index < history.days.lastIndex }
        }
    }
    val finished: @Composable ColumnScope.() -> Unit = {
        Milestones(history.milestones, now.today, all) { all = true }
    }
    HifzPanes(
        title,
        back,
        foot = null,
        actions = {
            IconButton({ open(ProgressReportRoute) }) {
                Icon(painterResource(Res.drawable.ic_study_share), stringResource(Res.string.progress_report_title))
            }
        },
        first = {
            val shown = figures(now, figures)
            // None for who only memorizes and hides the numbers of it: a span would then change nothing. One that has no
            // figure keeps the way to those that have.
            if (figures.minutes != null || now.recites) {
                ConnectedChoices(Spans.map { stringResource(it) }, span.ordinal, { choose(ProgressSpan.entries[it]) })
                if (shown.isNotEmpty()) Figures(shown)
            }
            if (!wide) days()
            Plans(now, open)
            if (!wide) finished()
        },
        second = {
            if (wide) {
                days()
                finished()
            }
        },
    )
}

/** Each figure and what it is of. */
@Composable
private fun figures(
    now: ProgressNow,
    figures: ProgressFigures,
): List<Pair<String, String>> {
    val nothing = stringResource(Res.string.progress_nothing)
    val noDay = stringResource(Res.string.progress_no_day)
    return listOfNotNull(
        // Left out at zero when something was read all the same, less than a minute or without a page.
        figures.minutes?.takeIf { it > 0 || !figures.read }?.let {
            (if (it == 0) nothing else timeText(it)) to stringResource(Res.string.progress_time)
        },
        figures.pages?.takeIf { it > 0 || !figures.read }?.let {
            (if (it == 0) nothing else it.toArabicIndicDigits()) to stringResource(Res.string.progress_pages)
        },
        commitment(figures, noDay),
        figures.recited?.takeIf { now.recites }?.let {
            (if (it == 0) noDay else counted(it, DayFormsSubject)) to stringResource(Res.string.progress_recited)
        },
    )
}

@Composable
private fun Figures(shown: List<Pair<String, String>>) {
    // One left over takes the whole of its row, so that three of them leave no hole.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in shown.chunked(2)) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((value, line) in row) Figure(value, line)
            }
        }
    }
}

/** The figure and what it is of; `null` when nothing was asked of any day. */
@Composable
private fun commitment(
    figures: ProgressFigures,
    noDay: String,
): Pair<String, String>? {
    if (figures.asked == 0) return null
    val label = stringResource(Res.string.wird_commitment)
    val asked = figures.asked.toArabicIndicDigits()
    val percent = figures.commitment ?: 0
    return when {
        figures.done == 0 -> {
            noDay to label
        }

        // A percentage of three days says more than they do, so few days are only counted.
        percent == 0 -> {
            stringResource(Res.string.wird_progress_of, figures.done.toArabicIndicDigits(), asked) to label
        }

        else -> {
            stringResource(Res.string.wird_percent, percent.toArabicIndicDigits()) to
                stringResource(Res.string.wird_commitment_days, counted(figures.done, DayFormsSubject), asked)
        }
    }
}

/** The ways to «وردي» and «حفظي», each with where it stands: to their own «تقدّمي» once there is something on it. */
@Composable
private fun Plans(
    now: ProgressNow,
    open: (Route) -> Unit,
) {
    SectionTitle(Res.string.progress_plans)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        PlanRow(Res.string.wird_title, now.wirdLine(), Res.drawable.ic_wird, joinedShape(0, 2)) {
            open(now.wirdRoute)
        }
        PlanRow(Res.string.hifz_title, now.hifzLine(), Res.drawable.ic_hifz, joinedShape(1, 2)) {
            open(now.hifzRoute)
        }
    }
}

@Composable
private fun PlanRow(
    title: StringResource,
    line: String?,
    icon: DrawableResource,
    shape: Shape,
    onClick: () -> Unit,
) {
    RoundRow(
        stringResource(title),
        line,
        onClick,
        shape = shape,
        leading = {
            Icon(painterResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        },
    )
}

@Composable
private fun ProgressNow.wirdLine(): String =
    khatma?.let { stringResource(Res.string.progress_khatma_left, it.shareText(), counted(it.left, PageForms)) }
        ?: wird.asked()
        ?: stringResource(Res.string.progress_wird_start)

/** `null` for a plan that hides its numbers: the name of the row says enough. */
@Composable
private fun ProgressNow.hifzLine(): String? =
    when {
        !hifz.started -> stringResource(Res.string.settings_hifz_start)
        known == 0 -> stringResource(Res.string.progress_nothing_known)
        else -> knownShown?.let { counted(it, KnownForms) }
    }

/** In the order of [ProgressSpan]. */
private val Spans = listOf(Res.string.wird_week, Res.string.wird_month, Res.string.wird_year, Res.string.progress_all)

private val KnownForms =
    CountForms(
        Res.string.progress_known_one,
        Res.string.progress_known_two,
        Res.string.progress_known_few,
        Res.string.progress_known_many,
    )
