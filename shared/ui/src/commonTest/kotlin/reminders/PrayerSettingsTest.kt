package com.haithamassoli.aywabayan.ui.reminders

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** The place, method, adjustments and iqama a reader sets, and what the prayer card shows from them. */
class PrayerSettingsTest {
    private val labels =
        ReminderText(
            listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"),
            listOf("tasbih", "istighfar", "salawat"),
            listOf("first", "second"),
        ) { "label" }

    // Monday 14 December 2026, midnight in Amman.
    private val monday = millis("2026-12-13T21:00:00Z")
    private val minute = 60_000L

    private fun millis(utc: String) = Instant.parse(utc).toEpochMilliseconds()

    private fun today(
        settings: ReminderSettings,
        now: Long = monday,
    ) = PrayerPlanner(settings, labels).days(now, 1).single()

    private fun times(settings: ReminderSettings) = today(settings).prayers.map { it.atMillis }

    @Test
    fun citiesChosenBeforeTheListGrewKeepTheirIds() {
        val earlier =
            listOf(
                "Amman",
                "Mecca",
                "Medina",
                "Riyadh",
                "Jerusalem",
                "Cairo",
                "Dubai",
                "Kuwait",
                "Doha",
                "Baghdad",
                "Beirut",
                "Damascus",
                "Istanbul",
                "London",
                "NewYork",
                "KualaLumpur",
                "Jakarta",
                "Karachi",
                "Casablanca",
            )
        assertTrue(locations.keys.containsAll(earlier))
        assertEquals("Asia/Amman", locations.getValue("Amman").zone)
    }

    @Test
    fun everyCityHasAZoneAndAMethodThisAppKnows() {
        assertTrue(locations.size > 400)
        for (city in locations.values) {
            TimeZone.of(city.zone)
            assertTrue(city.method in prayerMethods, city.id)
            assertTrue(city.coordinates.latitude in -90.0..90.0 && city.coordinates.longitude in -180.0..180.0)
        }
    }

    @Test
    fun searchFoldsTheSpellingsReadersType() {
        assertEquals("Amman", searchCities("عمان").first().id)
        assertEquals("Amman", searchCities("AMMAN").first().id)
        assertTrue(searchCities("القاهره").any { it.id == "Cairo" })
        assertTrue(searchCities("الاردن").all { it.countryCode == "JO" })
        assertTrue(searchCities("طرابلس").map { it.id }.containsAll(listOf("TripoliLebanon", "TripoliLibya")))
        assertTrue(searchCities("طرابلس ليبيا").single().id == "TripoliLibya")
        assertEquals(sortedCities, searchCities("  "))
        assertTrue(searchCities("xyzzy").isEmpty())
        // The spelling a reader knows, not only GeoNames' own.
        assertEquals("Mecca", searchCities("mecca").first().id)
        assertEquals("Karak", searchCities("karak").first().id)
        assertEquals("Cologne", searchCities("cologne").first().id)
    }

    @Test
    fun earlierIqamaMinutesBecomeTheIqamaOfEveryPrayer() {
        val migrated = readSettings("""{"prayers":[0],"iqamaMinutes":10}""")
        assertEquals(List(5) { 10 }, migrated.iqama)
        assertTrue(migrated.iqamaAlert)
        val off = readSettings("""{"prayers":[0],"iqamaMinutes":0}""")
        assertEquals(DEFAULT_IQAMA, off.iqama)
        assertTrue(!off.iqamaAlert)
        // A setting saved after the change keeps its own values.
        val current = readSettings("""{"iqamaMinutes":10,"iqama":[1,2,3,4,5]}""")
        assertEquals(listOf(1, 2, 3, 4, 5), current.iqama)
    }

    @Test
    fun outOfRangeValuesFallBackToTheDefaults() {
        for (json in listOf(
            """{"adjustments":[0,0,0,0]}""",
            """{"adjustments":[31,0,0,0,0]}""",
            """{"iqama":[0,0,0,0,61]}""",
            """{"method":"unknown"}""",
            """{"method":"custom","customFajr":25.0}""",
            """{"city":"device"}""",
            """{"elapsedMinutes":7}""",
        )) {
            assertEquals(ReminderSettings(), readSettings(json), json)
        }
    }

    @Test
    fun adjustmentsMoveOnlyTheirOwnPrayer() {
        val base = times(ReminderSettings())
        val moved = times(ReminderSettings(adjustments = listOf(3, 0, 0, 0, -2)))
        assertEquals(listOf(3L, 0L, 0L, 0L, -2L), moved.zip(base) { a, b -> (a - b) / minute })
    }

