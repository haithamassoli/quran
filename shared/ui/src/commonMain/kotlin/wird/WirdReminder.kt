package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.reminders.ReminderTime
import com.haithamassoli.aywabayan.core.reminders.surahTime
import com.haithamassoli.aywabayan.core.reminders.wirdTime
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundGroup
import com.haithamassoli.aywabayan.ui.hifz.ReminderRows
import com.haithamassoli.aywabayan.ui.hifz.TimeRow
import com.haithamassoli.aywabayan.ui.hifz.reminderTimes
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_reminder_when
import com.haithamassoli.aywabayan.ui.resources.wird_reminder
import com.haithamassoli.aywabayan.ui.resources.wird_reminder_hint
import com.haithamassoli.aywabayan.ui.resources.wird_reminder_hint_surahs
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** The reminder where a new wird is looked at, for its first week. After that it is one of the plans' settings. */
@Composable
internal fun ReminderOffer(now: WirdShown) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    // Kept while the screen is open: turned on, it unfolds when it comes.
    val offered = rememberSaveable { !settings.wird }
    val began =
        now.record.run { reading + tafsir + khatmaDays + surahs.values.flatten() }.minOfOrNull { it.from } ?: return
    if (offered && !now.on.paused && now.today - began < DAYS_IN_WEEK) RoundGroup { WirdReminderRows(now.current) }
}

/**
 * The reminder of [wirds], together after a prayer or at a time, and of the surahs among them at their own: rows of a
 * group of settings.
 *
 * @param icon shown where the rows stand among reminders of other things.
 * @param asksAccess whether the row that allows notifications comes with them, where nothing else on the page does.
 */
@Composable
internal fun WirdReminderRows(
    wirds: List<WirdOne>,
    icon: DrawableResource? = null,
    asksAccess: Boolean = true,
) {
    val settings by Reminders.settings.collectAsStateWithLifecycle()
    val surahs = wirds.mapNotNull { it.surah }
    // A surah that is the only wird needs one time and not two, whichever it has.
    val alone = wirds.size == 1
    val together = surahs.isEmpty() || surahs.size < wirds.size || surahs.any { settings.surahTime(it) == null }
    val times =
        surahs.map { settings.surahTime(it) ?: settings.wirdTime } + listOf(settings.wirdTime).filter { together }
    ReminderRows(
        stringResource(Res.string.wird_reminder),
        stringResource(
            if (times.toSet().size > 1) Res.string.wird_reminder_hint_surahs else Res.string.wird_reminder_hint,
        ),
        settings.wird,
        icon,
        asksAccess,
        { Reminders.save(settings.copy(wird = it)) },
    ) {
        if (together) {
            TimeRow(stringResource(Res.string.hifz_reminder_when), settings.wirdTime, reminderTimes, icon != null) {
                Reminders.save(
                    settings.copy(
                        wirdPrayer = it.prayer,
                        wirdMinute = if (it.prayer == null) it.minute else settings.wirdMinute,
                    ),
                )
            }
        }
        for (surah in surahs) {
            val at = settings.surahTime(surah)
            if (alone && at == null) continue
            TimeRow(
                surahTitle(surah),
                at,
                if (alone) reminderTimes else listOf(null) + reminderTimes,
                indented = icon != null,
            ) { Reminders.save(settings.copy(wirdSurahs = settings.wirdSurahs + (surah to it))) }
        }
    }
}

/** When the reader would be reminded of a wird of this [surah], or of any other. */
internal fun ReminderSettings.timeOf(surah: Int?): ReminderTime = surah?.let(::surahTime) ?: wirdTime

/** Turns the reminder of the wirds on, at the times it has. */
internal fun remindOfWirds() = Reminders.save(Reminders.settings.value.copy(wird = true))
