package com.haithamassoli.aywabayan.reading

import android.app.PendingIntent
import android.content.Context
import android.util.Size
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.asAndroidBitmap
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.shortcuts.appIntent
import com.haithamassoli.aywabayan.shortcuts.linkIntent
import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.widgets.AyahDrawing
import com.haithamassoli.aywabayan.ui.widgets.BookmarkCard
import com.haithamassoli.aywabayan.ui.widgets.DailyAyah
import com.haithamassoli.aywabayan.ui.widgets.WirdDay
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Draws the three widgets of the reading, in the panel of the prayer and dhikr ones. Every colour is a resource the
 * layouts name, so a launcher that turns to night mode recolours them without the app.
 */
internal class ReadingWidgetViews(
    private val context: Context,
) {
    /** [cards] as delivered, the bookmark placed last first; `null` when nothing was delivered yet. */
    fun bookmarks(
        cards: List<BookmarkCard>?,
        size: Size,
    ): RemoteViews =
        when {
            cards == null -> {
                message(R.string.widget_open_to_update)
            }

            cards.isEmpty() -> {
                message(R.string.widget_bookmarks_empty)
            }

            size.width < NARROW -> {
                panel(
                    R.layout.widget_bookmark_small,
                    cards.first().tap(),
                ).apply { show(cards.first(), label(size)) }
            }

            else -> {
                grid(cards.take(MAX_BOOKMARKS), size)
            }
        }

    /** One or two bookmarks have a row each; more share two rows, from the right as they are read. */
    private fun grid(
        cards: List<BookmarkCard>,
        size: Size,
    ): RemoteViews =
        panel(R.layout.widget_bookmarks, context.appIntent()).apply {
            val scale = label(size)
            val rows = cards.chunked(if (cards.size > 2) 2 else 1)
            setViewVisibility(R.id.bookmarks_second, if (rows.size > 1) View.VISIBLE else View.GONE)
            listOf(R.id.bookmarks_first, R.id.bookmarks_second).forEachIndexed { index, id ->
                // A launcher can reuse the previous views, with the cells added to them.
                removeAllViews(id)
                val row = rows.getOrNull(index) ?: return@forEachIndexed
                row.forEach { addView(id, cell(it, scale)) }
                // The third of three keeps the width of the one above it.
                if (row.size < rows.first().size) addView(id, cell(null, null))
            }
        }

    private fun cell(
        card: BookmarkCard?,
        scale: Float?,
    ): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_bookmark_cell).apply {
            if (card == null) {
                setViewVisibility(R.id.bookmark_cell, View.INVISIBLE)
            } else {
                show(card, scale)
                setOnClickPendingIntent(R.id.bookmark_cell, card.tap())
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
        if (day == null && days?.isEmpty() != true) return message(R.string.widget_open_to_update, daily)
        return panel(R.layout.widget_wird, daily).apply {
            val counted = day != null && day.total > 0
            setViewVisibility(R.id.wird_ring, if (counted) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.wird_count, if (counted) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.wird_book, if (counted) View.GONE else View.VISIBLE)
            setTextViewTextSize(R.id.wird_title, TypedValue.COMPLEX_UNIT_SP, WIRD_TITLE * size.textScale)
            setTextViewTextSize(R.id.wird_detail, TypedValue.COMPLEX_UNIT_SP, WIRD_DETAIL * size.textScale)
            setTextViewText(R.id.wird_detail, day?.detail ?: context.getString(R.string.widget_wird_begin))
            if (day != null && counted) {
                val done = day.done.toArabicIndicDigits()
                val total = day.total.toArabicIndicDigits()
                setProgressBar(R.id.wird_ring, day.total, day.done, false)
                setTextViewText(R.id.wird_count, context.getString(R.string.widget_wird_count, done, total))
                setContentDescription(
                    R.id.wird_count,
                    context.getString(R.string.widget_wird_count_spoken, done, total),
                )
            }
        }
    }

    /** [ayah] drawn for a widget of [size] dp, or the way to get one: `null` before the first delivery. */
    suspend fun ayah(
        ayah: DailyAyah?,
        size: Size,
    ): RemoteViews = ayah?.let { picture(it, size) } ?: message(R.string.widget_open_to_update)

    /** `null` when the ayah cannot be drawn: without the pack's font, or in too small a widget. */
    suspend fun picture(
        ayah: DailyAyah,
        size: Size,
    ): RemoteViews? {
        val width = pixels(TypedValue.COMPLEX_UNIT_DIP, size.width - 2 * PADDING).coerceAtLeast(1f)
        val panel = pixels(TypedValue.COMPLEX_UNIT_DIP, size.height - 2 * PADDING)
        val height = (panel - pixels(TypedValue.COMPLEX_UNIT_SP, LABELS)).coerceAtLeast(1f)
        // The view scales it back to its own size, so a slightly wrong height or a capped picture only scales the text.
        val scale = min(1f, sqrt(MAX_PIXELS / (width * height)))
        val picture =
            AyahDrawing.draw(
                ayah,
                width = (width * scale).toInt(),
                height = (height * scale).toInt(),
                largest = (pixels(TypedValue.COMPLEX_UNIT_SP, LARGEST_TEXT) * size.textScale * scale).toInt(),
            ) ?: return null
        return panel(R.layout.widget_ayah, context.linkIntent(ayah.link)).apply {
            setImageViewBitmap(R.id.ayah_picture, picture.asAndroidBitmap())
            setContentDescription(R.id.ayah_picture, ayah.text)
            setTextViewText(R.id.ayah_reference, ayah.reference)
        }
    }

    private fun pixels(
        unit: Int,
        value: Int,
    ): Float = TypedValue.applyDimension(unit, value.toFloat(), context.resources.displayMetrics)

    /** A sentence alone in the panel, as the dhikr is. */
    private fun message(
        @StringRes text: Int,
        tap: PendingIntent = context.appIntent(),
    ): RemoteViews = panel(R.layout.widget_quote, tap).apply { setTextViewText(R.id.quote, context.getString(text)) }

    private fun panel(
        layout: Int,
        tap: PendingIntent,
    ): RemoteViews = RemoteViews(context.packageName, layout).apply { setOnClickPendingIntent(R.id.widget_panel, tap) }

    private companion object {
        /** As many as two rows hold. */
        const val MAX_BOOKMARKS = 4

        /** In dp: below it, two texts side by side are cut short. The least that four cells of a phone take. */
        const val NARROW = 250

        /** In sp. */
        const val WIRD_TITLE = 17f
        const val WIRD_DETAIL = 14f

        /** `WidgetPanel`'s own, in dp. */
        const val PADDING = 10

        /** The label above the ayah and the reference under it, in sp. */
        const val LABELS = 44

        /** In sp. Larger, a short ayah would fill the widget. */
        const val LARGEST_TEXT = 28

        /** 1.6 MB of picture: a phone's widget whole, a tablet's scaled, both far below what a widget may hold. */
        const val MAX_PIXELS = 400_000f
    }
}

