package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.MULK_SURAH
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.hifz.rememberLocalDay
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.widgets_sample_daily_wird
import com.haithamassoli.aywabayan.ui.resources.wird_progress_of
import com.haithamassoli.aywabayan.ui.resources.wird_reading
import com.haithamassoli.aywabayan.ui.resources.wird_surah_done
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.widgets.cards
import com.haithamassoli.aywabayan.ui.widgets.days
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.ui.wird.WirdCardRow
import com.haithamassoli.aywabayan.ui.wird.WirdWords
import com.haithamassoli.aywabayan.ui.wird.cards
import com.haithamassoli.aywabayan.ui.wird.surahTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** «وردي» as its widget four cells wide shows it: the wirds of today, each with its own button. */
@Composable
internal fun DailyWirdPicture(palette: WidgetPalette) {
    val wird = koinInject<WirdRepository>()
    val logger = koinInject<Logger>()
    val day = rememberLocalDay()
    val days by produceState<List<WirdCardDay>?>(null, wird, day) {
        logger.loadOrNull("the wird") {
            wird.record.collect { record ->
                value = withContext(Dispatchers.Default) { WirdWords().cards(record, day).filter { it.day == day } }
            }
        }
    }
    val own = days ?: return
    val today = own.firstOrNull()
    val rows = today?.rows?.filter { it.state != RESTING } ?: sampleWirds()
    Column(Modifier.fillMaxSize().padding(WidgetPadding), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // One wird has the widget to itself, and so has a day that asks for none.
        if (rows.size <= 1) {
            LoneWird(today, rows.firstOrNull(), palette, Modifier.weight(1f))
            return@Column
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WidgetText(stringResource(Res.string.wird_title), palette.text, 16.sp, Modifier.weight(1f))
            WidgetText(standOf(today, rows), palette.secondaryText, 13.sp, bold = false)
        }
        val shown = rows.take(MAX_WIRDS)
        shown.forEachIndexed { index, row ->
            WirdRow(row, palette, Modifier.weight(1f).background(palette.tile, tileOf(index, shown.lastIndex)))
        }
    }
}

/** «١ من ٤», or what is said of a day that is done or paused. */
@Composable
private fun standOf(
    today: WirdCardDay?,
    rows: List<WirdCardRow>,
): String {
    val done = today?.done ?: rows.count { it.state == DONE }
    val asked = today?.asked ?: rows.size
    return when {
        today?.state == DONE -> {
            today.finished
        }

        today?.state == PAUSED -> {
            today.note
        }

        asked > 0 -> {
            stringResource(
                Res.string.wird_progress_of,
                done.toArabicIndicDigits(),
                asked.toArabicIndicDigits(),
            )
        }

        else -> {
            ""
        }
    }
}

@Composable
private fun LoneWird(
    today: WirdCardDay?,
    row: WirdCardRow?,
    palette: WidgetPalette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NumberRing(row?.fraction ?: 0f, row?.value?.toArabicIndicDigits() ?: NO_COUNT, palette)
        Column(Modifier.weight(1f)) {
            WidgetText(row?.name ?: today?.note.orEmpty(), palette.text, 20.sp)
            // What waits for another day, where nothing is asked of this one.
            val next = today?.rows?.firstOrNull()?.let { "${it.whole}: ${it.name}" }
            WidgetText(row?.line ?: next.orEmpty(), palette.secondaryText, 14.sp, bold = false, lines = 2)
        }
        if (row != null) WirdButtons(row, palette, high = true)
    }
}

/** Without an amount anything read fills the ring. */
private val WirdCardRow.fraction: Float
    get() =
        when {
            state == DONE || (target == 0 && value > 0) -> 1f
            else -> value.toFloat() / target.coerceAtLeast(1)
        }

private val WirdCardRow.line: String
    get() =
        when {
            state == DONE -> finished
            value > 0 && step > 0 -> "${value.toArabicIndicDigits()} $detail"
            else -> whole
        }

@Composable
private fun WirdRow(
    row: WirdCardRow,
    palette: WidgetPalette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            WidgetText(row.name, palette.text, 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (row.state == DONE) {
                    Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(14.dp), tint = palette.accent)
                }
                WidgetText(row.line, palette.secondaryText, 12.sp, bold = false)
            }
        }
        WirdButtons(row, palette)
    }
}

/** An amount has a +, and beside it a − for what was added by hand; a surah has a check to be made. */
@Composable
private fun WirdButtons(
    row: WirdCardRow,
    palette: WidgetPalette,
    high: Boolean = false,
) {
    val done = row.state == DONE
    val surah = row.id.startsWith(SURAH)
    val shape = Modifier.size(width = 44.dp, height = if (high) 72.dp else 34.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(WidgetGap)) {
        if (!surah && row.byHand > 0) {
            WirdButton(Res.drawable.ic_remove, palette.onPrimary, shape.background(palette.primary, CircleShape))
        }
        val icon = if (surah) Res.drawable.ic_check else Res.drawable.ic_add
        when {
            done -> WirdButton(icon, palette.onPrimary, shape.background(palette.primary, CircleShape))
            surah -> WirdButton(icon, palette.accent, shape.border(2.dp, palette.accent, CircleShape))
            else -> WirdButton(icon, palette.onAccent, shape.background(palette.accent, CircleShape))
        }
    }
}

@Composable
private fun WirdButton(
    icon: DrawableResource,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = ink)
    }
}

/** A tile of a column of connected ones, as [connectedTile] is of a row. */
private fun tileOf(
    index: Int,
    last: Int,
): RoundedCornerShape {
    val top = if (index == 0) ColumnCorner else ColumnJoint
    val bottom = if (index == last) ColumnCorner else ColumnJoint
    return RoundedCornerShape(top, top, bottom, bottom)
}

/** A day begun, for who has no wird yet. */
@Composable
private fun sampleWirds(): List<WirdCardRow> {
    val minutes = stringResource(Res.string.widgets_sample_daily_wird)
    return listOf(
        sampleWird("reading", stringResource(Res.string.wird_reading), "due", value = SAMPLE_READ, detail = minutes),
        sampleWird(SURAH, surahTitle(MULK_SURAH), DONE, value = 1, detail = stringResource(Res.string.wird_surah_done)),
    )
}

private fun sampleWird(
    id: String,
    name: String,
    state: String,
    value: Int,
    detail: String,
) = WirdCardRow(
    id = id,
    name = name,
    state = state,
    value = value,
    target = SAMPLE_TARGET,
    first = 0,
    last = 0,
    whole = detail,
    detail = detail,
    finished = detail,
    tap = "",
    step = 1,
    tapped = 0,
    tappedBack = 0,
    byHand = 0,
    seconds = 0,
    pageSeconds = 0,
    seen = 0,
    part = "",
)

private const val DONE = "done"
private const val PAUSED = "paused"
private const val RESTING = "rest"
private const val SURAH = "surah"

/** In the ring of a day that asks for nothing. */
private const val NO_COUNT = "–"
private val ColumnCorner = 16.dp
private val ColumnJoint = 6.dp

/** As many as the widget four cells wide lists. */
private const val MAX_WIRDS = 3
private const val SAMPLE_READ = 10
private const val SAMPLE_TARGET = 15
