package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_alert_and
import com.haithamassoli.aywabayan.ui.wird.WirdAnswer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Exercise both host and Native without requiring a Compose window, location permission or a Quran pack. */
class PrayerPlannerTest {
    private val labels =
        ReminderText(
            listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"),
            listOf("tasbih", "istighfar", "salawat"),
            listOf("first", "second"),
        ) { if (it == Res.string.wird_alert_and) "%1\$s %2\$s" else "label %1\$s" }

    private val midnight = millis("2026-12-13T21:00:00Z")

    private fun millis(utc: String) = Instant.parse(utc).toEpochMilliseconds()

    private fun planner(settings: ReminderSettings) = PrayerPlanner(settings, labels)

    @Test
    fun corruptOrObsoleteSettingsCannotSilentlyScheduleAlerts() {
        for (json in listOf("{", """{"city":"unknown","night":true}""", """{"dailyCount":32,"dailyKinds":[]}""")) {
            assertEquals(ReminderSettings(), readSettings(json))
        }
        assertEquals(emptyList(), planner(ReminderSettings()).events(midnight, 7))
    }

    @Test
    fun liveDisplayOnlyChangesTheWidgetAndUsesTheSelectedZone() {
        val previous = readSettings("""{"city":"London","night":true}""")
        assertEquals(isAppleHost, previous.liveWidget)
        val live = readSettings("""{"city":"London","night":true,"liveWidget":true}""")
        val still = live.copy(liveWidget = false)
        val day = planner(live).days(midnight, 1).single()
        assertTrue(day.liveWidget)
        assertEquals("Europe/London", day.zone)
        assertEquals(day.copy(liveWidget = false), planner(still).days(midnight, 1).single())
        assertEquals(planner(live).events(midnight, 2), planner(still).events(midnight, 2))
        assertTrue(!ReminderSettings(liveWidget = true).enabled)
    }

    @Test
    fun everyCityHasFiveOrderedPrayersInBothSeasons() {
        for (key in locations.keys) {
            val city = planner(ReminderSettings(city = key))
            for (now in listOf(midnight, millis("2026-06-20T12:00:00Z"))) {
                val (today, tomorrow) = city.days(now, 2)
                assertEquals(labels.prayers, today.prayers.map { it.name })
                val times = (today.prayers + tomorrow.prayers).map { it.atMillis }
                assertTrue(times.zipWithNext().all { (a, b) -> a < b }, key)
                assertNotEquals(today.dhikr, tomorrow.dhikr)
                assertNotEquals(today.dua, tomorrow.dua)
            }
        }
    }

    @Test
    fun ammanCalculationAndAsrSelection() {
        val today = planner(ReminderSettings()).days(midnight, 1).single()
        assertEquals(midnight, today.startMillis)
        val hanafi = planner(ReminderSettings(hanafi = true)).days(midnight, 1).single()
        assertTrue(hanafi.prayers[2].atMillis > today.prayers[2].atMillis)
        assertEquals(today.prayers.filterIndexed { i, _ -> i != 2 }, hanafi.prayers.filterIndexed { i, _ -> i != 2 })
        // Sanity check both twilight boundaries in the city's local clock (UTC+3).
        assertTrue(today.prayers.first().atMillis in millis("2026-12-14T02:55:00Z")..millis("2026-12-14T03:10:00Z"))
        assertTrue(today.prayers.last().atMillis in millis("2026-12-14T15:45:00Z")..millis("2026-12-14T16:05:00Z"))
    }

    @Test
    fun scheduledAlertsHaveStableOrderAndAreNotReplayed() {
        val plan = planner(ReminderSettings(prayers = setOf(0), beforeMinutes = 10, iqamaAlert = true))
        val fajr =
            plan
                .days(midnight, 1)
                .single()
                .prayers
                .first()
                .atMillis
        val events = plan.events(midnight, 1)
        assertEquals(listOf(-10L, 0L, 20L), events.map { (it.atMillis - fajr) / 60_000 })
        assertEquals(listOf("dhikr_before", "prayer_fajr", "dhikr_iqama"), events.map { it.sound })
        assertEquals("label Fajr", events.first().title)
        assertEquals(events.takeLast(1), plan.events(fajr, 1))
    }

