package com.haithamassoli.aywabayan.reading

import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.util.Size
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.LayoutRes
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.asAndroidBitmap
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.shortcuts.appIntent
import com.haithamassoli.aywabayan.shortcuts.linkIntent
import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.widgets.AyahDrawing
import com.haithamassoli.aywabayan.ui.widgets.BookmarkCard
import com.haithamassoli.aywabayan.ui.widgets.DailyAyah
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import com.haithamassoli.aywabayan.ui.widgets.WirdDay
import com.haithamassoli.aywabayan.widgets.LOW
import com.haithamassoli.aywabayan.widgets.NARROW
import com.haithamassoli.aywabayan.widgets.WidgetColor
import com.haithamassoli.aywabayan.widgets.WidgetDrawing
import com.haithamassoli.aywabayan.widgets.WidgetPaint
import com.haithamassoli.aywabayan.widgets.WidgetTone
import com.haithamassoli.aywabayan.widgets.fontScale
import com.haithamassoli.aywabayan.widgets.message
import com.haithamassoli.aywabayan.widgets.pad
import com.haithamassoli.aywabayan.widgets.paint
import com.haithamassoli.aywabayan.widgets.panel
import com.haithamassoli.aywabayan.widgets.ringText
import com.haithamassoli.aywabayan.widgets.show
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Draws the three widgets of the reading, in the panel of the prayer and dhikr ones and in the colours of each one's look.
 */
