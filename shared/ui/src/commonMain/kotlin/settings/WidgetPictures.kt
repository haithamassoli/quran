package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.reminders.ReminderDigits
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_dua
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.reminders_counter
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_widget
import com.haithamassoli.aywabayan.ui.resources.reminders_dua
import com.haithamassoli.aywabayan.ui.resources.widgets_ayah
import com.haithamassoli.aywabayan.ui.resources.widgets_bookmarks
import com.haithamassoli.aywabayan.ui.resources.widgets_next_prayer
import com.haithamassoli.aywabayan.ui.resources.widgets_player_bar
import com.haithamassoli.aywabayan.ui.resources.widgets_player_cover
import com.haithamassoli.aywabayan.ui.resources.widgets_player_stage
import com.haithamassoli.aywabayan.ui.resources.widgets_prayer
import com.haithamassoli.aywabayan.ui.resources.widgets_wird
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import com.haithamassoli.aywabayan.ui.widgets.hasDigits
import org.jetbrains.compose.resources.StringResource

/**
 * [widget] as it looks on the home screen, in the look the reader gave it: in the gallery, where [onClick] opens its
 * sheet, and in the sheet itself, where it follows every choice at once.
 */
@Composable
internal fun HomeWidgetPicture(
    widget: HomeWidget,
    days: PrayerDays,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val palette = rememberWidgetPalette(widget)
    val saved by WidgetLooks.state.collectAsStateWithLifecycle()
    val look = saved.of(widget)
    val seeThrough = if (WidgetLooks.host?.transparency == true) look.transparency else 0
    val ground = widget.ground(palette).let { it.copy(alpha = it.alpha * (100 - seeThrough) / 100) }
    val western = if (widget.hasDigits) look.western ?: ReminderDigits.western else null
    CompositionLocalProvider(LocalWidgetDigits provides western) {
        WidgetPicture(ground, modifier.height(widget.pictureHeight), onClick) { Contents(widget, days, palette) }
    }
}

@Composable
private fun Contents(
    widget: HomeWidget,
    days: PrayerDays,
    palette: WidgetPalette,
) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    when (widget) {
        HomeWidget.PRAYER -> {
            PrayerPicture(settings, days.today, days.next, palette)
        }

        HomeWidget.NEXT_PRAYER -> {
            if (Reminders.isIos) {
                LockScreenPicture(settings, days.today, days.next)
            } else {
                NextPrayerPicture(days.today, days.next, palette)
            }
        }

        HomeWidget.DHIKR -> {
            QuotePicture(
                widget.title,
                Res.drawable.ic_star,
                days.today.dhikr,
                palette.secondary,
                palette.onSecondary,
                palette.decorAlpha,
            )
        }

        HomeWidget.DUA -> {
            QuotePicture(
                widget.title,
                Res.drawable.ic_dua,
                days.today.dua,
                palette.tertiary,
                palette.onTertiary,
                palette.decorAlpha,
            )
        }

        HomeWidget.TASBIH -> {
            TasbihPicture(palette)
        }

        HomeWidget.BOOKMARKS -> {
            BookmarksPicture(palette)
        }

        HomeWidget.WIRD -> {
            WirdPicture(palette)
        }

        HomeWidget.DAILY_WIRD -> {
            DailyWirdPicture(palette)
        }

        HomeWidget.AYAH -> {
            AyahPicture(palette)
        }

        HomeWidget.LISTENING_COVER -> {
            CoverPicture()
        }

        HomeWidget.LISTENING_BAR -> {
            BarPicture()
        }

        HomeWidget.LISTENING_STAGE -> {
            StagePicture()
        }
    }
}

/** What a widget fills its panel with; the texts of the day and the next prayer lie on an accent's container. */
private fun HomeWidget.ground(palette: WidgetPalette): Color =
    when (this) {
        HomeWidget.NEXT_PRAYER -> if (Reminders.isIos) LockScreen else palette.primary
        HomeWidget.DHIKR -> palette.secondary
        HomeWidget.DUA -> palette.tertiary
        HomeWidget.LISTENING_COVER, HomeWidget.LISTENING_BAR, HomeWidget.LISTENING_STAGE -> PlayerGround
        else -> palette.panel
    }

/** Half as wide as the others, two cells of a home screen. */
internal val HomeWidget.isSmall: Boolean
    get() = this == HomeWidget.NEXT_PRAYER || this == HomeWidget.TASBIH || this == HomeWidget.LISTENING_COVER

private val HomeWidget.pictureHeight: Dp
    get() =
        when (this) {
            HomeWidget.DHIKR, HomeWidget.DUA -> 140.dp
            HomeWidget.BOOKMARKS -> 152.dp
            HomeWidget.WIRD -> 168.dp
            HomeWidget.PRAYER, HomeWidget.NEXT_PRAYER, HomeWidget.TASBIH, HomeWidget.LISTENING_COVER -> 176.dp
            HomeWidget.DAILY_WIRD, HomeWidget.AYAH, HomeWidget.LISTENING_BAR -> 188.dp
            HomeWidget.LISTENING_STAGE -> 348.dp
        }

/** What the app calls a widget, which is not always its name in the system's picker (`pickerName`). */
internal val HomeWidget.title: StringResource
    get() =
        when (this) {
            HomeWidget.PRAYER -> Res.string.widgets_prayer
            HomeWidget.NEXT_PRAYER -> Res.string.widgets_next_prayer
            HomeWidget.DHIKR -> Res.string.reminders_dhikr_widget
            HomeWidget.DUA -> Res.string.reminders_dua
            HomeWidget.TASBIH -> Res.string.reminders_counter
            HomeWidget.BOOKMARKS -> Res.string.widgets_bookmarks
            HomeWidget.WIRD -> Res.string.widgets_wird
            HomeWidget.DAILY_WIRD -> Res.string.wird_title
            HomeWidget.AYAH -> Res.string.widgets_ayah
            HomeWidget.LISTENING_COVER -> Res.string.widgets_player_cover
            HomeWidget.LISTENING_BAR -> Res.string.widgets_player_bar
            HomeWidget.LISTENING_STAGE -> Res.string.widgets_player_stage
        }
