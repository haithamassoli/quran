package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.bookmarks.fullName
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.DarkAyahColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.LightAyahColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.bookmark
import com.haithamassoli.aywabayan.ui.designsystem.theme.isPhoneDark
import com.haithamassoli.aywabayan.ui.hifz.WeekdayLetters
import com.haithamassoli.aywabayan.ui.hifz.rememberLocalDay
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.widgets_ayah
import com.haithamassoli.aywabayan.ui.resources.widgets_bookmarks
import com.haithamassoli.aywabayan.ui.resources.widgets_reading
import com.haithamassoli.aywabayan.ui.resources.widgets_sample_daily_wird
import com.haithamassoli.aywabayan.ui.resources.widgets_sample_wird
import com.haithamassoli.aywabayan.ui.resources.widgets_wird
import com.haithamassoli.aywabayan.ui.resources.widgets_wird_next
import com.haithamassoli.aywabayan.ui.resources.widgets_wird_progress
import com.haithamassoli.aywabayan.ui.resources.wird_title
import com.haithamassoli.aywabayan.ui.widgets.BookmarkCard
import com.haithamassoli.aywabayan.ui.widgets.DailyAyah
import com.haithamassoli.aywabayan.ui.widgets.WirdDay
import com.haithamassoli.aywabayan.ui.widgets.ayahOf
import com.haithamassoli.aywabayan.ui.widgets.cards
import com.haithamassoli.aywabayan.ui.widgets.dailyAyah
import com.haithamassoli.aywabayan.ui.widgets.days
import com.haithamassoli.aywabayan.ui.widgets.numbered
import com.haithamassoli.aywabayan.ui.wird.DAYS_IN_WEEK
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.ui.wird.WirdWords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * «أدوات القراءة والحفظ»: the reader's own bookmarks, plan and ayah of the day, laid out as the widgets lay them out.
 * What the reader has not begun yet is shown by an example, as in the phone's own widget picker: an empty widget says
 * nothing about how it will look.
 */
@Composable
internal fun ReadingWidgets(
    adder: WidgetAdder,
    palette: WidgetPalette,
) {
    SettingsCategory(stringResource(Res.string.widgets_reading))
    Samples {
        WideSample(HomeWidget.BOOKMARKS, Res.string.widgets_bookmarks, adder, 152.dp, palette.panel) {
            BookmarksPicture(palette)
        }
        WideSample(HomeWidget.DAILY_WIRD, Res.string.wird_title, adder, 188.dp, palette.panel) {
            DailyWirdPicture(palette)
        }
        WideSample(HomeWidget.WIRD, Res.string.widgets_wird, adder, 168.dp, palette.panel) { WirdPicture(palette) }
        WideSample(HomeWidget.AYAH, Res.string.widgets_ayah, adder, 188.dp, palette.panel) { AyahPicture(palette) }
    }
}

