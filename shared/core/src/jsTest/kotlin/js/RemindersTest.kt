package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.reminders.ReminderEvent
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.reminders.ReminderText
import com.haithamassoli.aywabayan.core.reminders.ReminderWords
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.serialization.builtins.ListSerializer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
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

    /**
     * The table of the reminders covers some years only, and is wrong after them without an error. When this fails, it
     * needs a newer version of the package or a longer range. Measured by the package's whole table, for every zone a
     * device can name; Node's own `Intl` may know older rules than the package.
     */
    @Test
    fun theTimeZonesAreRightForTenYears() {
        // Creating the book loaded the table of the reminders, and this makes kotlinx-datetime read it, once and for
        // all: the whole one, loaded next, takes its place in js-joda alone.
        TimeZone.of(JSON.parse<dynamic>(book.place("")).zone as String)
        val require = js("process.getBuiltinModule('node:module').createRequire(process.cwd() + '/')")
        require("@js-joda/timezone")
        val joda = require("@js-joda/core")

        val now = Clock.System.now().toEpochMilliseconds()
        val end = now + (10 * 366).days.inWholeMilliseconds
        val ids = joda.ZoneRulesProvider.getAvailableZoneIds().unsafeCast<Array<String>>()
        assertTrue(ids.size > 400)
        val wrong =
            ids.filterNot { id ->
                val zone = TimeZone.of(id)
                val rules = joda.ZoneId.of(id).rules()

                fun moment(at: Long) = joda.Instant.ofEpochMilli(at.toDouble())

                // Now, the last moment before each change of the clocks, and the change itself.
                val changes =
                    generateSequence(now) { at ->
                        val next = rules.nextTransition(moment(at))
                        if (next == null) null else (next.instant().toEpochMilli() as Double).toLong()
                    }.takeWhile { it < end }
                changes.flatMap { sequenceOf(it - 1, it) }.all { at ->
                    val offset = zone.offsetAt(Instant.fromEpochMilliseconds(at)).totalSeconds
                    offset == rules.offset(moment(at)).totalSeconds() as Int
                }
            }
        assertEquals(emptyList(), wrong)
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
