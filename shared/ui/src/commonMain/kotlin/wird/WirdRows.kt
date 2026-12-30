package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzToday
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdAgenda
import com.haithamassoli.aywabayan.core.wird.WirdItem
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.ui.designsystem.components.Chevron
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.IconTile
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.tonalColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.wird_begin
import com.haithamassoli.aywabayan.ui.resources.wird_day_free
import com.haithamassoli.aywabayan.ui.resources.wird_day_nothing
import com.haithamassoli.aywabayan.ui.resources.wird_go_on
import com.haithamassoli.aywabayan.ui.resources.wird_legend_done
import com.haithamassoli.aywabayan.ui.resources.wird_read
import com.haithamassoli.aywabayan.ui.resources.wird_read_of
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// The rows of «وردي»: what a wird is, what it asks for, how far it is, and the one button that goes on with it.

/** One wird. The row opens what there is to know of it, and [trailing] is what to do now. */
@Composable
internal fun WirdRow(
    name: String,
    line: String,
    shape: Shape,
    onClick: (() -> Unit)?,
    icon: DrawableResource? = null,
    begun: WirdStand? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val words: @Composable (Modifier) -> Unit = { modifier ->
        Row(
            modifier,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) IconTile(icon)
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Hint(line)
                if (begun != null) ReadSoFar(begun)
            }
        }
    }
    val padding = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
    val body: @Composable () -> Unit = {
        // Beside the words, a button in large text would leave them a few letters a line.
        if (LocalDensity.current.fontScale >= STACKED_FROM) {
            Column(padding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                words(Modifier.fillMaxWidth())
                if (trailing != null) Box(Modifier.align(Alignment.End)) { trailing() }
            }
        } else {
            Row(
                padding.heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                words(Modifier.weight(1f))
                trailing?.invoke()
            }
        }
    }
    val colors = AyWaBayanThemeTokens.colors
    if (onClick == null) {
        Surface(Modifier.fillMaxWidth(), shape, colors.secondaryGroupedBackground, colors.text, content = body)
    } else {
        Surface(
            onClick,
            Modifier.fillMaxWidth(),
            shape = shape,
            color = colors.secondaryGroupedBackground,
            contentColor = colors.text,
            content = body,
        )
    }
}

/** A thin bar and «قرأت ٨ من ٢٠». */
@Composable
private fun ReadSoFar(stand: WirdStand) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LinearProgressIndicator(
            progress = { stand.share },
            modifier = Modifier.weight(1f).height(6.dp).clearAndSetSemantics {},
            color = scheme.primary,
            trackColor = scheme.surfaceVariant,
            drawStopIndicator = {},
        )
        Hint(
            stringResource(
                Res.string.wird_read_of,
                stand.value.toArabicIndicDigits(),
                stand.target.toArabicIndicDigits(),
            ),
        )
    }
}

/** A wird of today with its button, [filled] where the reader goes on first. */
@Composable
internal fun TodayRow(
    now: WirdShown,
    item: WirdItem,
    shape: Shape,
    filled: Boolean,
    today: TodayDoors,
) {
    val stand = item.stand
    val one = stand.one
    WirdRow(
        one.name(),
        item.portion(),
        shape,
        // A khatma that has ended has nothing left to set, and so no sheet.
        onClick = { today.open(WirdSheet.One(one)) }.takeIf { one in now.current },
        icon = stand.kind.icon,
        begun = stand.takeIf { it.pending && it.value > 0 },
    ) {
        when (stand.state) {
            WirdState.DONE -> DoneMark()

            // What is read during a pause still counts, and the way to it is in the sheet: a pause asks for nothing.
            WirdState.PAUSED -> Chevron()

            else -> ReadButton(one.name(), begun = stand.value > 0, filled) { today.doors.read(now.goOn(one)) }
        }
    }
}

/** «حفظي», which keeps its own count and has its own screen. */
@Composable
internal fun HifzRow(
    hifz: HifzToday,
    quiet: Boolean,
    shape: Shape,
    filled: Boolean,
    icon: DrawableResource?,
    onClick: () -> Unit,
) {
    val name = stringResource(Res.string.hifz_title)
    WirdRow(name, hifz.line(quiet), shape, onClick, icon) {
        when {
            hifz.total > 0 && hifz.done == hifz.total -> {
                DoneMark()
            }

            !hifz.pending || quiet -> {
                Chevron()
            }

            else -> {
                val verb = if (hifz.done > 0) Res.string.wird_go_on else Res.string.wird_begin
                RowButton(stringResource(verb), name, filled, onClick)
            }
        }
    }
}

/** Something of it is asked for today and is not there yet. */
internal val HifzToday.pending: Boolean get() = !paused && total > 0 && done < total

@Composable
internal fun ReadButton(
    name: String,
    begun: Boolean,
    filled: Boolean,
    onClick: () -> Unit,
) = RowButton(stringResource(if (begun) Res.string.wird_go_on else Res.string.wird_read), name, filled, onClick)

/** Its [verb] alone would sound the same in every row, so a screen reader hears what it is about too. */
@Composable
private fun RowButton(
    verb: String,
    name: String,
    filled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .widthIn(min = 80.dp)
                .semantics { contentDescription = "$verb $name" },
        colors = if (filled) ButtonDefaults.buttonColors() else tonalColors(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) { Text(verb, style = MaterialTheme.typography.titleSmallEmphasized) }
}

@Composable
internal fun DoneMark() {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.heightIn(min = 48.dp).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(20.dp), tint = scheme.primary)
        Text(
            stringResource(Res.string.wird_legend_done),
            color = scheme.primary,
            style = MaterialTheme.typography.titleSmallEmphasized,
        )
    }
}

/** The wirds of a day that is not today, each with how it went. */
@Composable
internal fun DayRows(
    agenda: WirdAgenda,
    today: Int,
    open: (WirdSheet) -> Unit,
) {
    val day = agenda.day
    if (agenda.items.isEmpty()) {
        Quiet(stringResource(if (day < today) Res.string.wird_day_nothing else Res.string.wird_day_free))
    }
    JoinedRows(agenda.items) { item, shape ->
        val one = item.stand.one
        WirdRow(
            one.name(),
            item.portion(),
            shape,
            // Of a day that has passed there is what was read, and of another what the wird is.
            onClick = { open(if (day < today) WirdSheet.Day(day) else WirdSheet.One(one)) },
            icon = one.kind.icon,
        ) {
            item.stand.saidOn(day, today)?.let {
                Text(
                    it,
                    color =
                        with(AyWaBayanThemeTokens.colors) {
                            if (item.stand.state == WirdState.DONE) tint else secondaryText
                        },
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

/** The text scale from which what a row has at its end, a button or an amount, stands under its words. */
internal const val STACKED_FROM = 1.4f
