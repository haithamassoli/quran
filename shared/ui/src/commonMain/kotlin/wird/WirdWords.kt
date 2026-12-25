package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.reminders.WirdAlert
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_alert_and
import com.haithamassoli.aywabayan.ui.resources.wird_alert_khatma
import com.haithamassoli.aywabayan.ui.resources.wird_alert_open
import com.haithamassoli.aywabayan.ui.resources.wird_alert_reading
import com.haithamassoli.aywabayan.ui.resources.wird_alert_tafsir
import com.haithamassoli.aywabayan.ui.resources.wird_answer_pause
import com.haithamassoli.aywabayan.ui.resources.wird_answer_read
import com.haithamassoli.aywabayan.ui.resources.wird_answer_undo
import com.haithamassoli.aywabayan.ui.resources.wird_answer_week
import com.haithamassoli.aywabayan.ui.resources.wird_answered_pause
import com.haithamassoli.aywabayan.ui.resources.wird_answered_read
import com.haithamassoli.aywabayan.ui.resources.wird_answered_read_body
import com.haithamassoli.aywabayan.ui.resources.wird_done
import com.haithamassoli.aywabayan.ui.resources.wird_of_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_open_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_open_pages
import com.haithamassoli.aywabayan.ui.resources.wird_paused
import com.haithamassoli.aywabayan.ui.resources.wird_paused_until
import com.haithamassoli.aywabayan.ui.resources.wird_rest
import com.haithamassoli.aywabayan.ui.resources.wird_tomorrow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * What the widget and the notification of the wird say, worked out weeks ahead: the system shows them when the app is
 * not there to ask. [read] reads a string with its arguments, with no composition around.
 */
internal class WirdWords(
    private val read: suspend (StringResource, Array<out Any>) -> String = { text, values -> getString(text, *values) },
) {
    private suspend fun say(
        text: StringResource,
        vararg values: Any,
    ) = read(text, values)

    /** The week of [local] from its first day, and the days after today. The day itself is the record's own. */
    suspend fun cards(
        record: WirdRecord,
        local: Int,
    ): List<WirdCardDay> {
        val today = record.today(local)
        val shown =
            (today..today + DAYS_AHEAD).firstNotNullOfOrNull { wirdOn(record, it, today).main?.kind }
                ?: return emptyList()
        return (weekStart(local)..local + DAYS_AHEAD).map { day ->
            // A day lived twice on a trip shows the later one's reading, where the next minutes are counted too.
            val on = wirdOn(record, if (day == local) today else day, today)
            val stand =
                on.stands.find { it.kind == shown } ?: WirdStand(shown, WirdState.NONE, shown == WirdKind.KHATMA)
            val (tap, step, tapped) =
                when {
                    shown == WirdKind.TAFSIR -> Triple(TAFSIR, MINUTES_A_TAP, on.read.taps.tafsir)
                    stand.pages -> Triple(PAGES, 1, on.read.taps.pages)
                    else -> Triple(MINUTES, MINUTES_A_TAP, on.read.taps.minutes)
                }
            WirdCardDay(
                day = day,
                state = stand.state.name.lowercase(),
                value = stand.value,
                target = stand.target,
                detail = stand.detail(),
                done = say(Res.string.wird_done),
                tap = tap,
                step = step,
                tapped = tapped,
                alone = on.stands.none { it.pending && it.kind != shown },
            )
        }
    }

    private suspend fun WirdStand.detail(): String =
        when (state) {
            WirdState.NONE, WirdState.REST -> say(Res.string.wird_rest)
            WirdState.PAUSED -> say(Res.string.wird_paused)
            WirdState.DONE -> say(Res.string.wird_done)
            WirdState.OPEN -> say(if (pages) Res.string.wird_open_pages else Res.string.wird_open_minutes)
            else -> say(Res.string.wird_of_minutes, amountAfter(target, pages))
        }

    /** What each of the coming days asks for, while it has not got it. */
    suspend fun alerts(
        record: WirdRecord,
        local: Int,
    ): List<WirdAlert> {
        val today = record.today(local)
        return (local..local + DAYS_AHEAD).mapNotNull { day ->
            val on = wirdOn(record, if (day == local) today else day, today)
            val pending = on.stands.filter { it.pending }
            val open = on.stands.any { it.state == WirdState.OPEN && it.value == 0 }
            when {
                on.paused -> null
                pending.isNotEmpty() -> WirdAlert(day, asked(pending), pending.any { it.kind != WirdKind.TAFSIR })
                open && !on.done -> WirdAlert(day, say(Res.string.wird_alert_open), mushaf = false)
                else -> null
            }
        }
    }

    /** «١٥ دقيقة من القراءة، و٤ صفحات من ختمتك». The whole portion and not what is left, so that it stands all day. */
    private suspend fun asked(stands: List<WirdStand>): String =
        stands
            .map {
                val part =
                    when (it.kind) {
                        WirdKind.KHATMA -> Res.string.wird_alert_khatma
                        WirdKind.READING -> Res.string.wird_alert_reading
                        WirdKind.TAFSIR -> Res.string.wird_alert_tafsir
                    }
                say(part, amount(it.target, it.pages))
            }.reduce { all, next -> say(Res.string.wird_alert_and, all, next) }

    suspend fun label(answer: WirdAnswer): String =
        say(
            when (answer) {
                WirdAnswer.READ -> Res.string.wird_answer_read
                WirdAnswer.PAUSE -> Res.string.wird_answer_pause
                WirdAnswer.WEEK -> Res.string.wird_answer_week
                WirdAnswer.UNDO -> Res.string.wird_answer_undo
            },
        )

    suspend fun readReply(
        day: Int,
        undo: String,
    ) = WirdReply(
        say(Res.string.wird_answered_read),
        say(Res.string.wird_answered_read_body),
        // Nothing was left to add, so there is nothing to take back.
        listOfNotNull(WirdAnswer.UNDO.takeIf { undo.isNotEmpty() }),
        day,
        undo,
    )

    suspend fun pauseReply(
        day: Int,
        today: Int,
        days: Int,
        undo: String,
    ) = WirdReply(
        say(Res.string.wird_answered_pause, say(DayForms.of(days), days.toArabicIndicDigits())),
        say(Res.string.wird_paused_until, dayName(today + days, today)),
        listOfNotNull(WirdAnswer.WEEK.takeIf { days < DAYS_IN_A_WEEK }, WirdAnswer.UNDO),
        day,
        undo,
    )

    /** «١٥ دقيقة», «٤ صفحات». */
    private suspend fun amount(
        n: Int,
        pages: Boolean,
    ): String = say(formsOf(pages).of(n), n.toArabicIndicDigits())

    private suspend fun amountAfter(
        n: Int,
        pages: Boolean,
    ): String = say(formsAfter(pages).of(n), n.toArabicIndicDigits())

    /** «الأحد» for a day of the coming week, «غدًا» for the next one, and the date for one further off or past. */
    private suspend fun dayName(
        day: Int,
        today: Int,
    ): String =
        when (day - today) {
            1 -> say(Res.string.wird_tomorrow)
            in 2..DAYS_NAMED -> say(WeekdayNames[weekdayOf(day)])
            else -> DateWords(day, today).run { say(form, date, say(month), year) }
        }
}

internal const val PAGES = "pages"
internal const val MINUTES = "minutes"
internal const val TAFSIR = "tafsir"
private const val MINUTES_A_TAP = 5
private const val DAYS_IN_A_WEEK = 7

/** As far as the reminders are planned. */
private const val DAYS_AHEAD = 40