internal class ReadingWidgetViews(
    private val context: Context,
) {
    /**
     * [cards] as delivered, the bookmark placed last first; `null` when nothing was delivered yet. Each has a tile, and
     * the tiles fill the widget however few they are.
     */
    fun bookmarks(
        cards: List<BookmarkCard>?,
        size: Size,
    ): RemoteViews =
        when {
            cards == null -> {
                context.message(R.string.widget_open_to_update, context.appIntent(), HomeWidget.BOOKMARKS)
            }

            cards.isEmpty() -> {
                context.message(R.string.widget_bookmarks_empty, context.appIntent(), HomeWidget.BOOKMARKS)
            }

            else -> {
                tiles(cards, bookmarkGrid(cards.size, size.width, size.height, context.fontScale)).also {
                    it.pad(context, size, BOOKMARKS_PADDING)
                }
            }
        }

    /** The rows from the top, each read from the right. An odd one at the end has its row alone. */
    private fun tiles(
        cards: List<BookmarkCard>,
        grid: BookmarkGrid,
    ): RemoteViews =
        context.panel(R.layout.widget_bookmarks, context.appIntent(), HomeWidget.BOOKMARKS).apply {
            // A launcher can reuse the previous views, with the rows added to them.
            removeAllViews(android.R.id.background)
            for (cells in cards.take(grid.shown).chunked(grid.columns)) {
                val row = RemoteViews(context.packageName, R.layout.widget_bookmark_row)
                for (card in cells) row.addView(R.id.bookmark_row, tile(card, grid.tile))
                addView(android.R.id.background, row)
            }
        }

    private fun tile(
        card: BookmarkCard,
        @LayoutRes layout: Int,
    ): RemoteViews =
        RemoteViews(context.packageName, layout).apply {
            val swatch = swatchOf(card.color)
            setImageViewResource(R.id.bookmark_icon, swatch.icon)
            setTextViewText(R.id.bookmark_title, card.title)
            setTextViewText(R.id.bookmark_reference, card.reference)
            setOnClickPendingIntent(R.id.bookmark_cell, card.tap())
            paint(HomeWidget.BOOKMARKS) {
                ground(R.id.bookmark_cell, WidgetTone.TILE)
                // In two parts, as a tint covers the whole of a drawable.
                setInt(R.id.bookmark_icon, "setBackgroundResource", R.drawable.widget_cookie)
                setImageViewResource(R.id.bookmark_icon, R.drawable.widget_bookmark_glyph)
                badge(R.id.bookmark_icon, ground = swatch.soft, icon = swatch.color)
                text(R.id.bookmark_title, WidgetTone.TEXT)
                text(R.id.bookmark_reference, WidgetTone.SECONDARY_TEXT)
            }
        }

    private fun BookmarkCard.tap(): PendingIntent = context.linkIntent(link)

    /** [days] as delivered: empty without a plan, `null` when nothing was delivered yet. */
    fun wird(
        days: List<WirdDay>?,
        today: Int,
        size: Size,
    ): RemoteViews {
        val daily = context.linkIntent(AppShortcut.DAILY.id)
        val day = days?.firstOrNull { it.day == today }
        // Also past the days delivered, when the app was not opened for weeks.
        if (day == null && days?.isEmpty() != true) {
            return context.message(R.string.widget_open_to_update, daily, HomeWidget.WIRD)
        }
        val low = size.height < LOW
        val counted = day?.takeIf { it.total > 0 }
        val detail = (day?.detail ?: context.getString(R.string.widget_wird_begin)).digits()
        return context.panel(R.layout.widget_wird, daily, HomeWidget.WIRD).apply {
            pad(context, size)
            show(R.id.wird_ring_frame, counted != null)
            // In a small widget the texts need its room.
            show(R.id.wird_book, counted == null && (!low || size.named))
            if (counted != null) showCount(counted, size)
            // Two cells wide the ring has the row alone.
            show(R.id.wird_texts, counted == null || size.named)
            show(R.id.wird_next, !low)
            setTextViewText(R.id.wird_next, detail)
            val under = if (low) detail else counted?.let { count(it, R.string.widget_wird_count_spoken) }
            setTextViewText(R.id.wird_detail, under)
            show(R.id.wird_detail, under != null)
            paint(HomeWidget.WIRD) {
                ring(R.id.wird_count)
                badge(R.id.wird_book)
                text(R.id.wird_title, WidgetTone.TEXT)
                text(R.id.wird_detail, WidgetTone.SECONDARY_TEXT)
                ground(R.id.wird_next, WidgetTone.PRIMARY)
                text(R.id.wird_next, WidgetTone.ON_PRIMARY)
            }
        }
    }

    /** The ring with the count in it, as large as [size] lets it be. */
    private fun RemoteViews.showCount(
        day: WirdDay,
        size: Size,
    ) {
        val count = count(day, R.string.widget_wird_count)
        val low = size.height < LOW
        val high = size.height - if (low) PANEL else PANEL + NEXT_TILE
        // The whole row, or what the texts beside it leave.
        val wide = size.width - if (size.named) PANEL + TEXTS else PANEL
        val side = min(MAX_RING, min(high, wide)).coerceAtLeast(1)
        showRing(day.done.toFloat() / day.total, pixels(TypedValue.COMPLEX_UNIT_DIP, side).toInt())
        setTextViewText(R.id.wird_count, count)
        setTextViewTextSize(R.id.wird_count, TypedValue.COMPLEX_UNIT_DIP, ringText(side, count))
        setContentDescription(R.id.wird_count, count(day, R.string.widget_wird_count_spoken))
    }

    /** Whether «ورد الحفظ» has room for its texts beside the ring, which is smaller in a low one. */
    private val Size.named: Boolean get() = width >= if (height < LOW) NAMED_LOW else NARROW

    private fun count(
        day: WirdDay,
        @StringRes text: Int,
    ): String = context.getString(text, day.done.toString(), day.total.toString()).digits()

    /** Those the reader chose for «ورد الحفظ». */
    private fun String.digits(): String = displayDigits(WidgetLooks.western(HomeWidget.WIRD))

    /** [ayah] drawn for a widget of [size] dp, or the way to get one: `null` before the first delivery. */
    suspend fun ayah(
        ayah: DailyAyah?,
        size: Size,
    ): RemoteViews =
        ayah?.let { picture(it, size) }
            ?: context.message(R.string.widget_open_to_update, context.appIntent(), HomeWidget.AYAH)

    /** `null` when the ayah cannot be drawn: without the pack's font, or in too small a widget. */
    suspend fun picture(
        ayah: DailyAyah,
        size: Size,
    ): RemoteViews? {
        val width = pixels(TypedValue.COMPLEX_UNIT_DIP, size.width - 2 * PADDING).coerceAtLeast(1f)
        val height = pixels(TypedValue.COMPLEX_UNIT_DIP, size.height - 2 * PADDING - HEADER).coerceAtLeast(1f)
        // The view scales it back to its own size, so a slightly wrong height or a capped picture only scales the text.
        val scale = min(1f, sqrt(MAX_PIXELS / (width * height)))
        val picture =
            AyahDrawing.draw(
                ayah,
                width = (width * scale).toInt(),
                height = (height * scale).toInt(),
                largest = (pixels(TypedValue.COMPLEX_UNIT_SP, LARGEST_TEXT) * size.textScale * scale).toInt(),
            ) ?: return null
        return context.panel(R.layout.widget_ayah, context.linkIntent(ayah.link), HomeWidget.AYAH).apply {
            setImageViewBitmap(R.id.ayah_picture, picture.asAndroidBitmap())
            setContentDescription(R.id.ayah_picture, ayah.text)
            setTextViewText(R.id.ayah_reference, ayah.reference)
            paint(HomeWidget.AYAH) {
                badge(R.id.ayah_icon)
                text(R.id.ayah_title, WidgetTone.TEXT)
                ground(R.id.ayah_reference, WidgetTone.SECONDARY)
                text(R.id.ayah_reference, WidgetTone.ON_SECONDARY)
                icon(R.id.ayah_picture, WidgetTone.TEXT)
            }
        }
    }

    private fun pixels(
        unit: Int,
        value: Int,
    ): Float = TypedValue.applyDimension(unit, value.toFloat(), context.resources.displayMetrics)

    private companion object {
        /** In dp: the padding of `widget_wird` with the space around its ring, and the tile under it with its gap. */
        const val PANEL = 24
        const val NEXT_TILE = 56

        /** In dp: the least room for the name of «ورد الحفظ» beside its ring, with the gap between them. */
        const val TEXTS = 100
        const val NAMED_LOW = 180

        /** The padding of `widget_bookmarks`, in dp. */
        const val BOOKMARKS_PADDING = 6

        /** The padding of `widget_ayah` and its header, in dp. */
        const val PADDING = 10
        const val HEADER = 32

        /** In sp. Larger, a short ayah would fill the widget. */
        const val LARGEST_TEXT = 34

        /** 1.6 MB of picture: a phone's widget whole, a tablet's scaled, both far below what a widget may hold. */
        const val MAX_PIXELS = 400_000f
    }
}

