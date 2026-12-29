package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdLate
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.WaysOutSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.moveWay
import com.haithamassoli.aywabayan.ui.designsystem.components.raiseWay
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.LateForms
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.plans_adjust
import com.haithamassoli.aywabayan.ui.resources.wird_late_line
import com.haithamassoli.aywabayan.ui.resources.wird_late_note
import com.haithamassoli.aywabayan.ui.resources.wird_late_sheet
import com.haithamassoli.aywabayan.ui.resources.wird_late_title
import org.jetbrains.compose.resources.stringResource

/**
 * A khatma that cannot end by its day any more, told by its dates alone: nothing is said of the days that were missed.
 * It names the amount, as such a khatma asks for twice of it meanwhile, and «وردك» would be that.
 */
@Composable
internal fun LateKhatma(
    late: WirdLate,
    today: Int,
    adjust: () -> Unit,
) {
    val sideways = LocalWindowShape.current.sideways
    val end = late.move.end
    RoundCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(Res.string.wird_late_title), style = MaterialTheme.typography.titleMediumEmphasized)
                Hint(
                    stringResource(
                        Res.string.wird_late_line,
                        counted(late.rate, formsAfter(pages = true)),
                        dateText(end, today),
                        counted(end - late.end, LateForms),
                    ),
                )
            }
            if (sideways) SecondaryButton(stringResource(Res.string.plans_adjust), adjust)
        }
        if (!sideways) SecondaryButton(stringResource(Res.string.plans_adjust), adjust, Modifier.padding(top = 8.dp))
    }
}

/** More a day or a later day, for the khatma that is [late]. */
@Composable
internal fun LateSheet(
    late: WirdLate,
    today: Int,
    send: (WirdCommand) -> Unit,
    close: () -> Unit,
) {
    val end = dateText(late.end, today)
    val raise =
        late.raise?.let {
            val more = counted(it.rate, formsAfter(pages = true))
            raiseWay(late.rate.toArabicIndicDigits(), more, end) { send(it.command) }
        }
    val move =
        late.move.let {
            val amount = counted(it.rate, formsAfter(pages = true))
            moveWay(late.end, it.end, today, amount, less = it.rate != late.rate) { send(it.command) }
        }
    WaysOutSheet(
        stringResource(Res.string.wird_late_sheet),
        stringResource(Res.string.wird_late_note),
        listOfNotNull(raise, move),
        close,
    )
}
