package com.haithamassoli.aywabayan.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaView
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.ui.designsystem.LargestFirst
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.secondaryInk
import com.haithamassoli.aywabayan.ui.hifz.Chevron
import com.haithamassoli.aywabayan.ui.hifz.HifzCard
import com.haithamassoli.aywabayan.ui.hifz.MinuteForms
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.PortionRing
import com.haithamassoli.aywabayan.ui.hifz.WeekdayLetters
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.navigation.ProgressRoute
import com.haithamassoli.aywabayan.ui.navigation.Route
import com.haithamassoli.aywabayan.ui.navigation.WirdRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_paused_title
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.progress_khatma
import com.haithamassoli.aywabayan.ui.resources.progress_khatma_begins
import com.haithamassoli.aywabayan.ui.resources.progress_memorized
import com.haithamassoli.aywabayan.ui.resources.progress_start
import com.haithamassoli.aywabayan.ui.resources.progress_title
import com.haithamassoli.aywabayan.ui.resources.progress_today
import com.haithamassoli.aywabayan.ui.resources.wird_done
import com.haithamassoli.aywabayan.ui.resources.wird_hifz
import com.haithamassoli.aywabayan.ui.resources.wird_hifz_done
import com.haithamassoli.aywabayan.ui.resources.wird_hifz_left
import com.haithamassoli.aywabayan.ui.resources.wird_hifz_open
import com.haithamassoli.aywabayan.ui.resources.wird_paused
import com.haithamassoli.aywabayan.ui.resources.wird_percent
import com.haithamassoli.aywabayan.ui.settings.DirectoryRow
import com.haithamassoli.aywabayan.ui.wird.DAYS_IN_WEEK
import com.haithamassoli.aywabayan.ui.wird.SmallRing
import com.haithamassoli.aywabayan.ui.wird.icon
import com.haithamassoli.aywabayan.ui.wird.line
import com.haithamassoli.aywabayan.ui.wird.name
import com.haithamassoli.aywabayan.ui.wird.one
import com.haithamassoli.aywabayan.ui.wird.progressText
import com.haithamassoli.aywabayan.ui.wird.share
import com.haithamassoli.aywabayan.ui.wird.unread
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The way to «تقدّمي» over the sections of Settings: how today stands, the days of this week, and how far the khatma and
 * the memorization are. Before anything was begun it is a row like the others, to where one begins.
 */
@Composable
internal fun ProgressCard(
    viewModel: ProgressViewModel = koinViewModel(),
    open: (Route) -> Unit,
) {
    val now by viewModel.now.collectAsStateWithLifecycle()
    Box(Modifier.fadesInOn(now != null)) {
        when (val read = now) {
            // Its room and nothing else, so that the sections under it stay where they are once the records are read.
            null -> Card(null, Modifier.alpha(0f).clearAndSetSemantics {})

            else if read.begun -> Card(read, Modifier.semantics { role = Role.Button }) { open(ProgressRoute) }

            else -> Start { open(WirdRoute()) }
        }
    }
}

@Composable
private fun Start(onClick: () -> Unit) {
    DirectoryRow(
        Res.drawable.ic_menu_book,
        Res.string.progress_title,
        Res.string.progress_start,
        index = 0,
        count = 1,
        onClick,
    )
}

@Composable
private fun Card(
    now: ProgressNow?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    HifzCard(modifier, onClick, color = MaterialTheme.colorScheme.primaryContainer) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (now == null) Box(Modifier.size(RingSize)) else TodayRing(now.onDay)
                // The tail of the last letter of the title hangs below its line.
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(Res.string.progress_title),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                    now?.onDay?.let { Text(it.line(), style = MaterialTheme.typography.bodyLarge) }
                }
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.primary,
                ) { Chevron() }
            }
            Week(now)
            if (now == null) SumLine(" ") else now.sums()?.let { SumLine(it) }
        }
    }
}

/** None for a pause, of the wirds or of the plan: nothing is asked then, and an empty ring would look like a debt. */
@Composable
private fun TodayRing(today: ProgressToday?) {
    if (today is ProgressToday.Wird) {
        val track = AyWaBayanThemeTokens.colors.secondaryGroupedBackground
        SmallRing(today.stand.share, RingSize, 6.dp, track) { RingContent(today.stand) }
    } else if (today is ProgressToday.Hifz && !today.portion.paused) {
        PortionRing(today.portion.done, today.portion.total, today.quiet, RingSize)
    }
}

