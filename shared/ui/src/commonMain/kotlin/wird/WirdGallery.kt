package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdOffer
import com.haithamassoli.aywabayan.core.wird.WirdOutlook
import com.haithamassoli.aywabayan.core.wird.WirdTemplate
import com.haithamassoli.aywabayan.core.wird.nextRamadan
import com.haithamassoli.aywabayan.core.wird.offers
import com.haithamassoli.aywabayan.core.wird.wirdOutlook
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.HifzGroup
import com.haithamassoli.aywabayan.ui.hifz.HifzRow
import com.haithamassoli.aywabayan.ui.hifz.HifzScaffold
import com.haithamassoli.aywabayan.ui.hifz.IconTile
import com.haithamassoli.aywabayan.ui.hifz.PageForms
import com.haithamassoli.aywabayan.ui.hifz.PrimaryButton
import com.haithamassoli.aywabayan.ui.hifz.Quiet
import com.haithamassoli.aywabayan.ui.hifz.SecondaryButton
import com.haithamassoli.aywabayan.ui.hifz.WeekFromSaturday
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.hifz.joinedShape
import com.haithamassoli.aywabayan.ui.navigation.ClosedByAppShortcut
import com.haithamassoli.aywabayan.ui.navigation.WirdCustomRoute
import com.haithamassoli.aywabayan.ui.navigation.WirdEditRoute
import com.haithamassoli.aywabayan.ui.reader.SectionTitle
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_copy
import com.haithamassoli.aywabayan.ui.resources.ic_moon
import com.haithamassoli.aywabayan.ui.resources.ic_pages_map
import com.haithamassoli.aywabayan.ui.resources.ic_refresh
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_sun_dawn
import com.haithamassoli.aywabayan.ui.resources.ic_sun_noon
import com.haithamassoli.aywabayan.ui.resources.wird_a_day
import com.haithamassoli.aywabayan.ui.resources.wird_add_more
import com.haithamassoli.aywabayan.ui.resources.wird_begin
import com.haithamassoli.aywabayan.ui.resources.wird_custom
import com.haithamassoli.aywabayan.ui.resources.wird_customize
import com.haithamassoli.aywabayan.ui.resources.wird_every_day
import com.haithamassoli.aywabayan.ui.resources.wird_fact_amount
import com.haithamassoli.aywabayan.ui.resources.wird_fact_days
import com.haithamassoli.aywabayan.ui.resources.wird_fact_end
import com.haithamassoli.aywabayan.ui.resources.wird_fact_from
import com.haithamassoli.aywabayan.ui.resources.wird_fact_length
import com.haithamassoli.aywabayan.ui.resources.wird_fact_prayer
import com.haithamassoli.aywabayan.ui.resources.wird_from_to
import com.haithamassoli.aywabayan.ui.resources.wird_group_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_group_more
import com.haithamassoli.aywabayan.ui.resources.wird_group_reading
import com.haithamassoli.aywabayan.ui.resources.wird_group_surahs
import com.haithamassoli.aywabayan.ui.resources.wird_hifz
import com.haithamassoli.aywabayan.ui.resources.wird_offer_baqarah_line
import com.haithamassoli.aywabayan.ui.resources.wird_offer_kahf_line
import com.haithamassoli.aywabayan.ui.resources.wird_offer_month
import com.haithamassoli.aywabayan.ui.resources.wird_offer_month_line
import com.haithamassoli.aywabayan.ui.resources.wird_offer_mulk_line
import com.haithamassoli.aywabayan.ui.resources.wird_offer_open
import com.haithamassoli.aywabayan.ui.resources.wird_offer_open_line
import com.haithamassoli.aywabayan.ui.resources.wird_offer_pages
import com.haithamassoli.aywabayan.ui.resources.wird_offer_prayers
import com.haithamassoli.aywabayan.ui.resources.wird_offer_prayers_line
import com.haithamassoli.aywabayan.ui.resources.wird_offer_quarter
import com.haithamassoli.aywabayan.ui.resources.wird_offer_ramadan
import com.haithamassoli.aywabayan.ui.resources.wird_offer_set
import com.haithamassoli.aywabayan.ui.resources.wird_offer_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_offer_year
import com.haithamassoli.aywabayan.ui.resources.wird_offer_year_line
import com.haithamassoli.aywabayan.ui.resources.wird_on_day
import com.haithamassoli.aywabayan.ui.resources.wird_start_hifz
import com.haithamassoli.aywabayan.ui.resources.wird_start_hint
import com.haithamassoli.aywabayan.ui.resources.wird_start_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Duration.Companion.days

