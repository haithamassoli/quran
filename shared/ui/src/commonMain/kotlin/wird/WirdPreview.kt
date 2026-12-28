package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdOffer
import com.haithamassoli.aywabayan.core.wird.WirdOutlook
import com.haithamassoli.aywabayan.core.wird.WirdTemplate
import com.haithamassoli.aywabayan.core.wird.offers
import com.haithamassoli.aywabayan.core.wird.wirdOutlook
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.HifzGroup
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.PrimaryButton
import com.haithamassoli.aywabayan.ui.hifz.Quiet
import com.haithamassoli.aywabayan.ui.hifz.SecondaryButton
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.navigation.ClosedByAppShortcut
import com.haithamassoli.aywabayan.ui.navigation.WirdCustomRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_begin
import com.haithamassoli.aywabayan.ui.resources.wird_customize
import com.haithamassoli.aywabayan.ui.resources.wird_fact_amount
import com.haithamassoli.aywabayan.ui.resources.wird_fact_days
import com.haithamassoli.aywabayan.ui.resources.wird_fact_end
import com.haithamassoli.aywabayan.ui.resources.wird_fact_from
import com.haithamassoli.aywabayan.ui.resources.wird_fact_length
import com.haithamassoli.aywabayan.ui.resources.wird_fact_prayer
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.days

/** The preview of the ready wird that was chosen in a gallery. */
@Composable
internal fun ChosenWird(
    now: WirdShown,
    chosen: WirdTemplate?,
    send: (WirdCommand) -> Unit,
    doors: WirdDoors,
    close: () -> Unit,
) {
    val offers = remember(now) { now.record.offers(now.today) }
    ClosedByAppShortcut(close)
    offers.find { it.template == chosen }?.let { offer ->
        WirdPreview(
            now,
            offer,
            begin = {
                close()
                send(offer.command)
            },
            customize = {
                close()
                doors.open(WirdCustomRoute(offer.template))
            },
            close,
        )
    }
}

/** What the wird comes to, before it is begun: nothing here has to be filled in. */
@Composable
private fun WirdPreview(
    now: WirdShown,
    offer: WirdOffer,
    begin: () -> Unit,
    customize: () -> Unit,
    close: () -> Unit,
) {
    val outlook = remember(now, offer) { wirdOutlook(now.record, offer.command, now.today) } ?: return
    // Under the facts, a phone on its side would not show the buttons.
    val sideways = LocalWindowShape.current.sideways
    val act =
        @Composable {
            outlook.note()?.let { Quiet(it) }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(stringResource(Res.string.wird_begin), begin, Modifier.weight(1f).fillMaxHeight())
                SecondaryButton(stringResource(Res.string.wird_customize), customize, Modifier.fillMaxHeight())
            }
        }
    WirdSheetFrame(
        offer.template.title(),
        offer.template.line(now.today),
        close,
        lead = { if (sideways) act() },
    ) {
        val facts = outlook.facts(offer.command, now.today)
        if (facts.isNotEmpty()) {
            HifzGroup {
                for ((label, value) in facts) {
                    SegmentedListItem(
                        shapes = ListItemDefaults.shapes(),
                        colors = settingsItemColors(),
                        verticalAlignment = Alignment.CenterVertically,
                        trailingContent = { Text(value, style = MaterialTheme.typography.titleMediumEmphasized) },
                    ) { Text(stringResource(label)) }
                }
            }
        }
        if (!sideways) act()
    }
}

/** What it asks for, and from when until when; nothing that the first day being today already says. */
@Composable
private fun WirdOutlook.facts(
    command: WirdCommand,
    today: Int,
): List<Pair<StringResource, String>> =
    buildList {
        if (target > 0) {
            val amount = counted(target, formsOf(pages))
            val said = if (kind == WirdKind.SURAH) amount else stringResource(Res.string.wird_a_day, amount)
            add(Res.string.wird_fact_amount to said)
        }
        if (command is WirdCommand.Surah) add(Res.string.wird_fact_days to daysText(command.weekdays))
        prayer?.let { add(Res.string.wird_fact_prayer to counted(it, PageForms)) }
        // «يوم الجمعة» says when the first of them is.
        val named = command is WirdCommand.Surah && command.weekdays.size == 1
        if (from > today && !named) add(Res.string.wird_fact_from to dayLabel(from, today))
        end?.let { add(Res.string.wird_fact_end to dateText(it, today)) }
        days?.let { add(Res.string.wird_fact_length to counted(it, DayForms)) }
    }