    @Test
    fun theDefaultSoundNamesEachPrayerAndLeavesItsCompanionsAlone() {
        val plan = planner(readSettings("""{"prayers":[0,1,2,3,4],"iqamaAlert":true}"""))
        val events = plan.events(midnight, 1)
        val adhans = events.filter { it.kind == ReminderKind.ADHAN }.map { it.sound }
        assertEquals(listOf("fajr", "dhuhr", "asr", "maghrib", "isha").map { "prayer_$it" }, adhans)
        assertTrue(events.filter { it.kind == ReminderKind.AROUND_PRAYER }.all { it.sound == "dhikr_iqama" })
    }

    @Test
    fun everyKindStepsThroughAllOfItsTakes() {
        val settings = ReminderSettings(dailyCount = 32)
        val sounds =
            (0..2)
                .flatMap { day ->
                    planner(settings).events(midnight + day * 86_400_000L, 1)
                }.map { it.sound }
        val takes =
            listOf("dhikr_tasbih", "dhikr_tasbih_2", "dhikr_tasbih_3", "dhikr_istighfar", "dhikr_istighfar_2") +
                listOf("dhikr_salawat") + (2..8).map { "dhikr_salawat_$it" }
        assertEquals(takes.toSet(), sounds.toSet())
        assertEquals("dhikr_sleep", spokenClip("sleep", 5))
    }

    @Test
    fun localBedtimeTracksDaylightSavingEvenWhenTheDeviceIsElsewhere() {
        val london = planner(ReminderSettings(city = "London", night = true))
        val events = london.events(millis("2026-03-28T00:00:00Z"), 2)
        assertEquals(millis("2026-03-28T22:00:00Z"), events.first().atMillis)
        assertEquals(millis("2026-03-29T21:00:00Z"), events.last().atMillis)
    }

    @Test
    fun fixedAlertsRotateOnlyTheChosenClipsInsideTheDaytimeWindow() {
        val settings = ReminderSettings(dailyCount = 32, dailyKinds = setOf("salawat"))
        val events = planner(settings).events(midnight, 1)
        assertEquals(32, events.size)
        assertTrue(events.all { it.body == "salawat" })
        val takes = listOf("dhikr_salawat") + (2..8).map { "dhikr_salawat_$it" }
        assertEquals(takes.toSet(), events.map { it.sound }.toSet())
        assertTrue(events.first().atMillis >= millis("2026-12-14T05:00:00Z"))
        assertTrue(events.last().atMillis < millis("2026-12-14T19:00:00Z"))
        assertEquals(32, events.distinctBy { it.atMillis }.size)
    }

    @Test
    fun aBoundedQueueMatchesTheFirstRequestsOfTheFullSchedule() {
        val busy = ReminderSettings(prayers = (0..4).toSet(), dailyCount = 32, afterPrayer = true, iqamaAlert = true)
        for (settings in listOf(busy, ReminderSettings(friday = true))) {
            val plan = planner(settings)
            val full = plan.events(midnight, 40)
            assertEquals(full.take(60), plan.events(midnight, 40, limit = 60))
        }
    }

    @Test
    fun weeklyAndPrayerRelativeDhikrWorkWithoutPrayerNotifications() {
        val once = planner(ReminderSettings(friday = true, reminderSound = "silent")).events(midnight, 7).single()
        assertEquals(millis("2026-12-18T07:00:00Z"), once.atMillis)
        assertEquals("silent", once.sound)
        val plan = planner(ReminderSettings(afterPrayer = true, morning = true, evening = true, night = true))
        val clips = plan.events(midnight, 1).map { it.sound }
        assertEquals(5, clips.count { it == "dhikr_after" })
        assertTrue(clips.containsAll(listOf("dhikr_morning", "dhikr_evening", "dhikr_sleep")))
    }