/** What `WidgetRing` grows to, in dp: beyond it a ring takes the room of the texts beside it. */
internal const val MAX_RING = 140

/** The ring of the two widgets of a wird, [fraction] of the way round and at most [side] pixels across. */
internal fun RemoteViews.showRing(
    fraction: Float,
    side: Int,
) {
    val ring = WidgetDrawing.ring(fraction)
    for (id in listOf(R.id.wird_ring, R.id.wird_track)) {
        setInt(id, "setMaxWidth", side)
        // It asks for no layout by itself, and a launcher that reuses the views would keep the ring at its old size.
        // Not setMinimumWidth, which Android 8 lets no widget call.
        setInt(id, "setMinimumHeight", 0)
    }
    setImageViewBitmap(R.id.wird_ring, ring.done)
    setImageViewBitmap(R.id.wird_track, ring.track)
}

/** Its colours, with those of the [number] in it. */
@RequiresApi(Build.VERSION_CODES.S)
internal fun WidgetPaint.ring(number: Int) {
    icon(R.id.wird_track, WidgetTone.TRACK)
    icon(R.id.wird_ring, WidgetTone.ACCENT)
    text(number, WidgetTone.TEXT)
}

/**
 * How much larger the ayah is in a widget taller than two cells of a common launcher. One UI needs it at two cells
 * already: it has a widget laid out about 40% larger than it stands, and shrinks the whole.
 */
