package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reminders.ReminderDigits
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.reminders_done
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The sheets the prayer rows open. Each edits a draft of the settings and saves it once, when it closes, so that a
 * row of taps on ＋ reschedules the alerts once; the card and the preview inside the sheet already show the draft.
 */
internal enum class PrayerSheet { LOCATION, METHOD, ADJUST, IQAMA }

@Composable
internal fun PrayerSheetHost(
    sheet: PrayerSheet?,
    settings: ReminderSettings,
    close: () -> Unit,
) {
    when (sheet) {
        null -> Unit
        PrayerSheet.LOCATION -> LocationSheet(settings, close)
        PrayerSheet.METHOD -> MethodSheet(settings, close)
        PrayerSheet.ADJUST -> MinutesSheet(settings, iqama = false, close)
        PrayerSheet.IQAMA -> MinutesSheet(settings, iqama = true, close)
    }
}

/** Title and an optional action on one line, the content below, and nothing half-open: every sheet is a full task. */
@Composable
internal fun SettingsSheet(
    title: StringResource,
    close: () -> Unit,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = close,
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            Row(Modifier.padding(start = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(title),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                action?.invoke()
            }
            content()
        }
    }
}

@Composable
internal fun DoneButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp),
    ) {
        Text(stringResource(Res.string.reminders_done), style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * Arabic text uses the Arabic decimal separator with Arabic-Indic digits. A negative number (a coordinate south or
 * west) is isolated left to right like [signed], so its minus sign stays in front of it in a right-to-left line.
 */
internal fun decimal(value: Double): String {
    val hundredths = (value * 100).roundToInt()
    val whole = abs(hundredths) / 100
    val fraction = (abs(hundredths) % 100).toString().padStart(2, '0').trimEnd('0')
    val separator = if (ReminderDigits.western) "." else "٫"
    val number = if (fraction.isEmpty()) "$whole" else "$whole$separator$fraction"
    val text = if (hundredths < 0) "\u2066−$number\u2069" else number
    return text.displayDigits()
}

/**
 * «+٢» or «−١», isolated left to right: in the right-to-left row the sign would otherwise land after the number.
 */
internal fun signed(minutes: Int): String {
    val sign =
        when {
            minutes > 0 -> "+"
            minutes < 0 -> "−"
            else -> ""
        }
    return "\u2066$sign${abs(minutes)}\u2069".displayDigits()
}

/** − value ＋, with the value wide enough for «−٣٠» and «٦٠ د» so the buttons stay put while it changes. */
@Composable
internal fun Stepper(
    label: String,
    decrease: String,
    increase: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = onDecrease, enabled = canDecrease, shapes = IconButtonDefaults.shapes()) {
            Icon(painterResource(Res.drawable.ic_remove), decrease)
        }
        Text(
            label,
            Modifier.widthIn(min = 52.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleMediumEmphasized,
            textAlign = TextAlign.Center,
        )
        FilledTonalIconButton(onClick = onIncrease, enabled = canIncrease, shapes = IconButtonDefaults.shapes()) {
            Icon(painterResource(Res.drawable.ic_add), increase)
        }
    }
}
