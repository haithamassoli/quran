package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.prayerPages
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.Hint
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.WeekdayLetters
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_by_prayer
import com.haithamassoli.aywabayan.ui.resources.wird_done
import com.haithamassoli.aywabayan.ui.resources.wird_due
import com.haithamassoli.aywabayan.ui.resources.wird_legend_done
import com.haithamassoli.aywabayan.ui.resources.wird_legend_missed
import com.haithamassoli.aywabayan.ui.resources.wird_legend_part
import com.haithamassoli.aywabayan.ui.resources.wird_not_begun
import com.haithamassoli.aywabayan.ui.resources.wird_of_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_offer_open
import com.haithamassoli.aywabayan.ui.resources.wird_open
import com.haithamassoli.aywabayan.ui.resources.wird_open_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_open_pages
import com.haithamassoli.aywabayan.ui.resources.wird_pause
import com.haithamassoli.aywabayan.ui.resources.wird_rest
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The first wird of today, large, over its week, which stands beside it where the window is wide. */
@Composable
internal fun WirdHero(
    now: WirdShown,
    main: WirdStand,
    open: (WirdSheet) -> Unit,
) {
    val shape = LocalWindowShape.current
    val ring = if (shape.sideways) LowHeroRing else HeroRing
    RoundCard {
        Column(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                WirdRing(main.share, Modifier.size(ring))
                HeroText(main, ring)
            }
            // A guide and nothing more: the day asks for the whole of it, whenever it is read.
            prayerPages(main.target)?.takeIf { main.pending && main.pages && main.kind != WirdKind.SURAH }?.let {
                Hint(stringResource(Res.string.wird_by_prayer, counted(it, formsAfter(pages = true))))
            }
            if (!shape.wide) WirdWeek(now, main.one, open)
        }
    }
}

/** The ring does not grow with the text of the system, so what is inside it grows only as far as there is room. */
@Composable
private fun HeroText(
    main: WirdStand,
    ring: Dp,
) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, MOST_SCALE))) {
        Column(
            Modifier.width(ring * HERO_TEXT).semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                main.one.name(),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMediumEmphasized,
                textAlign = TextAlign.Center,
            )
            val none = main.value == 0
            val style = MaterialTheme.typography.run { if (none) headlineMediumEmphasized else displayLargeEmphasized }
            Text(
                if (none) main.unread() else main.value.toArabicIndicDigits(),
                style = style,
                textAlign = TextAlign.Center,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = style.fontSize),
            )
            (if (none) main.asked() else main.detail())?.let {
                Text(
                    it,
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** What stands in place of a zero, which in this font is a small dot that nobody reads as a number. */
@Composable
internal fun WirdStand.unread(): String =
    if (state == WirdState.DONE || state == WirdState.REST) detail() else stringResource(Res.string.wird_not_begun)

/** What stands under [unread]: how much is asked for, where something is. */
@Composable
private fun WirdStand.asked(): String? =
    when (state) {
        WirdState.DONE, WirdState.REST -> null
        WirdState.OPEN -> stringResource(Res.string.wird_offer_open)
        else -> counted(target, formsOf(pages))
    }

/** What stands under the number: what it is of, or why it is of nothing. */
@Composable
internal fun WirdStand.detail(): String =
    when (state) {
        WirdState.DONE -> {
            stringResource(Res.string.wird_done)
        }

        WirdState.REST -> {
            stringResource(Res.string.wird_rest)
        }

        WirdState.OPEN -> {
            stringResource(if (pages) Res.string.wird_open_pages else Res.string.wird_open_minutes)
        }

        else -> {
            stringResource(Res.string.wird_of_minutes, counted(target, formsAfter(pages)))
        }
    }

/** From Saturday to Friday. A day that has come opens what was read on it. */
@Composable
internal fun WirdWeek(
    now: WirdShown,
    one: WirdOne,
    open: (WirdSheet) -> Unit,
) {
    val first = weekStart(now.today)
    Row(Modifier.fillMaxWidth()) {
        for (day in first until first + DAYS_IN_WEEK) {
            val stand = remember(now, day) { wirdOn(now.record, day, now.today).stands.find { it.one == one } }
            val name = stringResource(WeekdayNames[weekdayOf(day)])
            val said = stand?.state?.said?.let { stringResource(it) }
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = day <= now.today) { open(WirdSheet.Day(day)) }
                    .padding(vertical = 6.dp)
                    .clearAndSetSemantics { contentDescription = spoken(name, said) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DayMark(stand)
                val today = day == now.today
                Text(
                    stringResource(WeekdayLetters[weekdayOf(day)]),
                    color = with(AyWaBayanThemeTokens.colors) { if (today) text else secondaryText },
                    style = MaterialTheme.typography.run { if (today) labelLargeEmphasized else labelLarge },
                )
            }
        }
    }
}

/** `null` on a day that asks nothing, before the wird or after today. */
internal val WirdState.said: StringResource?
    get() =
        when (this) {
            WirdState.DONE -> Res.string.wird_legend_done
            WirdState.PART -> Res.string.wird_legend_part
            WirdState.MISSED -> Res.string.wird_legend_missed
            WirdState.PAUSED -> Res.string.wird_pause
            WirdState.DUE -> Res.string.wird_due
            WirdState.OPEN -> Res.string.wird_open
            WirdState.REST -> Res.string.wird_rest
            WirdState.NONE -> null
        }

/** A day and what is said of it, where something is. */
internal fun spoken(
    name: String,
    said: String?,
): String = if (said == null) name else "$name، $said"

private val HeroRing = 220.dp

/** A phone on its side shows the whole of it without scrolling. */
private val LowHeroRing = 188.dp
private const val HERO_TEXT = 0.62f
private const val MOST_SCALE = 1.15f
