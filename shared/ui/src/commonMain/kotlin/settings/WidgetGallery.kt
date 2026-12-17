package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.reminders.PrayerTime
import com.haithamassoli.aywabayan.ui.reminders.ReminderDay
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.SECOND_MILLIS
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.reminders.displayNumber
import com.haithamassoli.aywabayan.ui.reminders.widgetClock
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_moon
import com.haithamassoli.aywabayan.ui.resources.ic_star
import com.haithamassoli.aywabayan.ui.resources.ic_widget_rosette
import com.haithamassoli.aywabayan.ui.resources.reminders_counter
import com.haithamassoli.aywabayan.ui.resources.reminders_dhikr_widget
import com.haithamassoli.aywabayan.ui.resources.reminders_dua
import com.haithamassoli.aywabayan.ui.resources.reminders_tomorrow
import com.haithamassoli.aywabayan.ui.resources.widgets_clock
import com.haithamassoli.aywabayan.ui.resources.widgets_countdown
import com.haithamassoli.aywabayan.ui.resources.widgets_gallery
import com.haithamassoli.aywabayan.ui.resources.widgets_increment
import com.haithamassoli.aywabayan.ui.resources.widgets_next
import com.haithamassoli.aywabayan.ui.resources.widgets_progress
import com.haithamassoli.aywabayan.ui.resources.widgets_round
import com.haithamassoli.aywabayan.ui.resources.widgets_subhan
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** A live sample of each widget, also usable without adding anything to the home screen. */
@Composable
internal fun WidgetGallery(
    settings: ReminderSettings,
    today: ReminderDay,
    next: PrayerTime,
    openLocation: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.widgets_gallery),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            LocationButton(settings, openLocation)
        }
        WidgetFrame {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val prayer =
                    if (next in today.prayers) {
                        next.name
                    } else {
                        stringResource(Res.string.reminders_tomorrow, next.name)
                    }
                Text(
                    stringResource(Res.string.widgets_next, today.city, prayer, next.time),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
                if (settings.liveWidget) LiveClock(today.zone, next.atMillis)
                PrayerTimes(today, next)
            }
        }
        TasbihPreview()
        QuotePreview(Res.string.reminders_dhikr_widget, Res.drawable.ic_star, today.dhikr)
        QuotePreview(Res.string.reminders_dua, Res.drawable.ic_moon, today.dua)
    }
}

@Composable
private fun WidgetFrame(content: @Composable () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.14f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 104.dp)
                .background(Brush.linearGradient(listOf(Color.Transparent, accent.copy(alpha = 0.07f)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(Res.drawable.ic_widget_rosette),
                null,
                Modifier.align(Alignment.TopStart).offset(x = (-26).dp, y = (-32).dp).size(108.dp),
                tint = accent.copy(alpha = 0.09f),
            )
            Box(Modifier.padding(16.dp)) { content() }
        }
    }
}

@Composable
private fun QuotePreview(
    title: StringResource,
    icon: DrawableResource,
    quote: String,
) {
    WidgetFrame {
        Column(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val accent = MaterialTheme.colorScheme.primary
                Icon(painterResource(icon), null, Modifier.size(16.dp), tint = accent)
                Text(stringResource(title), style = MaterialTheme.typography.labelLarge, color = accent)
            }
            Text(quote, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun TasbihPreview() {
    val progress by Reminders.tasbih.state.collectAsStateWithLifecycle()
    val type = MaterialTheme.typography
    val accent = MaterialTheme.colorScheme.primary
    WidgetFrame {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(stringResource(Res.string.reminders_counter), style = type.labelLarge, color = accent)
                Text(stringResource(Res.string.widgets_subhan), style = type.titleMediumEmphasized)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        stringResource(Res.string.widgets_round, progress.round.displayNumber()),
                        style = type.bodyMedium,
                    )
                    Text(
                        stringResource(Res.string.widgets_progress, progress.count.displayNumber()).displayDigits(),
                        style = type.titleSmallEmphasized,
                    )
                }
                LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.fillMaxWidth())
            }
            FilledTonalIconButton(
                onClick = Reminders.tasbih.increment,
                modifier = Modifier.size(64.dp),
            ) {
                Icon(
                    painterResource(Res.drawable.ic_add),
                    stringResource(Res.string.widgets_increment),
                    Modifier.size(32.dp),
                )
            }
        }
    }
}

/** Keep the ticking state inside this label. Scrolling it out of view or leaving the app cancels the timer. */
@Composable
private fun LiveClock(
    zoneId: String,
    next: Long,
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
    val label = if (Reminders.isIos) Res.string.widgets_countdown else Res.string.widgets_clock
    Text(
        stringResource(label, widgetClock(now, next, zone, Reminders.isIos)),
        Modifier.onVisibilityChanged { visible = it },
        style = MaterialTheme.typography.labelLarge,
    )
}