/**
 * How much larger the texts are in a widget taller than two cells of a common launcher. One UI needs it at two cells
 * already: it has a widget laid out about 40% larger than it stands, and shrinks the whole.
 */
internal val Size.textScale: Float get() = (height / 190f).coerceIn(1f, 1.4f)

/** In dp: below it, two rows of bookmarks leave no room for the label above them. */
private const val TALL = 130

/** In sp. */
private const val LOW_TITLE = 14f
private const val LOW_REFERENCE = 12f
private const val TALL_TITLE = 16f
private const val TALL_REFERENCE = 14f

/** Shows «الفواصل» above the bookmarks where there is room, and returns the scale of their texts there. */
private fun RemoteViews.label(size: Size): Float? {
    val tall = size.height >= TALL
    setViewVisibility(R.id.bookmarks_label, if (tall) View.VISIBLE else View.GONE)
    return if (tall) size.textScale else null
}

/** A low widget has no [scale] and keeps its texts small; a taller one has room for the sizes of the other widgets. */
private fun RemoteViews.show(
    card: BookmarkCard,
    scale: Float?,
) {
    setImageViewResource(R.id.bookmark_icon, bookmarkIcon(card.color))
    setTextViewText(R.id.bookmark_title, card.title)
    setTextViewText(R.id.bookmark_reference, card.reference)
    // Set in both cases: a launcher can reuse the views of a taller widget.
    val title = if (scale == null) LOW_TITLE else TALL_TITLE * scale
    val reference = if (scale == null) LOW_REFERENCE else TALL_REFERENCE * scale
    setTextViewTextSize(R.id.bookmark_title, TypedValue.COMPLEX_UNIT_SP, title)
    setTextViewTextSize(R.id.bookmark_reference, TypedValue.COMPLEX_UNIT_SP, reference)
}

/** By `BookmarkColor.storageId`; red for a colour this version does not know. */
@DrawableRes
private fun bookmarkIcon(color: String): Int =
    when (color) {
        "yellow" -> R.drawable.widget_bookmark_yellow
        "green" -> R.drawable.widget_bookmark_green
        "blue" -> R.drawable.widget_bookmark_blue
        "orange" -> R.drawable.widget_bookmark_orange
        "purple" -> R.drawable.widget_bookmark_purple
        else -> R.drawable.widget_bookmark_red
    }
