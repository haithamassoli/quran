package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.reminders.PrayerTime
import com.haithamassoli.aywabayan.ui.reminders.ReminderDay
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.SECOND_MILLIS
import com.haithamassoli.aywabayan.ui.reminders.displayNumber
import com.haithamassoli.aywabayan.ui.reminders.widgetClock
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_dua
import com.haithamassoli.aywabayan.ui.resources.ic_moon
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_sun_afternoon
import com.haithamassoli.aywabayan.ui.resources.ic_sun_dawn
import com.haithamassoli.aywabayan.ui.resources.ic_sun_noon
import com.haithamassoli.aywabayan.ui.resources.ic_sun_set
import com.haithamassoli.aywabayan.ui.resources.reminders_counter
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_widget
import com.haithamassoli.aywabayan.ui.resources.reminders_dua
import com.haithamassoli.aywabayan.ui.resources.widgets_countdown
import com.haithamassoli.aywabayan.ui.resources.widgets_gallery
import com.haithamassoli.aywabayan.ui.resources.widgets_gallery_hint
import com.haithamassoli.aywabayan.ui.resources.widgets_increment
import com.haithamassoli.aywabayan.ui.resources.widgets_lock_screen
import com.haithamassoli.aywabayan.ui.resources.widgets_next_prayer
import com.haithamassoli.aywabayan.ui.resources.widgets_prayer
import com.haithamassoli.aywabayan.ui.resources.widgets_round
import com.haithamassoli.aywabayan.ui.resources.widgets_subhan
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/**
 * Every widget as it looks on the home screen, with the reader's own times, bookmarks and wird where there are some.
 * The pictures live here only, so the reader knows what a widget is before placing it.
 */
@Composable
internal fun WidgetGallery(
    settings: ReminderSettings,
    today: ReminderDay,
    next: PrayerTime,
    openLocation: () -> Unit,
) {
    val adder = rememberWidgetAdder()
    val palette = rememberWidgetPalette()
    Setting(SettingId.WIDGETS) { PrayerWidgets(settings, today, next, adder, palette, openLocation) }
    Setting(SettingId.READING_WIDGETS) { ReadingWidgets(adder, palette) }
    Setting(SettingId.PLAYER_WIDGETS) { PlayerWidgets(adder) }
}

/** Two widgets beside each other where the page is wide enough, as on a tablet. */
@Composable
internal fun Samples(content: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) { content() }
}

@Composable
private fun PrayerWidgets(
    settings: ReminderSettings,
    today: ReminderDay,
    next: PrayerTime,
    adder: WidgetAdder,
    palette: WidgetPalette,
    openLocation: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        GalleryHeader(settings, openLocation)
        // The next prayer is one of today's, or tomorrow's Fajr in the place of today's.
        val index = today.prayers.indexOf(next).coerceAtLeast(0)
        Samples {
            WideSample(HomeWidget.PRAYER, Res.string.widgets_prayer, adder, 176.dp, palette.panel) {
                PrayerPicture(settings, today, next, index, palette)
            }
            SmallWidgets(settings, today, next, index, adder, palette)
            WideSample(HomeWidget.DHIKR, Res.string.reminders_dhikr_widget, adder, QuoteHeight, palette.secondary) {
                QuotePicture(
                    Res.string.reminders_dhikr_widget,
                    Res.drawable.ic_star,
                    today.dhikr,
                    palette.secondary,
                    palette.onSecondary,
                    palette.decorAlpha,
                )
            }
            WideSample(HomeWidget.DUA, Res.string.reminders_dua, adder, QuoteHeight, palette.tertiary) {
                QuotePicture(
                    Res.string.reminders_dua,
                    Res.drawable.ic_dua,
                    today.dua,
                    palette.tertiary,
                    palette.onTertiary,
                    palette.decorAlpha,
                )
            }
        }
    }
}

/** What the pictures below are, and the place their times are for. */
@Composable
private fun GalleryHeader(
    settings: ReminderSettings,
    openLocation: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.widgets_gallery),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMediumEmphasized.asHeading(),
            )
            Text(
                stringResource(Res.string.widgets_gallery_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LocationButton(settings, openLocation)
    }
}

