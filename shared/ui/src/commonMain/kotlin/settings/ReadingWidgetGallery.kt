package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkIcon
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.bookmark
import com.haithamassoli.aywabayan.ui.hifz.rememberLocalDay
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.widgets_ayah
import com.haithamassoli.aywabayan.ui.resources.widgets_bookmarks
import com.haithamassoli.aywabayan.ui.resources.widgets_bookmarks_empty
import com.haithamassoli.aywabayan.ui.resources.widgets_reading
import com.haithamassoli.aywabayan.ui.resources.widgets_wird
import com.haithamassoli.aywabayan.ui.resources.widgets_wird_begin
import com.haithamassoli.aywabayan.ui.resources.wird_start_title
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.widgets.BookmarkCard
import com.haithamassoli.aywabayan.ui.widgets.DailyAyah
import com.haithamassoli.aywabayan.ui.widgets.WirdDay
import com.haithamassoli.aywabayan.ui.widgets.ayahOf
import com.haithamassoli.aywabayan.ui.widgets.cards
import com.haithamassoli.aywabayan.ui.widgets.dailyAyah
import com.haithamassoli.aywabayan.ui.widgets.days
import com.haithamassoli.aywabayan.ui.widgets.numbered
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.ui.wird.WirdWords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** «أدوات القراءة»: the reader's own bookmarks, plan and ayah of the day, laid out as the widgets lay them out. */
@Composable
internal fun ReadingWidgets(adder: WidgetAdder) {
    SettingsCategory(stringResource(Res.string.widgets_reading))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BookmarksPreview(adder)
        DailyWirdPreview(adder)
        WirdPreview(adder)
        AyahPreview(adder)
    }
}

