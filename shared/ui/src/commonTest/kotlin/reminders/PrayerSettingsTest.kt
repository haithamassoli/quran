package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.AUTO_METHOD
import com.haithamassoli.aywabayan.core.reminders.CUSTOM_METHOD
import com.haithamassoli.aywabayan.core.reminders.DEFAULT_IQAMA
import com.haithamassoli.aywabayan.core.reminders.DEVICE_CITY
import com.haithamassoli.aywabayan.core.reminders.DevicePlace
import com.haithamassoli.aywabayan.core.reminders.MAX_ADJUSTMENT
import com.haithamassoli.aywabayan.core.reminders.MIN_ANGLE
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import com.haithamassoli.aywabayan.core.reminders.methodKey
import com.haithamassoli.aywabayan.core.reminders.methodKeys
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** The place, method, adjustments and iqama a reader sets, and the times that follow from them. */
class PrayerSettingsTest {
    private val labels = testText("label")

    // Monday 14 December 2026, midnight in Amman.
    private val monday = millis("2026-12-13T21:00:00Z")
    private val minute = 60_000L

    private fun millis(utc: String) = Instant.parse(utc).toEpochMilliseconds()

    private fun today(
        settings: ReminderSettings,
        now: Long = monday,
    ) = prayerPlanner(settings, labels).days(now, 1).single()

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
        assertTrue(prayerCities.byId.keys.containsAll(earlier))
        assertEquals("Asia/Amman", prayerCities.byId.getValue("Amman").zone)
    }

    @Test
    fun everyCityHasAZoneAndAMethodThisAppKnows() {
        assertTrue(prayerCities.byId.size > 400)
        val presets = methodKeys - setOf(AUTO_METHOD, CUSTOM_METHOD)
        for (city in prayerCities.byId.values) {
            TimeZone.of(city.zone)
            assertTrue(city.method in presets, city.id)
            assertTrue(city.latitude in -90.0..90.0 && city.longitude in -180.0..180.0)
        }
    }

    @Test
    fun searchFoldsTheSpellingsReadersType() {
        assertEquals("Amman", prayerCities.search("عمان").first().id)
        assertEquals("Amman", prayerCities.search("AMMAN").first().id)
        assertTrue(prayerCities.search("القاهره").any { it.id == "Cairo" })
        assertTrue(prayerCities.search("الاردن").all { it.countryCode == "JO" })
        assertTrue(prayerCities.search("طرابلس").map { it.id }.containsAll(listOf("TripoliLebanon", "TripoliLibya")))
        assertTrue(prayerCities.search("طرابلس ليبيا").single().id == "TripoliLibya")
        assertEquals(prayerCities.sorted, prayerCities.search("  "))
        assertTrue(prayerCities.search("xyzzy").isEmpty())
        // The spelling a reader knows, not only GeoNames' own.
        assertEquals("Mecca", prayerCities.search("mecca").first().id)
        assertEquals("Karak", prayerCities.search("karak").first().id)
        assertEquals("Cologne", prayerCities.search("cologne").first().id)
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
        val minutes = listOf(25, 10, 10, 0, 15)
        val settings = ReminderSettings(prayers = (0..4).toSet(), iqama = minutes, iqamaAlert = true)
        // An iqama has the time of an adhan moved by as many minutes.
        val moved = today(ReminderSettings(adjustments = minutes)).prayers
        assertEquals(moved.map { it.time }, today(settings).prayers.map { it.iqamaTime })
        val reminders = prayerPlanner(settings, labels).events(monday, 1).filter { it.sound == "dhikr_iqama" }
        // No reminder for an iqama at the adhan itself.
        assertEquals(listOf(0, 1, 2, 4).map { moved[it].atMillis }, reminders.map { it.atMillis })
        val silent = prayerPlanner(settings.copy(iqamaAlert = false), labels).events(monday, 1)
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
        assertEquals("jordan", ReminderSettings().run { methodKey(place()) })
    }

    @Test
    fun everyMethodHasANameAndEveryPresetARegion() {
        assertEquals(methodKeys.size, methodKeys.map(::methodName).toSet().size)
        for (key in methodKeys - setOf(AUTO_METHOD, CUSTOM_METHOD)) presetRegion(key)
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
        assertEquals(30.5 to 33.0, far.place().let { it.latitude to it.longitude })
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
    fun correctionsThatSwapTwoPrayersKeepTheLockScreenInTimeOrder() {
        // Near the equator a 10° Isha comes soon after sunset: Maghrib +30 and Isha −30 put Isha first.
        val swapped =
            ReminderSettings(
                city = "Singapore",
                method = CUSTOM_METHOD,
                customIsha = MIN_ANGLE,
                adjustments = listOf(0, 0, 0, MAX_ADJUSTMENT, -MAX_ADJUSTMENT),
            )
        val times = prayerPlanner(swapped, labels).upcoming(monday, 10).prayers.map { it.atMillis }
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