    @Test
    fun settingsSavedBeforeTheSilentSwitchesLoadWithBothOff() {
        val saved = """{"city":"London","prayers":[0,4],"dua":true,"prayerSound":"tone_01","reminderSound":"silent"}"""
        val settings = readSettings(saved)
        assertEquals("London" to setOf(0, 4), settings.city to settings.prayers)
        assertEquals("tone_01" to "silent", settings.prayerSound to settings.reminderSound)
        assertTrue(!settings.prayerOverSilent && !settings.dhikrOverSilent)
        assertTrue(planner(settings).events(midnight, 2).none { it.overSilent })
        assertTrue(!ReminderSettings(prayerOverSilent = true, dhikrOverSilent = true).enabled)
    }

    @Test
    fun theRemovedDuaRemindersStaySilentAndCostNoOtherSetting() {
        val settings = readSettings("""{"city":"London","prayers":[0],"wasilah":true,"dua":true}""")
        assertEquals("London" to setOf(0), settings.city to settings.prayers)
        // Still the evening before in London, so the first Fajr is on the second day.
        assertEquals(listOf("prayer_fajr"), planner(settings).events(midnight, 2).map { it.sound })
        assertTrue(!readSettings("""{"wasilah":true,"dua":true}""").enabled)
    }

    @Test
    fun eachSilentSwitchOnlyReachesItsOwnReminders() {
        val all =
            ReminderSettings(
                prayers = (0..4).toSet(),
                prayerSound = "adhan_mishary",
                beforeMinutes = 10,
                iqamaAlert = true,
                morning = true,
                evening = true,
                afterPrayer = true,
                dailyCount = 3,
                night = true,
                friday = true,
            )
        val prayer = setOf("adhan_mishary", "dhikr_before", "dhikr_iqama")
        val adhkar =
            setOf("morning", "evening", "after", "tasbih", "istighfar", "salawat", "sleep", "friday")
                .map { "dhikr_$it" }
                .toSet()

        // Takes of one dhikr share its switch, so compare the clips without their take.
        fun clip(sound: String) = sound.replace(Regex("_[2-9]$"), "")

        // A whole week, so the Friday reminder is among them.
        fun heard(settings: ReminderSettings) =
            planner(settings)
                .events(midnight, 7)
                .filter { it.overSilent }
                .map { clip(it.sound) }
                .toSet()
        assertEquals(emptySet(), heard(all))
        assertEquals(prayer, heard(all.copy(prayerOverSilent = true)))
        assertEquals(adhkar, heard(all.copy(dhikrOverSilent = true)))
        assertEquals(prayer + adhkar, heard(all.copy(prayerOverSilent = true, dhikrOverSilent = true)))

        val events = planner(all.copy(prayerOverSilent = true)).events(midnight, 7)
        val kinds = events.groupBy({ it.kind }, { clip(it.sound) }).mapValues { it.value.toSet() }
        assertEquals(setOf("adhan_mishary"), kinds[ReminderKind.ADHAN])
        assertEquals(prayer - "adhan_mishary", kinds[ReminderKind.AROUND_PRAYER])
        assertEquals(adhkar, kinds[ReminderKind.DHIKR])
        // The switches change how a reminder is heard, never which ones are due.
        val plain = planner(all).events(midnight, 7)
        assertEquals(plain, events.map { it.copy(overSilent = false) })
    }

    @Test
    fun theLockScreenGetsThePrayersAheadAcrossMidnight() {
        // 16:00 in Amman: Maghrib and Isha are left today.
        val ahead = planner(ReminderSettings()).upcoming(millis("2026-12-14T13:00:00Z"), 4)
        assertEquals("عمّان", ahead.city)
        assertEquals(listOf("Maghrib", "Isha", "Fajr", "Dhuhr"), ahead.prayers.map { it.name })
        // A prayer that has just begun is no longer ahead.
        val next = planner(ReminderSettings()).upcoming(ahead.prayers.first().atMillis, 1)
        assertEquals("Isha", next.prayers.single().name)
        assertEquals(emptyList(), planner(ReminderSettings()).upcoming(midnight, 0).prayers)
        assertTrue(!readSettings("""{"city":"London"}""").livePrayer)
    }

