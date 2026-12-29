package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.reminders.ReminderEvent
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.reminders.ReminderText
import com.haithamassoli.aywabayan.core.reminders.ReminderWords
import kotlinx.serialization.builtins.ListSerializer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

/** The planner is tested with the apps; here it runs with the time zones JavaScript gets from js-joda. */
class RemindersTest {
    private val words = ReminderWords("title", "body")
    private val text =
        ReminderText(
            prayers = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"),
            adhkar = listOf("tasbih", "istighfar", "salawat"),
            duas = listOf("dua"),
            am = "ص",
            pm = "م",
            jumuah = "Jumuah",
            myLocation = "here",
            prayer = "%1\$s",
            now = "now",
            before = "before",
            iqama = "iqama",
            morning = words,
            evening = words,
            afterPrayer = words,
            night = words,
            friday = words,
            dhikrTitle = "dhikr",
            portion = words,
            wirdTitle = "wird",
            wirdAnd = "%1\$s %2\$s",
        )
    private val book =
        ReminderBook(
            listOf(
                listOf("Amman", "عمّان", "الأردن", "JO", "31.9552", "35.9450", "Asia/Amman", "Amman"),
                listOf("London", "لندن", "المملكة المتحدة", "GB", "51.5085", "-0.1257", "Europe/London", "London"),
            ).joinToString("\n") { it.joinToString("\t") },
            json.encodeToString(ReminderText.serializer(), text),
        )

    private fun at(utc: String) = Instant.parse(utc).toEpochMilliseconds().toDouble()

    private fun planned(
        city: String,
        from: String,
    ) = json
        .decodeFromString(
            ListSerializer(ReminderEvent.serializer()),
            book.events("""{"city":"$city","prayers":[0],"night":true}""", at(from), 2, 60),
        ).map { it.sound to it.atMillis }

    // The times the JVM planner gives. London's clocks go forward on 2026-03-29, so ten at night comes an hour sooner.
    @Test
    fun plansWhatTheAppsPlan() {
        assertEquals(
            listOf(
                "prayer_fajr" to 1_774_670_940_000,
                "dhikr_sleep" to at("2026-03-28T22:00:00Z").toLong(),
                "prayer_fajr" to 1_774_757_220_000,
                "dhikr_sleep" to at("2026-03-29T21:00:00Z").toLong(),
            ),
            planned("London", "2026-03-28T00:00:00Z"),
        )
        assertEquals("prayer_fajr" to 1_774_663_680_000, planned("Amman", "2026-03-28T00:00:00Z").first())
    }

    @Test
    fun jsonThatIsNoSettingsCountsAsTheDefaults() {
        val defaults = json.encodeToString(ReminderSettings.serializer(), ReminderSettings())
        for (stored in listOf(
            "",
            "{",
            """{"city":"Atlantis","night":true}""",
        )) {
            assertEquals(defaults, book.read(stored))
        }
        assertEquals("jordan", book.method(""))
    }

    @Test
    fun aSurahHasItsOwnTimeUntilTheReaderPutsItWithTheOthers() {
        assertEquals("""{"prayer":0,"minute":0}""", book.surahTime("", 18))
        assertNull(book.surahTime("", 2))
        assertNull(book.surahTime("""{"wirdSurahs":{"18":null}}""", 18))
    }

    @Test
    fun theRecordsSayWhatTheSettingsNeed() {
        val today = 20_801
        val everyDay = "[0,1,2,3,4,5,6]"
        val wird = emptyWird().after("""{"type":"surah","surah":67,"weekdays":$everyDay}""", today)
        assertContentEquals(
            arrayOf(today, today + 1),
            JSON.parse<Array<dynamic>>(wird.asks(today, 1)).map { it.day as Int }.toTypedArray(),
        )
        assertNull(wird.quietUntil(today))
        val paused = wird.after("""{"type":"pause","days":3}""", today)
        assertEquals("[]", paused.asks(today, 1))
        assertEquals(today + 3, paused.quietUntil(today))
        assertEquals("""{"days":[],"doneDay":null}""", emptyHifz().reminds())
    }
}