    @Test
    fun theIqamaFollowsEachPrayerAndItsReminder() {
        val settings = ReminderSettings(prayers = (0..4).toSet(), iqama = listOf(25, 10, 10, 0, 15), iqamaAlert = true)
        val day = today(settings)
        assertEquals(listOf(25L, 10L, 10L, 0L, 15L), day.prayers.map { (it.iqamaAtMillis - it.atMillis) / minute })
        val reminders = PrayerPlanner(settings, labels).events(monday, 1).filter { it.sound == "dhikr_iqama" }
        // No reminder for an iqama at the adhan itself.
        assertEquals(listOf(0, 1, 2, 4).map { day.prayers[it].iqamaAtMillis }, reminders.map { it.atMillis })
        val silent = PrayerPlanner(settings.copy(iqamaAlert = false), labels).events(monday, 1)
        assertTrue(silent.none { it.sound == "dhikr_iqama" })
    }

    @Test
    fun theShiaMethodsWaitForTheRedSkyAtMaghrib() {
        val sunset = times(ReminderSettings(method = "mwl"))[3]
        val jafari = times(ReminderSettings(method = "jafari"))[3]
        assertTrue((jafari - sunset) / minute in 12L..25L, "${(jafari - sunset) / minute}")
        val adjusted = times(ReminderSettings(method = "jafari", adjustments = listOf(0, 0, 0, 4, 0)))[3]
        assertEquals(4L, (adjusted - jafari) / minute)
    }

    @Test
    fun aCustomMethodUsesTheReadersAngles() {
        val mwl = times(ReminderSettings(method = "mwl"))
        val custom = times(ReminderSettings(method = CUSTOM_METHOD, customFajr = 18.0, customIsha = 17.0))
        assertEquals(mwl[0], custom[0])
        assertEquals(mwl[4], custom[4])
        val later = times(ReminderSettings(method = CUSTOM_METHOD, customFajr = 15.0, customIsha = 15.0))
        assertTrue(later[0] > custom[0] && later[4] < custom[4])
    }

    @Test
    fun autoPicksTheMethodOfTheCountry() {
        assertEquals("morocco", ReminderSettings(city = "Casablanca").place().method)
        assertEquals("uoif", ReminderSettings(city = "Paris").place().method)
        assertEquals("mwl", ReminderSettings(city = "Berlin").place().method)
        assertEquals(prayerMethods.getValue("jordan"), ReminderSettings().method())
    }

    @Test
    fun theDevicePositionIsNamedAfterTheCityItIsIn() {
        val near = DevicePlace(31.96, 35.91, "Asia/Amman", monday)
        val day = today(ReminderSettings(city = DEVICE_CITY, device = near))
        assertEquals("عمّان", day.city)
        assertEquals("Asia/Amman", day.zone)
        // Away from every city the position keeps its own coordinates and the phone's zone.
        val sea = DevicePlace(30.5, 33.0, "Africa/Cairo", monday)
        val far = ReminderSettings(city = DEVICE_CITY, device = sea)
        assertEquals("label", today(far).city)
        assertEquals("Africa/Cairo", today(far).zone)
        assertEquals(30.5 to 33.0, far.place().coordinates.let { it.latitude to it.longitude })
        assertNotNull(
            readSettings(
                """{"city":"device","device":{"latitude":31.96,"longitude":35.91,"zone":"Asia/Amman","atMillis":0}}""",
            ).device,
        )
    }

    @Test
    fun dhuhrIsJumuahOnFridaysOnlyWhenAsked() {
        val friday = millis("2026-12-17T21:00:00Z")
        assertEquals("label", today(ReminderSettings(), friday).prayers[1].name)
        assertEquals("Dhuhr", today(ReminderSettings(jumuah = false), friday).prayers[1].name)
        assertEquals("Dhuhr", today(ReminderSettings()).prayers[1].name)
    }

