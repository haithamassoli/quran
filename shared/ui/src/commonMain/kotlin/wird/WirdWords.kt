package com.haithamassoli.aywabayan.ui.wird

import com.haithamassoli.aywabayan.core.reminders.WirdAlert
import com.haithamassoli.aywabayan.core.reminders.WirdAnswer
import com.haithamassoli.aywabayan.core.reminders.part
import com.haithamassoli.aywabayan.core.reminders.wirdAsks
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.today
import com.haithamassoli.aywabayan.core.wird.weekdayOf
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
import com.haithamassoli.aywabayan.ui.resources.wird_paused_until
import com.haithamassoli.aywabayan.ui.resources.wird_tomorrow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * What the widget ([cards]) and the notification of the wird say, worked out weeks ahead: the system shows them when the app is
 * not there to ask. [read] reads a string with its arguments, with no composition around.
 */
internal class WirdWords(
    private val read: suspend (StringResource, Array<out Any>) -> String = { text, values -> getString(text, *values) },
) {
    suspend fun say(
        text: StringResource,
        vararg values: Any,
    ) = read(text, values)

    suspend fun nameOf(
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
    suspend fun counted(
        n: Int,
        forms: CountForms,
    ): String = say(forms.of(n), n.toArabicIndicDigits())

    /** «الأحد» for a day of the coming week, «غدًا» for the next one, and the date for one further off or past. */
    suspend fun dayName(
        day: Int,
        today: Int,
    ): String =
        when (day - today) {
            1 -> say(Res.string.wird_tomorrow)
            in 2..DAYS_NAMED -> say(WeekdayNames[weekdayOf(day)])
            else -> DateWords(day, today).run { say(form, date, say(month), year) }
        }
}

/** As far as the reminders are planned. */
internal const val DAYS_AHEAD = 40
