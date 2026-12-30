package com.haithamassoli.aywabayan.reading

import android.app.PendingIntent
import android.content.Context
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import com.haithamassoli.aywabayan.R
import com.haithamassoli.aywabayan.shortcuts.linkIntent
import com.haithamassoli.aywabayan.ui.navigation.AppShortcut
import com.haithamassoli.aywabayan.ui.navigation.WIRD_GO_LINK
import com.haithamassoli.aywabayan.ui.navigation.WirdAddLink
import com.haithamassoli.aywabayan.ui.reminders.displayDigits
import com.haithamassoli.aywabayan.ui.settings.HomeWidget
import com.haithamassoli.aywabayan.ui.widgets.WidgetLooks
import com.haithamassoli.aywabayan.ui.wird.WirdCardDay
import com.haithamassoli.aywabayan.ui.wird.WirdCardRow
import com.haithamassoli.aywabayan.widgets.WidgetTone
import com.haithamassoli.aywabayan.widgets.fontScale
import com.haithamassoli.aywabayan.widgets.paint
import com.haithamassoli.aywabayan.widgets.ringText
import com.haithamassoli.aywabayan.widgets.show
import kotlin.math.max
import kotlin.math.min

/** The texts that the drawings of «وردي» share, in its digits and as large as the reader has them. */
internal abstract class WirdWidgetTexts(
    protected val context: Context,
) {
    protected val density = context.resources.displayMetrics.density

    /** How far the texts grow with the reader's size: a launcher multiplies them by it once more. */
    protected val scale = max(1f, context.fontScale)

    /** Those the reader chose for «وردي». */
    protected fun String.digits(): String = displayDigits(WidgetLooks.western(HomeWidget.DAILY_WIRD))

    protected fun pair(
        first: String,
        second: String,
    ): String = context.getString(R.string.widget_daily_wird_pair, first, second).digits()

    /** [size] is in dp. It goes in sp, so that a reader who changes the size of the texts sees it before a redraw. */
    protected fun RemoteViews.text(
        id: Int,
        text: String,
        size: Float,
    ) {
        setTextViewText(id, text)
        setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, size / scale)
    }

    /** What of [most] a [text] can grow by to stay whole in [room] dp, but never below what can still be read. */
    protected fun fitted(
        text: String,
        size: Float,
        room: Int,
        most: Float,
    ): Float = min(most, room / (text.length.coerceAtLeast(1) * size * LETTER)).coerceAtLeast(LEAST_TEXT / size)

    /** «تمّ ١ من ٤», «٤ أوراد» while none is done, or what is said of a day that is done or paused. */
    protected fun stand(day: WirdCardDay): String =
        when {
            day.state == DONE -> {
                day.finished
            }

            day.state == PAUSED -> {
                day.note
            }

            day.asked > 0 && day.done == 0 -> {
                asked(day.asked)
            }

            day.asked > 0 -> {
                context.getString(R.string.widget_daily_wird_count, day.done.toString(), day.asked.toString()).digits()
            }

            else -> {
                ""
            }
        }

    private fun asked(wirds: Int): String =
        when (wirds) {
            1 -> context.getString(R.string.widget_daily_wird_asked_one)
            2 -> context.getString(R.string.widget_daily_wird_asked_two)
            in FEW -> context.getString(R.string.widget_daily_wird_asked_few, wirds.toString()).digits()
            else -> context.getString(R.string.widget_daily_wird_asked_many, wirds.toString()).digits()
        }

    /** «الجمعة: سورة الكهف». */
    protected fun waiting(row: WirdCardRow): String = pair(row.whole, row.name)

    /** What is read or asked, and with [pages] where that is. */
    protected fun line(
        row: WirdCardRow,
        pages: Boolean,
        between: String? = null,
    ): String {
        val read = read(row)
        val said =
            when {
                row.state == DONE -> row.finished

                // Without a step it is one that waits, or a surah of an older version of the app.
                row.value > 0 && row.step > 0 -> read

                else -> row.whole
            }
        val where =
            when {
                !pages || row.first == 0 || row.state == DONE || row.state == PAUSED -> null
                row.first == row.last -> context.getString(R.string.widget_daily_wird_page, row.first.toString())
                else -> context.getString(R.string.widget_daily_wird_pages, row.first.toString(), row.last.toString())
            }
        return when {
            where == null -> said
            between != null -> said + between + where
            else -> context.getString(R.string.widget_daily_wird_with_pages, said, where)
        }.digits()
    }

    /** «٦ من ٥ صفحات». */
    protected fun read(row: WirdCardRow): String =
        context.getString(R.string.widget_daily_wird_read, row.value.toString(), row.detail).digits()

    protected fun open(): PendingIntent = context.linkIntent(AppShortcut.WIRD.id)

    private companion object {
        /** The numbers that a plural follows, «٤ أوراد»; after more of them it is the singular. */
        val FEW = 3..10

        /** The width of an Arabic letter, in parts of the size of its text. */
        const val LETTER = 0.52f

        /** In dp at the usual size: the smallest that can still be read. */
        const val LEAST_TEXT = 10f
    }
}