@Composable
private fun BookmarksPicture(palette: WidgetPalette) {
    val repository = koinInject<BookmarkRepository>()
    val logger = koinInject<Logger>()
    val cards by produceState<List<BookmarkCard>?>(null, repository) {
        logger.loadOrNull("the bookmarks") { repository.bookmarks.map { it.cards() }.collect { value = it } }
    }
    val own = cards ?: return
    val shown = own.take(MAX_BOOKMARKS).ifEmpty { sampleBookmarks() }
    Column(Modifier.fillMaxSize().padding(WidgetPadding), verticalArrangement = Arrangement.spacedBy(WidgetGap)) {
        // One or two have a row each; more share the rows, as in the widget.
        shown.chunked(if (shown.size > 2) 2 else 1).forEach { row ->
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(WidgetGap)) {
                row.forEach { BookmarkTile(it, shown.size > 2, palette, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun sampleBookmarks() =
    SampleBookmarks.map { (color, ayah) ->
        BookmarkCard(stringResource(color.fullName), color.storageId, ayah.arabicReference(), link = "")
    }

@Composable
private fun BookmarkTile(
    card: BookmarkCard,
    small: Boolean,
    palette: WidgetPalette,
    modifier: Modifier = Modifier,
) {
    val color = BookmarkColor.fromStorageId(card.color) ?: BookmarkColor.RED
    // The widgets have the colours of the app's bookmarks, as light or dark as the phone and not as the app is.
    val swatch = (if (isPhoneDark()) DarkAyahColors else LightAyahColors).bookmark(color)
    Row(
        modifier.fillMaxHeight().background(palette.tile, WidgetTile).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WidgetBadge(Res.drawable.ic_bookmark, swatch.selection, swatch.icon, if (small) 32.dp else 44.dp)
        Column {
            WidgetText(card.title, palette.text, if (small) 13.sp else 16.sp)
            WidgetText(card.reference, palette.secondaryText, if (small) 12.sp else 14.sp, bold = false)
        }
    }
}

@Composable
private fun WirdPicture(palette: WidgetPalette) {
    val hifz = koinInject<HifzRepository>()
    val logger = koinInject<Logger>()
    val day = rememberLocalDay()
    val days by produceState<List<WirdDay>?>(null, hifz, day) {
        logger.loadOrNull("the daily portion") {
            hifz.record.collect { value = withContext(Dispatchers.Default) { it.days(day) } }
        }
    }
    // Nothing while it loads: an example would pass for the reader's own plan. Without a plan there are no days.
    val own = days ?: return
    val sample = stringResource(Res.string.widgets_wird_next, stringResource(Res.string.widgets_sample_wird))
    val shown = own.firstOrNull() ?: WirdDay(day, done = 2, total = 5, detail = sample)
    Column(Modifier.fillMaxSize().padding(WidgetPadding)) {
        Row(
            Modifier.weight(1f).fillMaxWidth().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val done = shown.done.toArabicIndicDigits()
            val total = shown.total.toArabicIndicDigits()
            // A day can ask for nothing, which leaves nothing to count.
            val counted = shown.total > 0
            if (counted) {
                NumberRing(shown.done.toFloat() / shown.total, "$done/$total", palette)
            } else {
                WidgetBadge(Res.drawable.ic_menu_book, palette.accent, palette.onAccent, 64.dp)
            }
            Column {
                WidgetText(stringResource(Res.string.widgets_wird), palette.text, 20.sp)
                if (counted) {
                    val progress = stringResource(Res.string.widgets_wird_progress, done, total)
                    WidgetText(progress, palette.secondaryText, 14.sp, bold = false)
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(palette.primary, WidgetTile)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) { WidgetText(shown.detail, palette.onPrimary, 14.sp, lines = 2) }
    }
}

/** What was done of the day, in its ring. */
@Composable
private fun NumberRing(
    fraction: Float,
    number: String,
    palette: WidgetPalette,
) {
    Box(Modifier.size(RingSide), contentAlignment = Alignment.Center) {
        WidgetRing(fraction, palette, Modifier.fillMaxSize())
        FittedText(number, palette.text, 24.sp, Modifier.width(RingSide * IN_RING), centered = true, lines = 1)
    }
}

/** «وردي» as its widget four cells wide shows it: today's ring, the + and the days of the week. */
@Composable
private fun DailyWirdPicture(palette: WidgetPalette) {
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
    val own = week ?: return
    val shown = own.ifEmpty { sampleWeek(day, stringResource(Res.string.widgets_sample_daily_wird)) }
    val today = shown.find { it.day == day } ?: return
    Column(Modifier.fillMaxSize().padding(WidgetPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.weight(RING_SHARE).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NumberRing(today.fraction, today.value.toArabicIndicDigits(), palette)
            Column(Modifier.weight(1f)) {
                WidgetText(stringResource(Res.string.wird_title), palette.text, 20.sp)
                WidgetText(today.detail, palette.secondaryText, 14.sp, bold = false, lines = 2)
            }
            Box(
                Modifier.width(60.dp).fillMaxHeight().background(palette.accent, WidgetTile),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(Res.drawable.ic_add), null, Modifier.size(28.dp), tint = palette.onAccent) }
        }
        // The ring says today; seven letters read one after another would say less than nothing.
        Row(
            Modifier.weight(2f).fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            shown.forEachIndexed { index, each ->
                DayTile(
                    each,
                    today = each.day == day,
                    palette,
                    Modifier.weight(1f).background(
                        if (each.day == day) palette.primary else palette.tile,
                        if (each.day == day) CircleShape else connectedTile(index == 0, index == shown.lastIndex),
                    ),
                )
            }
        }
    }
}

/** A week in which the days before today were read, and today was begun. */
private fun sampleWeek(
    today: Int,
    detail: String,
): List<WirdCardDay> =
    (weekStart(today) until weekStart(today) + DAYS_IN_WEEK).map { day ->
        WirdCardDay(
            day = day,
            state = if (day < today) DONE else "pending",
            value = if (day == today) SAMPLE_READ else 0,
            target = SAMPLE_TARGET,
            detail = detail,
            done = "",
            tap = "",
            step = 1,
            tapped = 0,
        )
    }

/** A day's letter over a check when it is done, a ring as far as it went, or a dash when it asks for nothing. */
@Composable
private fun DayTile(
    day: WirdCardDay,
    today: Boolean,
    palette: WidgetPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        WidgetText(
            stringResource(WeekdayLetters[weekdayOf(day.day)]),
            if (today) palette.onPrimary else palette.secondaryText,
            12.sp,
            bold = today,
            centered = true,
        )
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            when (day.state) {
                in RESTING -> {
                    Spacer(Modifier.size(8.dp, 2.dp).background(palette.secondaryText))
                }

                DONE -> {
                    Icon(
                        painterResource(Res.drawable.ic_check),
                        null,
                        Modifier.fillMaxSize().background(palette.accent, CircleShape).padding(4.dp),
                        tint = palette.onAccent,
                    )
                }

                else -> {
                    CircularProgressIndicator(
                        progress = { day.fraction },
                        modifier = Modifier.fillMaxSize(),
                        color = palette.accent,
                        // The track of the large ring is the colour of the pill behind today.
                        trackColor = palette.accent.copy(alpha = RING_REST),
                        strokeWidth = 2.5.dp,
                        gapSize = 0.dp,
                    )
                }
            }
        }
    }
}

/** An open wird has no target: anything read fills it. */
private val WirdCardDay.fraction: Float
    get() =
        when {
            state == DONE || (target == 0 && value > 0) -> 1f
            else -> value.toFloat() / target.coerceAtLeast(1)
        }

@Composable
private fun AyahPicture(palette: WidgetPalette) {
    val study = koinInject<StudyRepository>()
    val logger = koinInject<Logger>()
    val key = ayahOf(rememberLocalDay())
    val ayah by produceState<DailyAyah?>(null, key) { value = study.dailyAyah(key, logger) }
    val hafs = rememberQuranFont()
    Column(Modifier.fillMaxSize().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetBadge(Res.drawable.ic_menu_book, palette.accent, palette.onAccent, 32.dp)
            WidgetText(stringResource(Res.string.widgets_ayah), palette.text, 14.sp, Modifier.weight(1f))
            WidgetText(
                key.arabicReference(),
                palette.onSecondary,
                12.sp,
                Modifier.background(palette.secondary, CircleShape).padding(horizontal = 12.dp, vertical = 2.dp),
                bold = false,
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
            // Without the pack there is no text and no font to draw it with.
            ayah?.let { shown ->
                Text(
                    shown.numbered(),
                    Modifier.fillMaxWidth().semantics { contentDescription = shown.text },
                    color = palette.text,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 26.sp, stepSize = 1.sp),
                    style =
                        MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = hafs,
                            lineHeight = AYAH_LINE.em,
                            textAlign = TextAlign.Center,
                        ),
                )
            }
        }
    }
}

/** Ayat al-Kursi, and the tenth ayah of Al-Kahf. */
private val SampleBookmarks = listOf(BookmarkColor.RED to AyahKey(2, 255), BookmarkColor.GREEN to AyahKey(18, 10))

/** What the ring takes of the height for each two that the days take. */
private const val RING_SHARE = 3f

/** As many as the widget has room for. */
private const val MAX_BOOKMARKS = 4

private val RingSide = 80.dp

/** The part of a ring its number can fill. */
private const val IN_RING = 0.62f
private const val RING_REST = 0.22f
private const val DONE = "done"
private val RESTING = setOf("rest", "paused", "none")
private const val SAMPLE_READ = 10
private const val SAMPLE_TARGET = 15
private const val AYAH_LINE = 1.8f