@Composable
private fun BookmarksPreview(adder: WidgetAdder) {
    val repository = koinInject<BookmarkRepository>()
    val logger = koinInject<Logger>()
    val cards by produceState<List<BookmarkCard>?>(null, repository) {
        logger.loadOrNull("the bookmarks") { repository.bookmarks.map { it.cards() }.collect { value = it } }
    }
    WidgetFrame(Res.string.widgets_bookmarks, HomeWidget.BOOKMARKS, adder) {
        WidgetLabel(Res.string.widgets_bookmarks, Res.drawable.ic_bookmark)
        val shown = cards.orEmpty().take(MAX_BOOKMARKS)
        if (shown.isEmpty()) {
            Text(
                stringResource(Res.string.widgets_bookmarks_empty),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        } else {
            // One or two have a row each; more share the rows, as in the widget.
            shown.chunked(if (shown.size > 2) 2 else 1).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { BookmarkCell(it, Modifier.weight(1f)) }
                    if (shown.size > 2 && row.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BookmarkCell(
    card: BookmarkCard,
    modifier: Modifier = Modifier,
) {
    val color = BookmarkColor.fromStorageId(card.color) ?: BookmarkColor.RED
    Row(
        modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BookmarkIcon(true, AyWaBayanThemeTokens.colors.bookmark(color).icon, Modifier.size(24.dp))
        Column {
            Text(
                card.title,
                style = MaterialTheme.typography.titleSmallEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                card.reference,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WirdPreview(adder: WidgetAdder) {
    val hifz = koinInject<HifzRepository>()
    val logger = koinInject<Logger>()
    val day = rememberLocalDay()
    val today by produceState<WirdDay?>(null, hifz, day) {
        logger.loadOrNull("the daily portion") {
            hifz.record.collect { value = withContext(Dispatchers.Default) { it.days(day).firstOrNull() } }
        }
    }
    WidgetFrame(Res.string.widgets_wird, HomeWidget.WIRD, adder) {
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            WirdRing(today)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(Res.string.widgets_wird),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    today?.detail ?: stringResource(Res.string.widgets_wird_begin),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun WirdRing(day: WirdDay?) {
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        if (day == null || day.total == 0) {
            Icon(painterResource(Res.drawable.ic_menu_book), null, Modifier.size(32.dp), tint = accent)
        } else {
            CircularProgressIndicator(
                progress = { day.done.toFloat() / day.total },
                modifier = Modifier.fillMaxSize().clearAndSetSemantics {},
                color = accent,
                trackColor = accent.copy(alpha = 0.16f),
                strokeWidth = 6.dp,
                gapSize = 0.dp,
            )
            Text(
                "${day.done.toArabicIndicDigits()}/${day.total.toArabicIndicDigits()}",
                style = MaterialTheme.typography.titleSmallEmphasized,
            )
        }
    }
}

/** «وردي» as its widget four cells wide shows it: today's ring, the + and the days of the week. */
@Composable
private fun DailyWirdPreview(adder: WidgetAdder) {
    val wird = koinInject<WirdRepository>()
    val logger = koinInject<Logger>()
    val day = rememberLocalDay()
    val week by produceState<List<WirdCardDay>?>(null, wird, day) {
        logger.loadOrNull("the wird") {
            wird.record.collect { record ->
                val cards = withContext(Dispatchers.Default) { WirdWords().cards(record, day) }
                value = cards.filter { it.day < weekStart(day) + DAYS_IN_WEEK }
            }
        }
    }
    val today = week?.find { it.day == day }
    WidgetFrame(Res.string.wird_title, HomeWidget.DAILY_WIRD, adder) {
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DayRing(today, 56.dp, 6.dp) {
                Text(
                    (today?.value ?: 0).toArabicIndicDigits(),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(Res.string.wird_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    today?.detail ?: stringResource(Res.string.wird_start_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Box(
                Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(Res.drawable.ic_add), null, tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
        if (today != null) {
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceEvenly) {
                week.orEmpty().forEach { DayRing(it, 20.dp, 2.5.dp) }
            }
        }
    }
}

/** The ring of a day, as the widget marks it: a check when done, a dash when it asks for nothing. */
@Composable
private fun DayRing(
    day: WirdCardDay?,
    size: Dp,
    stroke: Dp,
    content: @Composable () -> Unit = {},
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        when {
            day == null || day.state in RESTING -> {
                Box(Modifier.size(size * DASH, stroke).background(MaterialTheme.colorScheme.onSurfaceVariant))
            }

            day.state == "done" && size < 40.dp -> {
                Box(Modifier.fillMaxSize().background(accent, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(
                        painterResource(Res.drawable.ic_check),
                        null,
                        Modifier.fillMaxSize(CHECK),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }

            else -> {
                val whole = day.state == "done" || (day.target == 0 && day.value > 0)
                CircularProgressIndicator(
                    progress = { if (whole) 1f else day.value.toFloat() / day.target.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxSize(),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.16f),
                    strokeWidth = stroke,
                    gapSize = 0.dp,
                )
            }
        }
        content()
    }
}

private val RESTING = setOf("rest", "paused", "none")

/** Of the day's ring, as the widget draws them (widget_day_rest, widget_day_done). */
private const val DASH = 0.4f
private const val CHECK = 0.7f
private const val DAYS_IN_WEEK = 7

@Composable
private fun AyahPreview(adder: WidgetAdder) {
    val study = koinInject<StudyRepository>()
    val logger = koinInject<Logger>()
    val key = ayahOf(rememberLocalDay())
    val ayah by produceState<DailyAyah?>(null, key) { value = study.dailyAyah(key, logger) }
    val hafs = rememberQuranFont()
    WidgetFrame(Res.string.widgets_ayah, HomeWidget.AYAH, adder) {
        WidgetLabel(Res.string.widgets_ayah, Res.drawable.ic_menu_book)
        ayah?.let { shown ->
            Text(
                shown.numbered(),
                Modifier.fillMaxWidth().semantics { contentDescription = shown.text },
                fontFamily = hafs,
                fontSize = 22.sp,
                lineHeight = 40.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                shown.reference,
                Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** As many as the widget has room for. */
private const val MAX_BOOKMARKS = 4