    @Test
    fun theCardCountsToTheIqamaThenShowsTheTimeSinceTheAdhan() {
        val settings = ReminderSettings(iqamaCountdown = true, elapsedMinutes = 10)
        val planner = PrayerPlanner(settings, labels)
        val (yesterday, day, tomorrow) = planner.days(monday, 3, first = -1)
        val dhuhr = day.prayers[1]

        fun moment(
            at: Long,
            with: ReminderSettings = settings,
        ) = prayerMoment(at, yesterday, day, tomorrow, with)
        val iqama = moment(dhuhr.atMillis + 5 * minute)
        assertEquals(MomentKind.IQAMA to 10 * minute, iqama.kind to iqama.millis)
        val since = moment(dhuhr.iqamaAtMillis + 5 * minute)
        assertEquals(MomentKind.ELAPSED to 20 * minute, since.kind to since.millis)
        val next = moment(dhuhr.iqamaAtMillis + 11 * minute)
        assertEquals(MomentKind.NEXT to "Asr", next.kind to next.prayer.name)
        val plain = ReminderSettings(showElapsed = false)
        assertEquals(MomentKind.NEXT, moment(dhuhr.atMillis + minute, plain).kind)
        val night = moment(day.prayers[4].atMillis + 2 * 60 * minute, plain)
        assertTrue(night.tomorrow && night.prayer == tomorrow.prayers[0])
    }

    @Test
    fun anIqamaPastMidnightIsStillCountedDown() {
        // Isha at 23:55 with its iqama twenty minutes later: at 00:05 the card still waits for that iqama.
        val isha = monday - 5 * minute

        fun day(
            start: Long,
            ishaAt: Long,
        ) = ReminderDay(
            start,
            "city",
            List(5) { i ->
                val at = if (i == 4) ishaAt else start + (i + 5) * 60 * minute
                PrayerTime(at, "p$i", "", at + 20 * minute, "")
            },
            "",
            "",
            false,
            "Asia/Amman",
        )
        val yesterday = day(monday - 24 * 60 * minute, isha)
        val today = day(monday, monday + 19 * 60 * minute)
        val tomorrow = day(monday + 24 * 60 * minute, monday + 43 * 60 * minute)
        val settings = ReminderSettings(iqamaCountdown = true)
        val moment = prayerMoment(monday + 5 * minute, yesterday, today, tomorrow, settings)
        assertEquals(MomentKind.IQAMA to "p4", moment.kind to moment.prayer.name)
        assertEquals(10 * minute, moment.millis)
    }

    @Test
    fun correctionsThatSwapTwoPrayersKeepTheLockScreenInTimeOrder() {
        // Near the equator a 10° Isha comes soon after sunset: Maghrib +30 and Isha −30 put Isha first.
        val swapped =
            ReminderSettings(
                city = "Singapore",
                method = CUSTOM_METHOD,
                customIsha = MIN_ANGLE,
                adjustments = listOf(0, 0, 0, MAX_ADJUSTMENT, -MAX_ADJUSTMENT),
            )
        val times = PrayerPlanner(swapped, labels).upcoming(monday, 10).prayers.map { it.atMillis }
        assertEquals(times.sorted(), times)
    }

    @Test
    fun beyondThePolarCircleEveryDayStillHasFiveTimes() {
        // Tromsø: no sunrise in December, no sunset in June.
        for (date in listOf("2026-12-20T00:00:00Z", "2026-06-20T00:00:00Z")) {
            val place = DevicePlace(69.65, 18.96, "Europe/Oslo", 0)
            val prayers = today(ReminderSettings(city = DEVICE_CITY, device = place), millis(date)).prayers
            assertEquals(5, prayers.size)
            assertEquals(prayers.sortedBy { it.atMillis }, prayers)
        }
    }

    @Test
    fun aTownAtABorderTakesTheMethodOfItsOwnCountry() {
        // Kehl, across the Rhine from Strasbourg: France is nearer, the phone's zone says Germany.
        val kehl = DevicePlace(48.57, 7.81, "Europe/Berlin", 0)
        assertEquals("mwl", ReminderSettings(city = DEVICE_CITY, device = kehl).place().method)
        // A phone whose zone matches no city nearby goes by distance alone.
        val strasbourg = DevicePlace(48.58, 7.75, "Europe/Paris", 0)
        assertEquals("uoif", ReminderSettings(city = DEVICE_CITY, device = strasbourg).place().method)
    }

    @Test
    fun aStoredPositionOffTheGlobeOrInAnUnknownZoneIsDropped() {
        fun device(
            latitude: Double,
            zone: String,
        ) = readSettings(
            """{"city":"device","device":{"latitude":$latitude,"longitude":35.9,"zone":"$zone","atMillis":0}}""",
        )
        assertEquals(DEVICE_CITY, device(31.9, "Asia/Amman").city)
        assertEquals(ReminderSettings(), device(131.9, "Asia/Amman"))
        assertEquals(ReminderSettings(), device(31.9, "Mars/Olympus"))
    }
}