@Composable
private fun SmallWidgets(
    settings: ReminderSettings,
    today: ReminderDay,
    next: PrayerTime,
    index: Int,
    adder: WidgetAdder,
    palette: WidgetPalette,
) {
    Row(
        Modifier.widthIn(max = WideWidth).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SmallSample(
            HomeWidget.NEXT_PRAYER,
            Res.string.widgets_next_prayer,
            adder,
            if (Reminders.isIos) LockScreen else palette.primary,
            Modifier.weight(1f),
            if (Reminders.isIos) Res.string.widgets_lock_screen else null,
        ) {
            if (Reminders.isIos) {
                LockScreenPicture(settings, today, next)
            } else {
                NextPrayerPicture(today, next, index, palette)
            }
        }
        SmallSample(
            HomeWidget.TASBIH,
            Res.string.reminders_counter,
            adder,
            palette.panel,
            Modifier.weight(1f),
        ) { TasbihPicture(palette) }
        // Without the tasbih the other one keeps its half of the row.
        if (!HomeWidget.TASBIH.offered) Spacer(Modifier.weight(1f))
    }
}

/** The sun or the moon as it stands at each prayer. */
private val PrayerIcons =
    listOf(
        Res.drawable.ic_sun_dawn,
        Res.drawable.ic_sun_noon,
        Res.drawable.ic_sun_afternoon,
        Res.drawable.ic_sun_set,
        Res.drawable.ic_moon,
    )

/** The next prayer over the five of the day, where it has a pill of its own. */
@Composable
private fun PrayerPicture(
    settings: ReminderSettings,
    today: ReminderDay,
    next: PrayerTime,
    index: Int,
    palette: WidgetPalette,
) {
    Column(Modifier.fillMaxSize().padding(WidgetPadding), verticalArrangement = Arrangement.spacedBy(WidgetGap)) {
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(palette.primary, WidgetTile)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WidgetBadge(PrayerIcons[index], palette.accent, palette.onAccent, 50.dp)
            Column(Modifier.weight(1f)) {
                val place = "${today.city} · ${stringResource(Res.string.widgets_next_prayer)}"
                WidgetText(place, palette.onPrimary, 12.sp, bold = false)
                WidgetText(next.name, palette.onPrimary, 22.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                val clock = @Composable { LiveClock(today.zone, next.atMillis, palette.onPrimary, 12.sp) }
                // iOS writes what is left under the time, Android the hour of the place over it.
                if (settings.liveWidget && !Reminders.isIos) clock()
                WidgetText(next.time, palette.onPrimary, 22.sp)
                if (settings.liveWidget && Reminders.isIos) clock()
            }
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(WidgetGap)) {
            today.prayers.forEachIndexed { cell, prayer ->
                val upcoming = cell == index
                val color = if (upcoming) palette.onAccent else palette.text
                val shape =
                    if (upcoming) CircleShape else connectedTile(cell == 0, cell == today.prayers.lastIndex)
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (upcoming) palette.accent else palette.tile, shape)
                        .padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    WidgetText(prayer.name, color, 13.sp, bold = false, centered = true)
                    WidgetText((if (upcoming) next else prayer).time, color, 13.sp, centered = true)
                }
            }
        }
    }
}

/** On Android's home screen, always with its countdown. */
@Composable
private fun NextPrayerPicture(
    today: ReminderDay,
    next: PrayerTime,
    index: Int,
    palette: WidgetPalette,
) {
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetBadge(PrayerIcons[index], palette.accent, palette.onAccent)
            val place = "${stringResource(Res.string.widgets_next_prayer)}\n${today.city}"
            WidgetText(place, palette.onPrimary, 12.sp, bold = false, lines = 2)
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            FittedText(next.name, palette.onPrimary, 34.sp, lines = 1)
        }
        WidgetText(next.time, palette.onPrimary, 18.sp, Modifier.padding(bottom = 6.dp))
        Box(
            Modifier.fillMaxWidth().height(34.dp).background(palette.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) { LiveClock(today.zone, next.atMillis, palette.onAccent, 14.sp, left = true) }
    }
}

