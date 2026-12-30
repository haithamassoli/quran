package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.reminders.WirdAlert
import com.haithamassoli.aywabayan.core.reminders.WirdAnswer
import com.haithamassoli.aywabayan.core.reminders.part
import com.haithamassoli.aywabayan.core.reminders.wirdAsks
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdDay
import com.haithamassoli.aywabayan.core.wird.WirdItem
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdLater
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.core.wird.readOn
import com.haithamassoli.aywabayan.core.wird.secondsByHand
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.weekStart
import com.haithamassoli.aywabayan.core.wird.weekdayOf
import com.haithamassoli.aywabayan.core.wird.whole
import com.haithamassoli.aywabayan.core.wird.wirdAgendas
import com.haithamassoli.aywabayan.core.wird.wirdOn
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.DateWords
import com.haithamassoli.aywabayan.ui.hifz.DayForms
import com.haithamassoli.aywabayan.ui.hifz.WeekdayNames
import com.haithamassoli.aywabayan.ui.hifz.surahName
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.recite_surah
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
import com.haithamassoli.aywabayan.ui.resources.wird_legend_done
import com.haithamassoli.aywabayan.ui.resources.wird_of_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_offer_open
import com.haithamassoli.aywabayan.ui.resources.wird_open_minutes
import com.haithamassoli.aywabayan.ui.resources.wird_open_pages
import com.haithamassoli.aywabayan.ui.resources.wird_pause
import com.haithamassoli.aywabayan.ui.resources.wird_paused
import com.haithamassoli.aywabayan.ui.resources.wird_paused_until
import com.haithamassoli.aywabayan.ui.resources.wird_rest
import com.haithamassoli.aywabayan.ui.resources.wird_surah_done
import com.haithamassoli.aywabayan.ui.resources.wird_surah_due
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
        val ahead = wirdAgendas(record, today..local + DAYS_AHEAD, today).associateBy { it.day }
        if (ahead.values.all { it.items.isEmpty() && it.later.isEmpty() }) return emptyList()
        return (weekStart(local)..local + DAYS_AHEAD).map { day ->
            // A day lived twice on a trip shows the later one's reading, where the next minutes are counted too.
            val agenda = ahead[if (day == local) today else day]
            val whole = agenda?.whole ?: wirdOn(record, day, today).whole
            val paused = whole.state == WirdState.PAUSED
            WirdCardDay(
                day = day,
                state = whole.state.id,
                done = whole.done,
                asked = whole.asked,
                share = whole.share,
                finished = say(Res.string.wird_done),
                note = say(if (paused) Res.string.wird_paused else Res.string.wird_rest),
                rows =
                    agenda.takeIf { day >= local }?.run {
                        val read = record.readOn(this.day)
                        items.map { it.row(read, record.secondsByHand(this.day)) } + later.map { it.row(day) }
                    } ?: emptyList(),
            )
        }
    }

    private suspend fun WirdItem.row(
        read: WirdDay,
        pageSeconds: Int,
    ): WirdCardRow {
        val surah = stand.surah
        val timed = stand.kind == WirdKind.READING && !stand.pages
        val taps = read.taps
        val (tap, tapped, byHand) =
            when {
                surah != null -> {
                    Triple(surahTap(surah), taps.surahs[surah] ?: 0, if (surah in read.handSurahs) 1 else 0)
                }

                stand.kind == WirdKind.TAFSIR -> {
                    Triple(TAFSIR, taps.tafsir - taps.tafsirBack, read.handTafsir)
                }

                stand.pages -> {
                    Triple(PAGES, taps.pages - taps.pagesBack, read.handPages)
                }

                else -> {
                    Triple(MINUTES, taps.minutes - taps.minutesBack, read.handMinutes)
                }
            }
        val open = stand.state == WirdState.OPEN
        return WirdCardRow(
            id = idOf(stand.kind, surah),
            name = nameOf(stand.kind, surah),
            state = stand.state.id,
            value = stand.value,
            target = stand.target,
            first = first ?: 0,
            last = last ?: 0,
            whole =
                when {
                    stand.state == WirdState.PAUSED -> say(Res.string.wird_pause)
                    surah != null -> say(Res.string.wird_surah_due)
                    open -> say(Res.string.wird_offer_open)
                    else -> counted(stand.target, formsOf(stand.pages))
                },
            detail =
                when {
                    open -> say(if (stand.pages) Res.string.wird_open_pages else Res.string.wird_open_minutes)
                    else -> say(Res.string.wird_of_minutes, counted(stand.target, formsAfter(stand.pages)))
                },
            finished = say(if (surah != null) Res.string.wird_surah_done else Res.string.wird_legend_done),
            tap = tap,
            step = if (stand.pages) 1 else MINUTES_A_TAP,
            tapped = tapped,
            byHand = byHand,
            seconds = if (timed) read.readSeconds else 0,
            pageSeconds = if (timed) pageSeconds else 0,
            part = stand.part,
        )
    }

    /** A wird that [today] does not ask for: a widget of its own still says when it comes. */
    private suspend fun WirdLater.row(today: Int): WirdCardRow {
        val on = dayName(day, today)
        return WirdCardRow(
            id = idOf(kind, surah),
            name = nameOf(kind, surah),
            state = WirdState.REST.id,
            value = 0,
            target = 0,
            first = 0,
            last = 0,
            whole = on,
            detail = on,
            finished = on,
            tap = "",
            step = 0,
            tapped = 0,
            byHand = 0,
            seconds = 0,
            pageSeconds = 0,
            part = "",
        )
    }

    private suspend fun nameOf(
        kind: WirdKind,
        surah: Int?,
    ): String = if (surah == null) say(kind.label) else named(surah)

    /** «سورة الكهف». */
    private suspend fun named(surah: Int) = say(Res.string.recite_surah, surahName(surah))

    /** What each of the coming days asks for, while it has not got it, each surah apart: it may have its own time. */
    suspend fun alerts(
        record: WirdRecord,
        local: Int,
    ): List<WirdAlert> =
        wirdAsks(record, local, DAYS_AHEAD).map { ask ->
            val body = if (ask.open) say(Res.string.wird_alert_open) else asked(ask.stands)
            WirdAlert(ask.day, body, ask.stands.any { it.kind != WirdKind.TAFSIR }, ask.part)
        }

    /** «١٥ دقيقة من القراءة، و٤ صفحات من ختمتك». The whole portion and not what is left, so that it stands all day. */
    private suspend fun asked(stands: List<WirdStand>): String =
        stands
            .map { stand ->
                val part =
                    when (stand.kind) {
                        WirdKind.KHATMA -> Res.string.wird_alert_khatma
                        WirdKind.READING -> Res.string.wird_alert_reading
                        WirdKind.TAFSIR -> Res.string.wird_alert_tafsir
                        WirdKind.SURAH -> null
                    }
                part?.let { say(it, counted(stand.target, formsOf(stand.pages))) }
                    ?: stand.surah?.let { named(it) }.orEmpty()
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
        say(Res.string.wird_answered_pause, counted(days, DayForms)),
        say(Res.string.wird_paused_until, dayName(today + days, today)),
        listOfNotNull(WirdAnswer.WEEK.takeIf { days < DAYS_IN_WEEK }, WirdAnswer.UNDO),
        day,
        undo,
    )

    /** «١٥ دقيقة», «٤ صفحات». */
    private suspend fun counted(
        n: Int,
        forms: CountForms,
    ): String = say(forms.of(n), n.toArabicIndicDigits())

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

/** «khatma», «surah:18»: what a row of the widget is called on every day. */
private fun idOf(
    kind: WirdKind,
    surah: Int?,
): String = listOfNotNull(kind.name.lowercase(), surah).joinToString(":")

private val WirdState.id get() = name.lowercase()

private const val MINUTES_A_TAP = 5

/** As far as the reminders are planned. */
private const val DAYS_AHEAD = 40