    @Test
    fun thePortionIsRemindedOfOnItsDaysUntilItIsDone() {
        // 2026-12-14 is a Monday.
        val settings =
            ReminderSettings(portion = true, portionPrayer = null, portionMinute = 21 * 60, portionDays = setOf(1, 2))
        val nine = millis("2026-12-14T18:00:00Z")
        val events = planner(settings).events(midnight, 7)
        assertEquals(listOf(nine, nine + DAY_MILLIS), events.map { it.atMillis })
        assertTrue(events.all { it.kind == ReminderKind.PORTION && !it.overSilent && it.link == "daily" })
        val done = settings.copy(portionDoneDay = (midnight / DAY_MILLIS).toInt() + 1)
        assertEquals(listOf(nine + DAY_MILLIS), planner(done).events(midnight, 7).map { it.atMillis })
        val prayer = settings.copy(portionPrayer = 4)
        val isha =
            planner(prayer)
                .days(midnight, 1)
                .single()
                .prayers
                .last()
                .atMillis
        assertTrue(planner(prayer).events(midnight, 1).single().atMillis > isha)
    }

    @Test
    fun theWirdAndThePortionKeepTheirOwnNotificationsWhenTheyComeTogether() {
        val monday = (midnight / DAY_MILLIS).toInt() + 1
        val settings =
            ReminderSettings(
                portion = true,
                portionPrayer = 4,
                wird = true,
                wirdPrayer = 4,
                wirdDays = listOf(WirdAlert(monday, "ربع ساعة"), WirdAlert(monday + 1, "عشر دقائق", mushaf = false)),
            )
        val events = planner(settings).events(midnight, 3)
        assertEquals(1, events.take(2).distinctBy { it.atMillis }.size)
        assertEquals(3, events.count { it.kind == ReminderKind.PORTION })
        // The third day asks for nothing of the wird.
        val wirds = events.filter { it.kind == ReminderKind.WIRD }
        assertEquals(listOf(monday, monday + 1), wirds.map { it.wirdDay })
        assertEquals(listOf(WirdAnswer.READ, WirdAnswer.PAUSE), wirds.first().answers)
        assertEquals(listOf(WirdAnswer.PAUSE), wirds.last().answers)
        assertTrue(wirds.first().body == "ربع ساعة" && wirds.first().link == "wird")

        val paused = settings.copy(wirdDays = emptyList(), quietUntil = monday + 2)
        assertEquals(1, planner(paused).events(midnight, 3).size)
    }

    @Test
    fun aSurahIsRemindedOfAtItsOwnTimeAndTogetherWithTheOthersAtTheirs() {
        val friday = (midnight / DAY_MILLIS).toInt() + 5
        val parts = listOf("plans", "18", "67", "2")
        val settings =
            ReminderSettings(wird = true, wirdDays = parts.map { WirdAlert(friday, "<$it>", part = it) })

        fun reminders(settings: ReminderSettings) = planner(settings).events(midnight, 7).map { it.wirdPart to it.body }
        // «الكهف» before the sunset that ends its day. «الملك» after Isha, when the others are too by themselves.
        val together = reminders(settings)
        assertEquals(listOf("18", "plans,67,2"), together.map { it.first })
        assertEquals("<plans> <67> <2>", together.last().second)
        val fajr =
            planner(settings)
                .days(midnight, 5)
                .last()
                .prayers
                .first()
        val kahf = planner(settings).events(midnight, 7).first().atMillis
        assertTrue(kahf > fajr.atMillis && kahf < fajr.atMillis + DAY_MILLIS / 4)
        // The others after Asr leave «الملك» its night; the reader's own choice goes before that.
        assertEquals(listOf("18", "plans,2", "67"), reminders(settings.copy(wirdPrayer = 2)).map { it.first })
        val chosen = readSettings("""{"wird":true,"wirdSurahs":{"18":null,"67":{"prayer":null,"minute":300}}}""")
        val own = reminders(chosen.copy(wirdDays = settings.wirdDays))
        assertEquals(listOf("67", "plans,18,2"), own.map { it.first })
        // Planned by a version that knew no parts: the whole day, answered as such.
        val old = settings.copy(wirdDays = listOf(WirdAlert(friday, "")))
        assertEquals(listOf(""), reminders(old).map { it.first })
    }

    private companion object {
        const val DAY_MILLIS = 86_400_000L
    }
}