/** «أضف وردًا»: the ready wirds, and the way to one of the reader's own. */
@Composable
internal fun WirdAddScreen(
    doors: WirdDoors,
    viewModel: WirdViewModel = koinViewModel(),
) {
    val now = viewModel.state.collectAsStateWithLifecycle().value
    HifzScaffold(stringResource(Res.string.wird_add_more), doors.back, foot = { CustomWird(doors) }) {
        if (now != null) WirdGallery(now, { viewModel.send(it, doors.made) }, doors)
    }
}

/** What a reader without a wird sees of «وردي». */
@Composable
internal fun ColumnScope.WirdStart(
    now: WirdShown,
    send: (WirdCommand) -> Unit,
    doors: WirdDoors,
) {
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(Res.string.wird_start_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMediumEmphasized,
        )
        Text(
            stringResource(Res.string.wird_start_hint),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    WirdGallery(now, send, doors)
}

/** The foot under a gallery. */
@Composable
internal fun CustomWird(doors: WirdDoors) {
    SecondaryButton(
        stringResource(Res.string.wird_custom),
        { doors.open(WirdCustomRoute()) },
        Modifier.fillMaxWidth(),
    )
}

/**
 * The ready wirds by what they are read for. One tap shows what a wird comes to and a second begins it; one the reader
 * has already opens where it is changed. «الحفظ» stands among them while it has no plan.
 */
@Composable
internal fun ColumnScope.WirdGallery(
    now: WirdShown,
    send: (WirdCommand) -> Unit,
    doors: WirdDoors,
) {
    val offers = remember(now) { now.record.offers(now.today) }
    var chosen by rememberSerializable { mutableStateOf<WirdTemplate?>(null) }
    for ((title, kind) in Groups) {
        val group = offers.filter { it.kind == kind }
        val hifz = kind == WirdKind.TAFSIR && now.hifz == null
        SectionTitle(title)
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            val count = group.size + if (hifz) 1 else 0
            group.forEachIndexed { index, offer ->
                OfferRow(offer, now.today, joinedShape(index, count)) {
                    if (offer.set) {
                        doors.open(WirdEditRoute(offer.kind, offer.surah))
                    } else {
                        chosen = offer.template
                    }
                }
            }
            if (hifz) {
                HifzRow(
                    stringResource(Res.string.wird_hifz),
                    stringResource(Res.string.wird_start_hifz),
                    onClick = doors.hifz,
                    shape = joinedShape(count - 1, count),
                    leading = { IconTile(Res.drawable.ic_pages_map) },
                )
            }
        }
    }
    val close = { chosen = null }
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

@Composable
private fun OfferRow(
    offer: WirdOffer,
    today: Int,
    shape: Shape,
    onClick: () -> Unit,
) {
    HifzRow(
        offer.template.title(),
        offer.template.line(today),
        onClick = onClick,
        shape = shape,
        leading = { IconTile(offer.template.icon, mirrored = offer.kind == WirdKind.TAFSIR) },
        trailing = {
            Icon(
                painterResource(if (offer.set) Res.drawable.ic_check else Res.drawable.ic_add),
                // The sign alone would leave the difference to the eye.
                if (offer.set) stringResource(Res.string.wird_offer_set) else null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
    )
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
    WirdSheetFrame(offer.template.title(), offer.template.line(now.today), close) {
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
        outlook.note()?.let { Quiet(it) }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(stringResource(Res.string.wird_begin), begin, Modifier.weight(1f).fillMaxHeight())
            SecondaryButton(stringResource(Res.string.wird_customize), customize, Modifier.fillMaxHeight())
        }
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

/** «كل يوم», «يوم الجمعة», «السبت، الاثنين». */
@Composable
internal fun daysText(weekdays: Set<Int>): String =
    when (weekdays.size) {
        DAYS_IN_WEEK -> stringResource(Res.string.wird_every_day)
        1 -> stringResource(Res.string.wird_on_day, stringResource(WeekdayNames[weekdays.single()]))
        else -> WeekFromSaturday.filter { it in weekdays }.map { stringResource(WeekdayNames[it]) }.joinToString("، ")
    }

@Composable
private fun WirdTemplate.title(): String {
    val surah = surah
    return if (surah != null) {
        surahTitle(surah)
    } else {
        stringResource(
            when (this) {
                WirdTemplate.QUARTER -> Res.string.wird_offer_quarter
                WirdTemplate.PAGES -> Res.string.wird_offer_pages
                WirdTemplate.OPEN -> Res.string.wird_offer_open
                WirdTemplate.MONTH -> Res.string.wird_offer_month
                WirdTemplate.PRAYERS -> Res.string.wird_offer_prayers
                WirdTemplate.YEAR -> Res.string.wird_offer_year
                WirdTemplate.RAMADAN -> Res.string.wird_offer_ramadan
                else -> Res.string.wird_offer_tafsir
            },
        )
    }
}

@Composable
private fun WirdTemplate.line(today: Int): String =
    when (this) {
        WirdTemplate.QUARTER, WirdTemplate.PAGES, WirdTemplate.TAFSIR -> {
            stringResource(Res.string.wird_every_day)
        }

        WirdTemplate.OPEN -> {
            stringResource(Res.string.wird_offer_open_line)
        }

        WirdTemplate.MONTH -> {
            stringResource(Res.string.wird_offer_month_line)
        }

        WirdTemplate.PRAYERS -> {
            stringResource(Res.string.wird_offer_prayers_line)
        }

        WirdTemplate.YEAR -> {
            stringResource(Res.string.wird_offer_year_line)
        }

        WirdTemplate.RAMADAN -> {
            val days = remember(today) { nextRamadan(today) }
            stringResource(Res.string.wird_from_to, dateText(days.first, today), dateText(days.last, today))
        }

        WirdTemplate.KAHF -> {
            stringResource(Res.string.wird_offer_kahf_line)
        }

        WirdTemplate.MULK -> {
            stringResource(Res.string.wird_offer_mulk_line)
        }

        WirdTemplate.BAQARAH -> {
            stringResource(Res.string.wird_offer_baqarah_line)
        }
    }

private val WirdTemplate.icon: DrawableResource
    get() =
        when (this) {
            WirdTemplate.PAGES -> Res.drawable.ic_copy
            WirdTemplate.OPEN -> Res.drawable.ic_star
            WirdTemplate.PRAYERS -> Res.drawable.ic_sun_noon
            WirdTemplate.YEAR -> Res.drawable.ic_refresh
            WirdTemplate.RAMADAN, WirdTemplate.MULK -> Res.drawable.ic_moon
            WirdTemplate.KAHF -> Res.drawable.ic_sun_dawn
            else -> kind.icon
        }

/** The reading first: it is the one most begin with, and the khatma counts on top of it. */
private val Groups =
    listOf(
        Res.string.wird_group_reading to WirdKind.READING,
        Res.string.wird_group_khatma to WirdKind.KHATMA,
        Res.string.wird_group_surahs to WirdKind.SURAH,
        Res.string.wird_group_more to WirdKind.TAFSIR,
    )