/** A night sky, for the wallpaper that iOS draws its Lock Screen widgets on, in white. */
private val LockScreen = Color(0xFF26324A)
private val LockScreenShade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)))

/**
 * The rectangle and the circle of the Lock Screen, where iOS has «الصلاة القادمة». The ring fills from the prayer before
 * to this one.
 */
@Composable
private fun LockScreenPicture(
    settings: ReminderSettings,
    today: ReminderDay,
    next: PrayerTime,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(LockScreenShade)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            WidgetText(
                stringResource(Res.string.widgets_next_prayer) + " · " + today.city,
                Color.White,
                11.sp,
                bold = false,
            )
            WidgetText("${next.name} ${next.time}", Color.White, 16.sp)
            if (settings.liveWidget) LiveClock(today.zone, next.atMillis, Color.White, 13.sp)
        }
        Box(
            Modifier.size(64.dp).background(Color.White.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (settings.liveWidget) {
                val before = today.prayers.lastOrNull { it.atMillis < next.atMillis }?.atMillis ?: today.startMillis
                val gone = remember(next) { Clock.System.now().toEpochMilliseconds() - before }
                CircularProgressIndicator(
                    progress = { gone.toFloat() / (next.atMillis - before) },
                    modifier = Modifier.fillMaxSize(),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f),
                    strokeWidth = 5.dp,
                    gapSize = 0.dp,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WidgetText(next.name, Color.White, 11.sp, centered = true)
                WidgetText(next.time, Color.White, 10.sp, bold = false, centered = true)
            }
        }
    }
}

@Composable
private fun QuotePicture(
    title: StringResource,
    icon: DrawableResource,
    quote: String,
    color: Color,
    onColor: Color,
    decorAlpha: Float,
) {
    Box(Modifier.fillMaxSize()) {
        WidgetDecor(onColor, decorAlpha)
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WidgetBadge(icon, onColor, color, 36.dp)
                WidgetText(stringResource(title), onColor, 14.sp)
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                FittedText(quote, onColor, 26.sp, Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

/** It counts here as it does on the home screen: both share one count. */
@Composable
private fun TasbihPicture(palette: WidgetPalette) {
    val progress by Reminders.tasbih.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(WidgetPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            WidgetBeads(progress.count, palette, Modifier.fillMaxSize())
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WidgetText(progress.count.displayNumber(), palette.text, 28.sp, centered = true)
                val round = stringResource(Res.string.widgets_round, progress.round.displayNumber())
                WidgetText(round, palette.secondaryText, 11.sp, bold = false, centered = true)
            }
        }
        val increment = stringResource(Res.string.widgets_increment)
        Surface(
            onClick = Reminders.tasbih.increment,
            modifier = Modifier.fillMaxWidth().height(48.dp).semantics { contentDescription = increment },
            shape = WidgetTile,
            color = palette.accent,
            contentColor = palette.onAccent,
        ) {
            Row(
                // The button is named by what it does.
                Modifier.clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            ) {
                Icon(painterResource(Res.drawable.ic_add), null, Modifier.size(22.dp))
                WidgetText(stringResource(Res.string.widgets_subhan), palette.onAccent, 15.sp, centered = true)
            }
        }
    }
}

/**
 * The time in the place, or on iOS what is left until [next]; with [left] it is «بعد …» on both. The ticking state stays inside this label:
 * scrolling it out of view or leaving the app cancels the timer.
 */
@Composable
private fun LiveClock(
    zoneId: String,
    next: Long,
    color: Color,
    size: TextUnit,
    left: Boolean = false,
) {
    val zone = remember(zoneId) { TimeZone.of(zoneId) }
    val owner = LocalLifecycleOwner.current
    var visible by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(visible, owner) {
        if (visible) {
            owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    now = Clock.System.now().toEpochMilliseconds()
                    delay(SECOND_MILLIS - now.mod(SECOND_MILLIS))
                }
            }
        }
    }
    val time = widgetClock(now, next, zone, countdown = left || Reminders.isIos)
    WidgetText(
        if (left) stringResource(Res.string.widgets_countdown, time) else time,
        color,
        size,
        Modifier.onVisibilityChanged { visible = it },
        bold = left,
    )
}

private val QuoteHeight = 140.dp
