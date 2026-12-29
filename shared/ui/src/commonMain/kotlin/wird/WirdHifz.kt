package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzOffer
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzTemplate
import com.haithamassoli.aywabayan.core.hifz.HifzToday
import com.haithamassoli.aywabayan.core.hifz.aim
import com.haithamassoli.aywabayan.core.hifz.hifzOffers
import com.haithamassoli.aywabayan.core.hifz.hifzView
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.FirstDays
import com.haithamassoli.aywabayan.ui.designsystem.components.IconTile
import com.haithamassoli.aywabayan.ui.designsystem.components.PrimaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.Quiet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundGroup
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.joinedShape
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.hifz.DAYS_IN_MONTH
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.aimText
import com.haithamassoli.aywabayan.ui.hifz.amountText
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.hifz.firstDays
import com.haithamassoli.aywabayan.ui.navigation.ClosedByAppShortcut
import com.haithamassoli.aywabayan.ui.navigation.HifzGoalRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_months_few
import com.haithamassoli.aywabayan.ui.resources.hifz_months_many
import com.haithamassoli.aywabayan.ui.resources.hifz_months_one
import com.haithamassoli.aywabayan.ui.resources.hifz_months_other
import com.haithamassoli.aywabayan.ui.resources.hifz_months_two
import com.haithamassoli.aywabayan.ui.resources.hifz_offer_line
import com.haithamassoli.aywabayan.ui.resources.hifz_offer_replaces
import com.haithamassoli.aywabayan.ui.resources.ic_hifz
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_begin
import com.haithamassoli.aywabayan.ui.resources.wird_customize
import com.haithamassoli.aywabayan.ui.resources.wird_fact_end
import com.haithamassoli.aywabayan.ui.resources.wird_hifz
import com.haithamassoli.aywabayan.ui.resources.wird_start_hifz
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** «حفظي» as «وردي» shows it on [today]: its portion, and the targets that are ready to be set out for. */
internal class WirdHifz(
    val record: HifzRecord,
    val today: Int,
) {
    /** Once there is a plan. */
    val portion: HifzToday? = record.takeIf { it.started }?.on(today)?.let { hifzView(it, today).today }
    val offers: List<HifzOffer> = record.hifzOffers(today)
}

/** «الحفظ» among the ready wirds: its targets, and the way to a plan of one's own for who has none yet. */
@Composable
internal fun HifzOffers(
    now: WirdShown,
    doors: WirdDoors,
    choose: (HifzTemplate) -> Unit,
) {
    val memorizing = now.memorizing ?: return
    val offers = memorizing.offers
    val plan = now.hifz == null
    val count = offers.size + if (plan) 1 else 0
    if (count == 0) return
    SectionTitle(Res.string.wird_hifz)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        offers.forEachIndexed { index, offer ->
            RoundRow(
                aimText(offer.template.scope),
                offer.line(memorizing.today),
                onClick = { if (offer.set) doors.open(HifzGoalRoute()) else choose(offer.template) },
                shape = joinedShape(index, count),
                leading = { IconTile(Res.drawable.ic_hifz) },
                trailing = { OfferMark(offer.set) },
            )
        }
        if (plan) {
            RoundRow(
                stringResource(Res.string.wird_hifz),
                stringResource(Res.string.wird_start_hifz),
                onClick = doors.hifz,
                shape = joinedShape(count - 1, count),
                leading = { IconTile(Res.drawable.ic_hifz) },
            )
        }
    }
}

/** The preview of the ready target that was chosen in a gallery. */
@Composable
internal fun ChosenHifz(
    now: WirdShown,
    chosen: HifzTemplate?,
    begin: (HifzPlan) -> Unit,
    doors: WirdDoors,
    close: () -> Unit,
) {
    val memorizing = now.memorizing ?: return
    val offer = memorizing.offers.find { it.template == chosen } ?: return
    ClosedByAppShortcut(close)
    HifzPreview(
        memorizing,
        offer,
        begin = {
            close()
            begin(offer.plan)
        },
        customize = {
            close()
            doors.open(HifzGoalRoute(offer.template))
        },
        close,
    )
}

/** What the target comes to before it is set: how much a day, until when, and the first days of it. */
@Composable
private fun HifzPreview(
    memorizing: WirdHifz,
    offer: HifzOffer,
    begin: () -> Unit,
    customize: () -> Unit,
    close: () -> Unit,
) {
    val today = memorizing.today
    val days = remember(memorizing, offer) { memorizing.record.aim(offer.plan, today).days }
    // Under the days, a phone on its side would not show the buttons.
    val sideways = LocalWindowShape.current.sideways
    val act =
        @Composable {
            if (offer.replaces) Quiet(stringResource(Res.string.hifz_offer_replaces))
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(stringResource(Res.string.wird_begin), begin, Modifier.weight(1f).fillMaxHeight())
                SecondaryButton(stringResource(Res.string.wird_customize), customize, Modifier.fillMaxHeight())
            }
        }
    WirdSheetFrame(aimText(offer.template.scope), offer.line(today), close, lead = { if (sideways) act() }) {
        offer.end?.let { end ->
            RoundGroup {
                SegmentedListItem(
                    shapes = ListItemDefaults.shapes(),
                    colors = settingsItemColors(),
                    verticalAlignment = Alignment.CenterVertically,
                    trailingContent = {
                        Text(dateText(end, today), style = MaterialTheme.typography.titleMediumEmphasized)
                    },
                ) { Text(stringResource(Res.string.wird_fact_end)) }
            }
        }
        FirstDays(firstDays(days, today, memorizing.record.plan.quiet))
        if (!sideways) act()
    }
}

@Composable
private fun HifzOffer.amount(): String = stringResource(Res.string.wird_a_day, amountText(plan.newLines))

/** «٥ أسطر في اليوم، نحو شهرين». */
@Composable
private fun HifzOffer.line(today: Int): String {
    val end = end ?: return amount()
    return stringResource(Res.string.hifz_offer_line, amount(), lengthText(end - today + 1))
}

/** In the largest unit that still says it, as the day itself follows from every lesson holding. */
@Composable
private fun lengthText(days: Int): String =
    when {
        days < DAYS_IN_WEEK -> counted(days, DayForms)
        days < MONTHS_FROM -> counted((days / DAYS_IN_WEEK.toFloat()).roundToInt(), WeekForms)
        else -> counted((days / DAYS_IN_MONTH.toFloat()).roundToInt(), MonthForms)
    }

private val MonthForms =
    CountForms(
        Res.string.hifz_months_one,
        Res.string.hifz_months_two,
        Res.string.hifz_months_few,
        Res.string.hifz_months_many,
        Res.string.hifz_months_other,
    )

/** Days from which a length is told in months. Before, a month and a half would have to be called one or two. */
private const val MONTHS_FROM = 56