/** A drawing with the ring and the buttons of a wird. */
internal abstract class WirdWidgetParts(
    context: Context,
) : WirdWidgetTexts(context) {
    /** [side] is the ring's, in dp. */
    protected fun RemoteViews.ring(
        fraction: Float,
        number: String,
        spoken: String,
        side: Int,
    ) {
        showRing(fraction, (side * density).toInt())
        setTextViewText(R.id.wird_number, number)
        setTextViewTextSize(R.id.wird_number, TypedValue.COMPLEX_UNIT_DIP, ringText(side, number))
        setContentDescription(R.id.wird_number, spoken)
        paint(HomeWidget.DAILY_WIRD) { ring(R.id.wird_number) }
    }

    /**
     * Adds the buttons of [row] to [parent]: a − before the + with [undo], or the check of a surah. A wird that is done
     * has them quieter, and more can still be added to it.
     */
    protected fun RemoteViews.buttons(
        parent: Int,
        row: WirdCardRow,
        undo: Boolean,
    ) {
        val done = row.state == DONE
        when {
            // The one of an older version of the app, which had no button for a surah.
            row.step == 0 -> {
                return
            }

            row.surah -> {
                val label =
                    when {
                        !done -> context.getString(R.string.widget_daily_wird_mark, row.name)
                        row.byHand > 0 -> context.getString(R.string.widget_daily_wird_unmark, row.name)
                        else -> pair(row.name, row.finished)
                    }
                // One read in the app stays read, and the check then opens it as the rest of the row does.
                val press = row.press()?.let { press(it) } ?: go(row)
                if (done) {
                    addButton(parent, R.layout.widget_daily_wird_mark_done, label, press, QUIET)
                } else {
                    addButton(parent, R.layout.widget_daily_wird_mark, label, press, MARK)
                }
            }

            else -> {
                if (undo) {
                    addButton(
                        parent,
                        R.layout.widget_daily_wird_back,
                        back(row),
                        press(WirdPress(row.id, row.tap, -row.step)),
                        QUIET,
                    )
                }
                val label =
                    if (row.tap == PAGES) {
                        context.getString(R.string.widget_daily_wird_add_page, row.name)
                    } else {
                        context.getString(
                            R.string.widget_daily_wird_add_minutes,
                            row.step.toString().digits(),
                            row.name,
                        )
                    }
                val press = press(WirdPress(row.id, row.tap, row.step))
                if (done) {
                    addButton(parent, R.layout.widget_daily_wird_add_done, label, press, QUIET)
                } else {
                    addButton(parent, R.layout.widget_daily_wird_add, label, press, ADD)
                }
            }
        }
    }

    /** The way to the ready wirds, «أضف وردًا». */
    protected fun RemoteViews.adding(shown: Boolean) {
        show(R.id.wird_new, shown)
        val label = context.getString(R.string.widget_daily_wird_new)
        text(R.id.wird_new, label, LABEL_TEXT * min(scale, HEADER_SCALE))
        setOnClickPendingIntent(R.id.wird_new, context.linkIntent(WirdAddLink.id))
        paint(HomeWidget.DAILY_WIRD) { text(R.id.wird_new, WidgetTone.ACCENT) }
    }

    private fun RemoteViews.addButton(
        parent: Int,
        @LayoutRes layout: Int,
        label: String,
        press: PendingIntent,
        tones: Pair<WidgetTone, WidgetTone>,
    ) {
        val button =
            RemoteViews(context.packageName, layout).apply {
                setContentDescription(R.id.wird_button, label)
                setOnClickPendingIntent(R.id.wird_button, press)
                paint(HomeWidget.DAILY_WIRD) { badge(R.id.wird_button, ground = tones.first, icon = tones.second) }
            }
        addView(parent, button)
    }

    /** «أزل صفحة من الختمة», «أزل ٥ دقائق من القراءة»: never more than was added by hand. */
    private fun back(row: WirdCardRow): String {
        val units = min(row.step, row.byHand)
        return when {
            row.tap == PAGES -> context.getString(R.string.widget_daily_wird_back_page, row.name)
            units == 1 -> context.getString(R.string.widget_daily_wird_back_minute, row.name)
            units == 2 -> context.getString(R.string.widget_daily_wird_back_two_minutes, row.name)
            else -> context.getString(R.string.widget_daily_wird_back_minutes, units.toString().digits(), row.name)
        }
    }

    /** A broadcast, not the app: a button writes to the record and redraws without opening anything. */
    private fun press(press: WirdPress): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            press.intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Goes on reading [row], or opens «وردي» for the one of an older version of the app, which had no name. */
    protected fun go(row: WirdCardRow): PendingIntent =
        if (row.id.isEmpty()) open() else context.linkIntent(WIRD_GO_LINK + row.id)

    private companion object {
        /** The ground of a button and its icon. A check to be made has only an outline, in the colour of the icon. */
        val ADD = WidgetTone.ACCENT to WidgetTone.ON_ACCENT
        val QUIET = WidgetTone.PRIMARY to WidgetTone.ON_PRIMARY
        val MARK = WidgetTone.ACCENT to WidgetTone.ACCENT
    }
}

/** In dp: the padding of the panels, and a button. */
internal const val PANEL = 16
internal const val BUTTON = 48

/** In dp: the height of a line of text over what else a widget shows. */
internal const val LOW_NAME = 22

/** In dp, at the usual size of the system's texts. */
internal const val LABEL_TEXT = 13f
internal const val ROW_NAME = 14f

/** The most the texts grow with the reader's size where their place does not grow with them. */
internal const val HEADER_SCALE = 1.3f

/** In dp: the least room for a name beside a −. */
internal const val NAME_ROOM = 84