/** What was read, a check once that is all of it, or what is to be read in place of a zero. */
@Composable
private fun RingContent(stand: WirdStand) {
    val tint = MaterialTheme.colorScheme.primary
    when {
        stand.state == WirdState.DONE -> {
            Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(26.dp), tint)
        }

        stand.value == 0 -> {
            val turned = if (stand.kind == WirdKind.TAFSIR) Modifier.mirroredInRtl() else Modifier
            Icon(painterResource(stand.kind.icon), null, Modifier.size(24.dp).then(turned), tint)
        }

        else -> {
            val style = MaterialTheme.typography.titleLargeEmphasized
            Text(
                stand.value.toArabicIndicDigits(),
                Modifier.widthIn(max = 38.dp),
                style = style,
                maxLines = 1,
                // The ring does not grow with the text of the system.
                autoSize = LargestFirst(smallest = 10.sp, largest = style.fontSize),
            )
        }
    }
}

@Composable
private fun ProgressToday.line(): String =
    when (this) {
        ProgressToday.WirdPaused -> {
            stringResource(Res.string.wird_paused)
        }

        is ProgressToday.Wird -> {
            val line =
                when {
                    stand.value == 0 -> stand.unread()

                    // With others left: «أتممت وردك» is of all of them.
                    stand.state == WirdState.DONE -> progressText(stand.value, stand.target, stand.pages)

                    else -> stand.line()
                }
            if (done) {
                stringResource(Res.string.wird_done)
            } else {
                stringResource(Res.string.progress_today, stand.one.name(), line)
            }
        }

        is ProgressToday.Hifz -> {
            when {
                portion.paused -> stringResource(Res.string.hifz_paused_title)
                portion.done == portion.total -> stringResource(Res.string.wird_hifz_done)
                else -> stringResource(Res.string.progress_today, stringResource(Res.string.wird_hifz), left())
            }
        }
    }

@Composable
private fun ProgressToday.Hifz.left(): String =
    if (portion.minutes == 0) {
        stringResource(Res.string.wird_hifz_open)
    } else {
        stringResource(Res.string.wird_hifz_left, counted(portion.minutes, MinuteForms))
    }

/** From Saturday to Friday. A picture of the week and no more: the screen says what was done on each day. */
@Composable
private fun Week(now: ProgressNow?) {
    val levels = rememberLevelColors(none = AyWaBayanThemeTokens.colors.secondaryGroupedBackground)
    val primary = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
        for (at in 0 until DAYS_IN_WEEK) {
            val day = now?.week?.getOrNull(at)
            val today = now != null && at == now.week.lastIndex
            val first = now?.let { weekStart(it.today) } ?: 0
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Today keeps a line of the ground inside its outline, which its own colour could be the same as.
                val outline =
                    when {
                        today -> Modifier.border(2.dp, primary, SquareShape).padding(4.dp)
                        day == null -> Modifier.border(2.dp, levels[1], SquareShape)
                        else -> Modifier
                    }
                val shape = if (today) InnerSquareShape else SquareShape
                Box(
                    Modifier
                        .size(28.dp)
                        .then(outline)
                        .then(if (day == null) Modifier else Modifier.background(levels[day.level], shape)),
                )
                Text(
                    stringResource(WeekdayLetters[weekdayOf(first + at)]),
                    color = if (today) AyWaBayanThemeTokens.colors.text else secondaryInk(),
                    style = MaterialTheme.typography.run { if (today) labelLargeEmphasized else labelLarge },
                )
            }
        }
    }
}

/** «الختمة ٣٤٪ · المحفوظ ٤٢ صفحة», each only where there is one. */
@Composable
private fun ProgressNow.sums(): String? =
    listOfNotNull(
        khatma?.shareText(),
        knownShown?.let { stringResource(Res.string.progress_memorized, counted(it, PageForms)) },
    ).takeIf { it.isNotEmpty() }?.joinToString(" · ")

@Composable
private fun SumLine(text: String) {
    Text(text, color = secondaryInk(), style = MaterialTheme.typography.bodyMedium)
}

/** «الختمة ٣٤٪», or in words while that is nothing. */
@Composable
internal fun WirdKhatmaView.shareText(): String =
    if (percent == 0) {
        stringResource(Res.string.progress_khatma_begins)
    } else {
        stringResource(
            Res.string.progress_khatma,
            stringResource(Res.string.wird_percent, percent.toArabicIndicDigits()),
        )
    }

private val RingSize = 60.dp
private val SquareShape = RoundedCornerShape(9.dp)
private val InnerSquareShape = RoundedCornerShape(5.dp)
