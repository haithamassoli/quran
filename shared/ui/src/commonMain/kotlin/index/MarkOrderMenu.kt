package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.lifecycleScope
import com.haithamassoli.aywabayan.ui.annotations.label
import com.haithamassoli.aywabayan.ui.bookmarks.formatDate
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuChoice
import com.haithamassoli.aywabayan.ui.designsystem.edgeStroke
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.highlight
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_sort
import com.haithamassoli.aywabayan.ui.resources.marks_by_color
import com.haithamassoli.aywabayan.ui.resources.marks_mushaf
import com.haithamassoli.aywabayan.ui.resources.marks_newest
import com.haithamassoli.aywabayan.ui.resources.marks_no_color
import com.haithamassoli.aywabayan.ui.resources.marks_today
import com.haithamassoli.aywabayan.ui.resources.marks_yesterday
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** The order of the rows, behind a button that is tinted while it is not the usual one, and [described] by the list. */
@Composable
internal fun MarkOrderMenu(
    described: String,
    order: MarkOrder,
    /** Whether a row has a colour: without one, that order would change nothing. */
    colored: Boolean,
    onSelect: (MarkOrder) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val colors = AyWaBayanThemeTokens.colors
    val current = stringResource(order.label)
    Box(Modifier.padding(end = 12.dp)) {
        IconButton(
            onClick = { open = true },
            shapes = IconButtonDefaults.shapes(),
            colors =
                IconButtonDefaults.iconButtonColors(
                    containerColor =
                        if (order == MarkOrder.NEWEST) colors.secondaryGroupedBackground else colors.tintHighlight,
                    contentColor = colors.tint,
                ),
            modifier = Modifier.semantics { contentDescription = "$described: $current" },
        ) {
            Icon(painterResource(Res.drawable.ic_sort), null)
        }
        DropdownMenuPopup(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
            val orders = MarkOrder.entries.filter { it != MarkOrder.COLOR || colored }
            DropdownMenuGroup(shapes = MenuDefaults.groupShapes(), border = colors.edgeStroke) {
                orders.forEachIndexed { index, value ->
                    MenuChoice(stringResource(value.label), value == order, index, orders.size) {
                        open = false
                        onSelect(value)
                    }
                }
            }
        }
    }
}

private val MarkOrder.label: StringResource
    get() =
        when (this) {
            MarkOrder.NEWEST -> Res.string.marks_newest
            MarkOrder.MUSHAF -> Res.string.marks_mushaf
            MarkOrder.COLOR -> Res.string.marks_by_color
        }

@Composable
internal fun MarkGroupHeading(
    heading: MarkHeading,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        modifier =
            modifier
                .padding(
                    start = 6.dp,
                    top = 6.dp,
                    end = 6.dp,
                ).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val text =
            when (heading) {
                is MarkHeading.Day -> dayName(heading.date, today)
                is MarkHeading.Highlight -> stringResource(heading.color?.label ?: Res.string.marks_no_color)
            }
        (heading as? MarkHeading.Highlight)?.color?.let { Dot(colors.highlight(it).icon, 12.dp) }
        Text(text, style = MaterialTheme.typography.titleSmallEmphasized, color = colors.text)
    }
}

/** «اليوم», «أمس», or the date. */
@Composable
private fun dayName(
    date: LocalDate,
    today: LocalDate,
): String =
    when (date) {
        today -> stringResource(Res.string.marks_today)
        today.minus(1, DateTimeUnit.DAY) -> stringResource(Res.string.marks_yesterday)
        else -> formatDate(date)
    }

/** The zone the rows get their days by, and its [today]. */
internal data class LocalDay(
    val zone: TimeZone = TimeZone.currentSystemDefault(),
    val today: LocalDate = Clock.System.todayIn(zone),
)

/**
 * The local day, also after midnight and in another time zone: the drawer stays composed while it is closed, and the
 * headings would go on calling yesterday's rows «اليوم».
 */
@Composable
internal fun rememberLocalDay(): LocalDay {
    var day by remember { mutableStateOf(LocalDay()) }
    LifecycleStartEffect(Unit) {
        val midnight =
            lifecycleScope.launch {
                while (true) {
                    val (zone, today) = LocalDay().also { day = it }
                    delay(today.plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone) - Clock.System.now())
                }
            }
        onStopOrDispose { midnight.cancel() }
    }
    return day
}
