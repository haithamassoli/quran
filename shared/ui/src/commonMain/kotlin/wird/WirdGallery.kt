package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzTemplate
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdOffer
import com.haithamassoli.aywabayan.core.wird.WirdTemplate
import com.haithamassoli.aywabayan.core.wird.nextRamadan
import com.haithamassoli.aywabayan.core.wird.offers
import com.haithamassoli.aywabayan.ui.designsystem.components.IconTile
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SecondaryButton
import com.haithamassoli.aywabayan.ui.designsystem.components.SectionTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.joinedShape
import com.haithamassoli.aywabayan.ui.designsystem.dateText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.HifzPanes
import com.haithamassoli.aywabayan.ui.hifz.HifzScaffold
import com.haithamassoli.aywabayan.ui.hifz.WeekFromSaturday
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.navigation.WirdCustomRoute
import com.haithamassoli.aywabayan.ui.navigation.WirdEditRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_copy
import com.haithamassoli.aywabayan.ui.resources.ic_moon
import com.haithamassoli.aywabayan.ui.resources.ic_refresh
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_sun_dawn
import com.haithamassoli.aywabayan.ui.resources.ic_sun_noon
import com.haithamassoli.aywabayan.ui.resources.wird_add_more
import com.haithamassoli.aywabayan.ui.resources.wird_custom
import com.haithamassoli.aywabayan.ui.resources.wird_every_day
import com.haithamassoli.aywabayan.ui.resources.wird_from_to
import com.haithamassoli.aywabayan.ui.resources.wird_group_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_group_reading
import com.haithamassoli.aywabayan.ui.resources.wird_group_surahs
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
import com.haithamassoli.aywabayan.ui.resources.wird_start_hint
import com.haithamassoli.aywabayan.ui.resources.wird_start_title
import com.haithamassoli.aywabayan.ui.resources.wird_tafsir
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.DrawableResource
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
    val title = stringResource(Res.string.wird_add_more)
    if (now == null) {
        HifzScaffold(title, doors.back) {}
    } else {
        WirdGalleryScreen(title, now, { viewModel.send(it, doors.made) }, { viewModel.aim(it, doors.aimed) }, doors)
    }
}

/** The ready wirds as a screen of their own, under [lead]. */
@Composable
internal fun WirdGalleryScreen(
    title: String,
    now: WirdShown,
    send: (WirdCommand) -> Unit,
    aim: (HifzPlan) -> Unit,
    doors: WirdDoors,
    lead: @Composable () -> Unit = {},
) {
    var chosen by rememberSerializable { mutableStateOf<GalleryChoice?>(null) }
    HifzPanes(
        title,
        doors.back,
        foot = { CustomWird(doors) },
        first = {
            lead()
            WirdGallery(now, doors, second = false) { chosen = it }
        },
        second = { WirdGallery(now, doors, second = true) { chosen = it } },
    )
    Chosen(now, chosen, send, aim, doors) { chosen = null }
}

/** The one ready wird, or target of «حفظي», whose preview is open. */
@Serializable
internal data class GalleryChoice(
    val wird: WirdTemplate? = null,
    val hifz: HifzTemplate? = null,
)

@Composable
internal fun Chosen(
    now: WirdShown,
    chosen: GalleryChoice?,
    send: (WirdCommand) -> Unit,
    aim: (HifzPlan) -> Unit,
    doors: WirdDoors,
    close: () -> Unit,
) {
    ChosenWird(now, chosen?.wird, send, doors, close)
    ChosenHifz(now, chosen?.hifz, aim, doors, close)
}

/** What a reader without a wird sees of «وردي». */
@Composable
internal fun WirdStart() {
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
 * The ready wirds by what they are read for, in two parts: the [second] is under the first, or beside it. One tap shows
 * what a wird comes to ([choose]) and a second begins it; one the reader has already opens where it is changed. The
 * targets of «حفظي» come first.
 */
@Composable
internal fun ColumnScope.WirdGallery(
    now: WirdShown,
    doors: WirdDoors,
    second: Boolean,
    choose: (GalleryChoice) -> Unit,
) {
    if (!second) HifzOffers(now, doors) { choose(GalleryChoice(hifz = it)) }
    val offers = remember(now) { now.record.offers(now.today) }
    for ((title, kind) in if (second) Groups.drop(GROUPS_FIRST) else Groups.take(GROUPS_FIRST)) {
        val group = offers.filter { it.kind == kind }
        SectionTitle(title)
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            group.forEachIndexed { index, offer ->
                OfferRow(offer, now.today, joinedShape(index, group.size)) {
                    if (offer.set) {
                        doors.open(WirdEditRoute(offer.kind, offer.surah))
                    } else {
                        choose(GalleryChoice(wird = offer.template))
                    }
                }
            }
        }
    }
}

@Composable
private fun OfferRow(
    offer: WirdOffer,
    today: Int,
    shape: Shape,
    onClick: () -> Unit,
) {
    RoundRow(
        offer.template.title(),
        offer.template.line(today),
        onClick = onClick,
        shape = shape,
        leading = { IconTile(offer.template.icon, mirrored = offer.kind == WirdKind.TAFSIR) },
        trailing = { OfferMark(offer.set) },
    )
}

/** Whether the reader has it, or a tap adds it. */
@Composable
internal fun OfferMark(set: Boolean) {
    Icon(
        painterResource(if (set) Res.drawable.ic_check else Res.drawable.ic_add),
        // The sign alone would leave the difference to the eye.
        if (set) stringResource(Res.string.wird_offer_set) else null,
        tint = MaterialTheme.colorScheme.primary,
    )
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
internal fun WirdTemplate.title(): String {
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
internal fun WirdTemplate.line(today: Int): String =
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
        Res.string.wird_tafsir to WirdKind.TAFSIR,
    )

/** Of [Groups], those of the first part: with the targets of «حفظي» over them, about half of the rows. */
private const val GROUPS_FIRST = 1