private val Size.textScale: Float get() = (height / 190f).coerceIn(1f, 1.4f)

/**
 * A colour of the bookmarks: [icon] has it whole for the layouts, on a cookie of its [soft] one, and follows the phone.
 */
private class BookmarkSwatch(
    @param:DrawableRes val icon: Int,
    val color: WidgetColor,
    val soft: WidgetColor,
)

/** By `BookmarkColor.storageId`; red for a colour this version does not know. */
private fun swatchOf(color: String): BookmarkSwatch = SWATCHES[color] ?: SWATCHES.getValue("red")

private val SWATCHES =
    mapOf(
        "red" to
            BookmarkSwatch(
                R.drawable.widget_bookmark_red,
                WidgetColor(
                    R.color.widget_bookmark_red,
                    R.color.widget_bookmark_red_day,
                    R.color.widget_bookmark_red_night,
                ),
                WidgetColor(
                    R.color.widget_bookmark_red_soft,
                    R.color.widget_bookmark_red_soft_day,
                    R.color.widget_bookmark_red_soft_night,
                ),
            ),
        "yellow" to
            BookmarkSwatch(
                R.drawable.widget_bookmark_yellow,
                WidgetColor(
                    R.color.widget_bookmark_yellow,
                    R.color.widget_bookmark_yellow_day,
                    R.color.widget_bookmark_yellow_night,
                ),
                WidgetColor(
                    R.color.widget_bookmark_yellow_soft,
                    R.color.widget_bookmark_yellow_soft_day,
                    R.color.widget_bookmark_yellow_soft_night,
                ),
            ),
        "green" to
            BookmarkSwatch(
                R.drawable.widget_bookmark_green,
                WidgetColor(
                    R.color.widget_bookmark_green,
                    R.color.widget_bookmark_green_day,
                    R.color.widget_bookmark_green_night,
                ),
                WidgetColor(
                    R.color.widget_bookmark_green_soft,
                    R.color.widget_bookmark_green_soft_day,
                    R.color.widget_bookmark_green_soft_night,
                ),
            ),
        "blue" to
            BookmarkSwatch(
                R.drawable.widget_bookmark_blue,
                WidgetColor(
                    R.color.widget_bookmark_blue,
                    R.color.widget_bookmark_blue_day,
                    R.color.widget_bookmark_blue_night,
                ),
                WidgetColor(
                    R.color.widget_bookmark_blue_soft,
                    R.color.widget_bookmark_blue_soft_day,
                    R.color.widget_bookmark_blue_soft_night,
                ),
            ),
        "orange" to
            BookmarkSwatch(
                R.drawable.widget_bookmark_orange,
                WidgetColor(
                    R.color.widget_bookmark_orange,
                    R.color.widget_bookmark_orange_day,
                    R.color.widget_bookmark_orange_night,
                ),
                WidgetColor(
                    R.color.widget_bookmark_orange_soft,
                    R.color.widget_bookmark_orange_soft_day,
                    R.color.widget_bookmark_orange_soft_night,
                ),
            ),
        "purple" to
            BookmarkSwatch(
                R.drawable.widget_bookmark_purple,
                WidgetColor(
                    R.color.widget_bookmark_purple,
                    R.color.widget_bookmark_purple_day,
                    R.color.widget_bookmark_purple_night,
                ),
                WidgetColor(
                    R.color.widget_bookmark_purple_soft,
                    R.color.widget_bookmark_purple_soft_day,
                    R.color.widget_bookmark_purple_soft_night,
                ),
            ),
    )
