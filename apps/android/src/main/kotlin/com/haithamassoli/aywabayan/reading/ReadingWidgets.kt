package com.haithamassoli.aywabayan.reading

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.util.Size
import android.widget.RemoteViews
import com.haithamassoli.aywabayan.reminders.TURN_DAY
import com.haithamassoli.aywabayan.reminders.receive
import com.haithamassoli.aywabayan.reminders.reminderIntent
import com.haithamassoli.aywabayan.reminders.reminderWork
import com.haithamassoli.aywabayan.reminders.widgetIds
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.widgets.BookmarkCard
import com.haithamassoli.aywabayan.ui.widgets.DailyAyah
import com.haithamassoli.aywabayan.ui.widgets.ReadingWidgetHost
import com.haithamassoli.aywabayan.ui.widgets.WirdDay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.context.GlobalContext
import java.time.LocalDate
import java.time.ZoneId

/** «الفواصل»: up to four placed bookmarks, 4×2; the last one alone when it is narrow. */
internal class BookmarksWidget : ReadingWidget({ drawBookmarks() })

/** «ورد الحفظ»: how much of today's portion is done and what is next, 3×2. */
internal class WirdWidget : ReadingWidget({ drawWird() })

/** «آية اليوم»: an ayah a day in the mushaf's font, 4×2. */
internal class AyahWidget : ReadingWidget({ drawAyah() })

/** Placed, resized, removed or restored by the launcher: [draw] this kind again from what is on disk. */
internal abstract class ReadingWidget(
    private val draw: suspend AndroidReadingWidgets.() -> Unit,
) : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) = redraw()

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) = redraw()

    /** Nothing is left to draw; the midnight alarm may have to go. */
    override fun onDisabled(context: Context) = redraw()

    private fun redraw() = receive { GlobalContext.get().get<AndroidReadingWidgets>().draw() }
}

/**
 * Keeps the three widgets of the reading in step with what the shared code delivers; [ReadingWidgetViews] draws them.
 *
 * Every delivery goes to [ReadingWidgetStore] first and is drawn from there, the same way a process that only a
 * broadcast started draws it. All of it runs in the reminders' queue ([reminderWork]), off the main thread and in the
 * order it was asked for.
 */
internal class AndroidReadingWidgets(
    private val context: Context,
    private val wird: AndroidWirdWidgets,
) : ReadingWidgetHost {
    private val store = ReadingWidgetStore(context)
    private val views = ReadingWidgetViews(context)
    private val manager get() = AppWidgetManager.getInstance(context)

    /** Drawing the ayah suspends, which lets the queue go on: a resize must not be overtaken by the size before it. */
    private val drawing = Mutex()

    override fun showBookmarks(cards: List<BookmarkCard>) =
        reminderWork {
            store.saveBookmarks(cards)
            drawBookmarks()
        }

    override fun showWird(days: List<WirdDay>) =
        reminderWork {
            store.saveWird(days)
            drawWird()
        }

    override fun hasAyahs(edition: Int): Boolean = store.edition == edition

    override fun showAyahs(
        edition: Int,
        ayahs: List<DailyAyah>,
    ) = reminderWork {
        store.saveAyahs(edition, ayahs)
        drawAyah()
    }

    /** A new day or a new clock: the widgets of the day again, «وردي» among them. The bookmarks do not depend on it. */
    suspend fun turnDay() {
        drawWird()
        wird.draw()
        drawAyah()
    }

    fun drawBookmarks() = draw<BookmarksWidget> { views.bookmarks(store.bookmarks, it) }

    fun drawWird() {
        context.followMidnight()
        draw<WirdWidget> { views.wird(store.wird, today(), it) }
    }

    suspend fun drawAyah() =
        drawing.withLock {
            context.followMidnight()
            draw<AyahWidget> { views.ayah(store.ayahs?.of(today()), it) }
        }

    /** What a reading widget would show if placed now, for the launcher's dialog; `null` for the other widgets. */
    suspend fun pinPreview(widget: HomeWidget): RemoteViews? =
        when (widget) {
            HomeWidget.BOOKMARKS -> views.bookmarks(store.bookmarks, DEFAULT_SIZE)
            HomeWidget.WIRD -> views.wird(store.wird, today(), DEFAULT_SIZE)
            HomeWidget.AYAH -> views.ayah(store.ayahs?.of(today()), PREVIEW_SIZE)
            HomeWidget.DAILY_WIRD -> wird.pinPreview()
            else -> null
        }

    /** The edition whose [pickerAyah] the launcher's picker can show, once the ayahs were delivered. */
    val ayahEdition: Int? get() = store.edition

    /** Always the same ayah: the picker keeps a preview for good, and one drawn a day would be spent on nobody. */
    suspend fun pickerAyah(): RemoteViews? = store.ayahs?.firstOrNull()?.let { views.picture(it, PREVIEW_SIZE) }

    /** Draws once for all the placed widgets of one size, and nothing when none is placed. */
    private inline fun <reified T : ReadingWidget> draw(views: (Size) -> RemoteViews) {
        for ((size, ids) in context.widgetIds<T>().groupBy(
            manager::sizeOf,
        )) {
            manager.updateAppWidget(ids.toIntArray(), views(size))
        }
    }
}

/** The least a launcher gives four cells by two, in dp. */
internal val DEFAULT_SIZE = Size(250, 110)

/** Four cells by two on a common phone, in dp. The launcher scales it to its dialog. */
private val PREVIEW_SIZE = Size(300, 150)

/** The shortest window Android accepts, 10 minutes. */
private const val MIDNIGHT_WINDOW = 600_000L

/** In dp, as the widget stands in portrait: its narrowest width and its greatest height. */
internal fun AppWidgetManager.sizeOf(id: Int): Size {
    val options = getAppWidgetOptions(id)
    val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
    // Some launchers report a size only after the first update.
    return if (width > 0 && height > 0) Size(width, height) else DEFAULT_SIZE
}

/**
 * One alarm for the next midnight of the phone, which is not the prayer city's, and only while a widget waits for
 * it. It never wakes the phone. A window rather than `set`, which may come an hour late.
 */
internal fun Context.followMidnight() {
    val alarms = getSystemService(AlarmManager::class.java)
    val turn = reminderIntent(TURN_DAY)
    if (widgetIds<WirdWidget>().isEmpty() && widgetIds<AyahWidget>().isEmpty() &&
        widgetIds<DailyWirdWidget>().isEmpty()
    ) {
        alarms.cancel(turn)
        return
    }
    val zone = ZoneId.systemDefault()
    val midnight =
        LocalDate
            .now(zone)
            .plusDays(1)
            .atStartOfDay(zone)
            .toInstant()
    alarms.setWindow(AlarmManager.RTC, midnight.toEpochMilli(), MIDNIGHT_WINDOW, turn)
}

/** The day the shared code counts by: `LocalDate.toEpochDays` in the phone's own time zone. */
internal fun today(): Int = LocalDate.now().toEpochDay().toInt()

/** The same rule as `ayahOf` of the shared code. */
private fun List<DailyAyah>.of(day: Int): DailyAyah? = if (isEmpty()) null else this[day.mod(size)]
