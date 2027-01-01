package com.haithamassoli.aywabayan.core.sync

import com.haithamassoli.aywabayan.core.backup.BookmarkBackup
import com.haithamassoli.aywabayan.core.backup.BookmarkColorBackup
import com.haithamassoli.aywabayan.core.backup.BookmarkPlacementBackup
import com.haithamassoli.aywabayan.core.backup.SavedBackup
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzGoal
import com.haithamassoli.aywabayan.core.hifz.HifzGoalKind
import com.haithamassoli.aywabayan.core.hifz.HifzKnown
import com.haithamassoli.aywabayan.core.hifz.HifzLearned
import com.haithamassoli.aywabayan.core.hifz.HifzOrder
import com.haithamassoli.aywabayan.core.hifz.HifzPart
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzQuestionKind
import com.haithamassoli.aywabayan.core.hifz.HifzRecitation
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzSavedTest
import com.haithamassoli.aywabayan.core.hifz.HifzScope
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.HifzTarget
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.hifz.aimedAt
import com.haithamassoli.aywabayan.core.hifz.scopeRequest
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKhatmaPlan
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.WirdNow
import com.haithamassoli.aywabayan.core.wird.WirdTaps
import com.haithamassoli.aywabayan.core.wird.WirdUnit
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.core.wird.erased
import com.haithamassoli.aywabayan.core.wird.khatmaLate
import com.haithamassoli.aywabayan.core.wird.khatmaView
import com.haithamassoli.aywabayan.core.wird.wirdOn
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The rules of `packages/backend/convex/sync.ts`, in memory. */
private class Server {
    private var rev = 0L
    private var epoch: String? = null
    private val rows = mutableMapOf<String, SyncRemote>()

    /** The last push of each device, and what it was answered. */
    private val receipts = mutableMapOf<String, Pair<String, Map<String, Long>>>()

    val values get() = rows.values.filter { it.value != null }.associate { it.key to it.value }

    fun exchange(request: SyncRequest): SyncAnswer {
        if (epoch != request.epoch && (request.epoch != null || request.cursor > 0)) {
            return SyncAnswer(request.space, cursor = 0, epoch = epoch, more = true, restart = true)
        }
        val accepted = request.push?.let(::take).orEmpty()
        val refused =
            request.push
                ?.rows
                .orEmpty()
                .filter { it.key !in accepted }
                .mapNotNull { rows[it.key] }
        val news = rows.values.filter { it.rev > request.cursor && accepted[it.key] != it.rev }
        val told = (news + refused).distinct().sortedBy { it.rev }
        return SyncAnswer(request.space, accepted, told, rev, epoch = epoch)
    }

    private fun take(push: SyncPush): Map<String, Long> {
        receipts[push.device]?.let { (id, accepted) -> if (id == push.id) return accepted }
        if (epoch == null) epoch = "epoch-${epochs++}"
        val accepted =
            push.rows.filter { (rows[it.key]?.rev ?: 0L) == it.base }.associate { change ->
                rows[change.key] = SyncRemote(change.key, ++rev, change.value)
                change.key to rev
            }
        receipts[push.device] = push.id to accepted
        return accepted
    }

    /** As the deletion of an account does that never came to its end. */
    fun wipe() {
        rows.clear()
        receipts.clear()
        rev = 0
        epoch = null
    }

    private companion object {
        var epochs = 0
    }
}

private class Device(
    private val server: Server,
    var record: SyncRecord = SyncRecord(),
) {
    var state = SyncState()

    /** An exchange as an app makes it. Whatever happens [meanwhile] happens while the request is under way. */
    fun sync(
        answerLost: Boolean = false,
        meanwhile: Device.() -> Unit = {},
    ) {
        state = state.preparing(record.rows()) { "push-${ids++}" }
        val answer = server.exchange(SyncRequest(SyncSpace.RECORD, state.cursor, state.epoch, state.pending))
        meanwhile()
        if (answerLost) return
        val received = state.received(record.rows(), answer)
        record = record.with(received.changes)
        state = received.settled(record.rows())
    }

    /** What it sends as it is closed, whenever that arrives. */
    fun leaving(): SyncRequest {
        state = state.preparing(record.rows(), last = true) { "push-${ids++}" }
        return SyncRequest(SyncSpace.RECORD, state.cursor, state.epoch, state.pending)
    }

    /** Until neither side has anything new. */
    fun settle() = repeat(4) { sync() }

    fun wird(
        command: WirdCommand,
        day: Int = TODAY,
    ) {
        record = record.copy(wird = record.wird.after(command, day))
    }

    fun hifz(
        command: HifzCommand,
        day: Int = TODAY,
    ) {
        record = record.copy(hifz = record.hifz.after(command, day))
    }

    fun read(
        seconds: Int,
        vararg pages: Int,
    ) = wird(WirdCommand.Read(TODAY, seconds, pages = pages.toList()))

    val today get() = record.wird.days.first { it.day == TODAY }

    companion object {
        private var ids = 0
    }
}

private const val TODAY = 20_000
private const val NOON = 1_700_000_000_000

private fun meet(vararg devices: Device) = repeat(3) { devices.forEach(Device::sync) }

private fun assertSame(
    one: Device,
    other: Device,
) {
    assertEquals(one.record.rows(), other.record.rows())
    assertTrue(!one.state.waiting(one.record.rows()) && !other.state.waiting(other.record.rows()), "still to send")
}

class SyncEngineTest {
    private val server = Server()
    private val phone = Device(server)
    private val tablet = Device(server)

    @Test
    fun aDayReadOnTwoDevicesIsTheSumOfBoth() {
        phone.read(60, 1, 2)
        meet(phone, tablet)
        // Both offline, on from the same minute.
        phone.read(100, 3, 4)
        tablet.read(30, 4, 5)
        tablet.wird(WirdCommand.Add(TODAY, pages = 2))
        meet(phone, tablet)
        assertSame(phone, tablet)
        assertEquals(190, phone.today.seconds)
        assertEquals(5, phone.today.pages, "page 4, read on both, is one page")
        assertEquals(2, phone.today.handPages)
    }

    @Test
    fun aLostAnswerCountsNothingTwice() {
        phone.read(60)
        phone.sync(answerLost = true)
        phone.read(40)
        phone.sync(answerLost = true)
        phone.settle()
        tablet.settle()
        assertEquals(100, phone.today.seconds)
        assertSame(phone, tablet)
    }

    @Test
    fun aLostAnswerIsStillKnownAfterAnyNumberOfPushesOfAnotherDevice() {
        meet(phone, tablet)
        phone.read(60)
        phone.sync(answerLost = true)
        repeat(50) {
            tablet.read(1)
            tablet.sync()
        }
        meet(phone, tablet)
        assertEquals(110, phone.today.seconds)
        assertSame(phone, tablet)
    }

    @Test
    fun oneBackupOnTwoDevicesCountsOnceThoughBothSendItAtTheSameTime() {
        // More days than go in one push.
        for (day in 1..SYNC_BATCH + 50) phone.wird(WirdCommand.Read(day, 60, pages = emptyList()), TODAY)
        tablet.record = phone.record
        val before = phone.record
        repeat(4) {
            phone.sync()
            tablet.sync()
        }
        assertSame(phone, tablet)
        assertEquals(before, phone.record)
        // They have met since: from here on it is what each adds.
        phone.read(10)
        tablet.read(20)
        meet(phone, tablet)
        assertEquals(30, phone.today.seconds)
    }

    @Test
    fun devicesMeetAnewOnceTheDataOfTheAccountIsGone() {
        phone.read(60)
        meet(phone, tablet)
        server.wipe()
        tablet.read(40)
        repeat(2) { meet(phone, tablet) }
        assertSame(phone, tablet)
        assertEquals(100, phone.today.seconds)
    }

    @Test
    fun whatTheServerHasNoRoomForWaitsAndIsNotTakenForSent() {
        phone.read(60)
        phone.state = phone.state.preparing(phone.record.rows()) { "push" }
        val refusal = SyncAnswer(SyncSpace.RECORD, cursor = 0, limit = "full")
        val received = phone.state.received(phone.record.rows(), refusal)
        val state = received.settled(phone.record.rows())
        assertTrue(received.changes.isEmpty())
        assertNull(state.pending)
        assertTrue(state.waiting(phone.record.rows()))
    }

    @Test
    fun aPushSentAsTheAppClosedMayArriveLateAndCountsOnce() {
        phone.read(60)
        phone.settle()
        phone.read(30)
        val late = phone.leaving()
        // The next visit sends it again and goes on, and loses the answer to what it sent then.
        phone.sync()
        phone.read(10)
        phone.sync(answerLost = true)
        server.exchange(late)
        phone.read(5)
        phone.settle()
        assertEquals(105, phone.today.seconds)
        meet(phone, tablet)
        assertEquals(105, tablet.today.seconds)
    }

    @Test
    fun aRowTheServerMayRefuseForItsLengthGoesAloneAndLast() {
        fun of(length: Int) = JsonPrimitive("x".repeat(length))
        val held = mapOf("star/1:1" to of(400_000)) + (1..5).associate { "star/2:$it" to of(200_000) }
        val first = SyncState().preparing(held) { "a" }
        assertEquals(listOf("star/2:1", "star/2:2"), first.pending?.rows?.map { it.key })
        val rows = held.keys.drop(1).associateWith { SyncBase(1, fingerprint(held.getValue(it))) }
        val last = SyncState(rows = rows).preparing(held) { "b" }
        assertEquals(listOf("star/1:1"), last.pending?.rows?.map { it.key })
    }

    @Test
    fun aSurahReadHalfOnEachDeviceIsWholeAndThoseSetOnEachAreKept() {
        val everyDay = (0..6).toSet()
        meet(phone, tablet)
        phone.wird(WirdCommand.Surah(18, everyDay))
        tablet.wird(WirdCommand.Surah(67, everyDay))
        phone.read(100, *(293..298).toList().toIntArray())
        tablet.read(100, *(299..304).toList().toIntArray())
        phone.wird(WirdCommand.Add(TODAY, surahs = listOf(67)))
        meet(phone, tablet)
        assertSame(phone, tablet)
        assertEquals(setOf(18, 67), tablet.record.wird.surahs.keys)
        assertTrue(wirdOn(tablet.record.wird, TODAY, TODAY).done)
        // Taken back on one, it is taken back on both.
        tablet.wird(WirdCommand.Add(TODAY, surahs = listOf(-67)))
        meet(phone, tablet)
        assertTrue(!wirdOn(phone.record.wird, TODAY, TODAY).done)
    }

    @Test
    fun aPageMarkedByHandOnOneAndReadOnTheOtherIsOnePage() {
        phone.wird(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), from = TODAY))
        meet(phone, tablet)
        phone.wird(WirdCommand.Add(TODAY, pages = 3))
        tablet.read(100, 1, 2)
        meet(phone, tablet)
        assertSame(phone, tablet)
        assertEquals(3, phone.today.allPages)
        assertEquals(3, phone.today.khatma)
        // The third, on both.
        phone.read(10, 3)
        tablet.read(10, 3)
        meet(phone, tablet)
        assertSame(phone, tablet)
        assertEquals(3, phone.today.allPages)
        assertEquals(0, phone.today.handPages)
    }

    @Test
    fun ofPagesMarkedByHandOneReadOnBothLeavesTheOthers() {
        phone.wird(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), from = TODAY))
        phone.wird(WirdCommand.Add(TODAY, pages = 3))
        meet(phone, tablet)
        phone.read(10, 1)
        tablet.read(10, 1)
        meet(phone, tablet)
        assertSame(phone, tablet)
        assertEquals(2, phone.today.handPages)
        assertEquals(3, phone.today.allPages)
        assertEquals(3, phone.today.khatma)
    }

    @Test
    fun whatIsReadWhileTheRequestIsUnderWayIsKept() {
        meet(phone, tablet)
        tablet.read(10)
        tablet.sync()
        phone.read(60)
        phone.sync { read(5) }
        meet(phone, tablet)
        assertEquals(75, tablet.today.seconds)
        assertSame(phone, tablet)
    }

    @Test
    fun theFirstMeetingOfTwoCopiesOfOneBackupChangesNothing() {
        phone.read(600, 1, 2, 3)
        phone.hifz(HifzCommand.Begin(HifzPlan(), listOf(HifzKnown(0), HifzKnown(1))))
        val before = phone.record
        tablet.record = before
        meet(phone, tablet)
        assertSame(phone, tablet)
        assertEquals(before, phone.record)
    }

    @Test
    fun anAyahLearnedOnTwoDevicesWasLearnedOnTheFirstDay() {
        fun lesson(
            day: Int,
            to: Int,
        ) = HifzCommand.Recite(listOf(HifzRecitation(1, NOON + day, HifzStrength.STRONG, from = 1, to = to)))
        phone.hifz(HifzCommand.Begin(HifzPlan(newLines = 3), emptyList()), TODAY - 8)
        meet(phone, tablet)
        phone.hifz(lesson(day = 0, to = 2), TODAY - 8)
        tablet.hifz(lesson(day = 8, to = 5), TODAY)
        meet(phone, tablet)
        assertSame(phone, tablet)
        val learned =
            phone.record.hifz.units
                .single()
                .learned
        assertEquals(listOf(HifzLearned(TODAY - 8, 1, 2), HifzLearned(TODAY, 3, 5)), learned)
    }

    @Test
    fun recitationsOnTwoDevicesAllCount() {
        phone.hifz(HifzCommand.Begin(HifzPlan(), (0..5).map { HifzKnown(it) }))
        meet(phone, tablet)
        phone.recite(unit = 1, at = NOON)
        phone.recite(unit = 2, at = NOON + 1)
        tablet.recite(unit = 2, at = NOON + 2)
        tablet.recite(unit = 3, at = NOON + 3)
        meet(phone, tablet)
        assertSame(phone, tablet)
        val results =
            phone.record.hifz.units
                .associate { unit -> unit.id to unit.results.map { it.at - NOON } }
        assertEquals(listOf(0L), results[1])
        assertEquals(listOf(1L, 2L), results[2])
        assertEquals(listOf(3L), results[3])
    }

    @Test
    fun twoOptionsOfOnePlanChangedApartBothStand() {
        phone.hifz(HifzCommand.Begin(HifzPlan(), listOf(HifzKnown(0))))
        meet(phone, tablet)
        phone.hifz(
            HifzCommand.Plan(
                phone.record.hifz.plan
                    .copy(minutes = 45),
            ),
        )
        tablet.hifz(
            HifzCommand.Plan(
                tablet.record.hifz.plan
                    .copy(secondsPerPage = 90),
            ),
        )
        meet(phone, tablet)
        assertSame(phone, tablet)
        assertEquals(45, phone.record.hifz.plan.minutes)
        assertEquals(90, phone.record.hifz.plan.secondsPerPage)
    }

    @Test
    fun aKhatmaReadOnTwoDevicesIsOneKhatma() {
        phone.wird(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), from = TODAY))
        meet(phone, tablet)
        phone.read(100, 1, 2)
        tablet.read(100, 1, 2, 3)
        meet(phone, tablet)
        assertSame(phone, tablet)
        assertEquals(
            setOf(1, 2, 3),
            phone.record.wird.khatma
                ?.read,
        )
        assertEquals(3, phone.today.khatma)
    }

    @Test
    fun aLateKhatmaMarkedOnTwoDevicesAsksForAllThatIsLeftOnceItIsRaised() {
        for (before in listOf(0, 1)) {
            val server = Server()
            val phone = Device(server)
            val tablet = Device(server)
            phone.wird(WirdCommand.Khatma(WirdKhatmaPlan(end = TODAY), TODAY - 6, last = 21), TODAY - 6)
            // As the app before this one kept it: how many pages, and not which.
            phone.wird(WirdCommand.Add(TODAY, before))
            phone.record = phone.record.run { copy(wird = wird.copy(now = WirdNow())) }
            meet(phone, tablet)
            phone.wird(WirdCommand.Add(TODAY, 10 - before))
            tablet.wird(WirdCommand.Add(TODAY, 9 - before))
            meet(phone, tablet)
            assertSame(phone, tablet)
            // Each marked the first pages there were.
            assertEquals(10, phone.today.khatma)
            phone.wird(assertNotNull(khatmaLate(phone.record.wird, TODAY)?.raise).command)
            val left = wirdOn(phone.record.wird, TODAY, TODAY).stands.first().left
            phone.wird(WirdCommand.Add(TODAY, left))
            assertEquals(
                TODAY,
                phone.record.wird.khatma
                    ?.finished,
            )
        }
    }

    @Test
    fun aKhatmaGivenUpOnOneDeviceAndReadOnTheOtherIsKeptWithoutADayToEndOn() {
        for (plan in listOf(WirdKhatmaPlan(quarters = 8), WirdKhatmaPlan(end = TODAY + 9), WirdKhatmaPlan(rate = 4))) {
            val server = Server()
            val phone = Device(server)
            val tablet = Device(server)
            phone.wird(WirdCommand.Khatma(plan, from = TODAY))
            meet(phone, tablet)
            tablet.wird(WirdCommand.End(WirdKind.KHATMA))
            phone.read(100, 1, 2, 3)
            meet(phone, tablet)
            assertSame(phone, tablet)
            val wird = phone.record.wird
            assertEquals(3, wird.khatma?.read?.size, "$plan")
            assertNull(khatmaView(wird, TODAY)?.expected, "$plan")
            assertNull(khatmaLate(wird, TODAY + 5), "$plan")
        }
    }

    @Test
    fun aPortionInQuartersOnOneDeviceTakesThePlaceOfADayOnTheOther() {
        phone.wird(WirdCommand.Khatma(WirdKhatmaPlan(end = TODAY + 29), from = TODAY))
        meet(phone, tablet)
        phone.wird(WirdCommand.Plan(WirdKhatmaPlan(quarters = 8)))
        tablet.read(100, 1, 2)
        meet(phone, tablet)
        assertSame(phone, tablet)
        val khatma = assertNotNull(tablet.record.wird.khatma)
        assertEquals(listOf(null, 8, 20), listOf(khatma.end, khatma.quarters, khatma.rate))
    }

    @Test
    fun ofAnExamSetHereAndAJuzToMemorizeSetThereOneIsLeft() {
        meet(phone, tablet)
        val target = HifzTarget(HifzScope(juzs = listOf(30)))
        phone.hifz(
            HifzCommand.Plan(
                phone.record.hifz.plan
                    .copy(minutes = 45),
            ),
        )
        meet(phone, tablet)
        phone.hifz(
            HifzCommand.Plan(
                phone.record.hifz.plan
                    .aimedAt(target),
            ),
        )
        val exam = HifzGoal(HifzGoalKind.EXAM, TODAY + 30)
        tablet.hifz(
            HifzCommand.Plan(
                tablet.record.hifz.plan
                    .copy(goal = exam),
            ),
        )
        meet(phone, tablet)
        assertSame(phone, tablet)
        val plan = phone.record.hifz.plan
        assertEquals(1, listOfNotNull(plan.goal, plan.target).size)
    }

    @Test
    fun theLessonOfTheDayIsOfTheTargetThatStays() {
        fun aim(
            lines: Int,
            vararg surahs: Int,
        ): (HifzPlan) -> HifzPlan = { it.aimedAt(HifzTarget(HifzScope(surahs = surahs.toList())), lines) }
        val exam = HifzGoal(HifzGoalKind.EXAM, TODAY + 30)
        val changes =
            listOf(
                aim(8, 67) to aim(8, 18),
                aim(15, 67) to aim(3, 67, 68),
                // Who sets out for something needs lessons, whatever the other device had them put to.
                aim(3, 67) to { plan: HifzPlan -> plan.copy(newLines = 0) },
                aim(3, 67) to { plan: HifzPlan -> plan.copy(goal = exam, newLines = 0) },
            )
        for ((here, there) in changes) {
            for (first in listOf(true, false)) {
                val server = Server()
                val phone = Device(server)
                val tablet = Device(server)
                phone.hifz(HifzCommand.Begin(HifzPlan(newLines = 3), emptyList()))
                meet(phone, tablet)
                phone.hifz(HifzCommand.Plan(here(phone.record.hifz.plan)))
                tablet.hifz(HifzCommand.Plan(there(tablet.record.hifz.plan)))
                // The portion worked out again is one change more to exchange.
                repeat(2) { if (first) meet(tablet, phone) else meet(phone, tablet) }
                assertSame(phone, tablet)
                val hifz = phone.record.hifz
                val fresh = HifzRecord().after(HifzCommand.Begin(hifz.plan, emptyList()), TODAY)
                assertEquals(fresh.day?.items, hifz.day?.items)
                val asks =
                    hifz.day
                        ?.items
                        .orEmpty()
                        .any { it.part == HifzPart.NEW }
                assertEquals(hifz.plan.newLines > 0, asks)
            }
        }
    }

    /** One device hears of a lesson begun on the other before it hears of the plan that stays. */
    @Test
    fun aLessonBegunBeforeTwoTargetsAreSetGoesOnTheSameOnBothDevices() {
        val plan = HifzPlan(newLines = 5, order = HifzOrder.BACKWARD)
        phone.hifz(HifzCommand.Begin(plan, listOf(HifzKnown(300))))
        meet(phone, tablet)
        val lesson =
            tablet.record.hifz.day
                ?.items
                .orEmpty()
                .first { it.part == HifzPart.NEW }
        val at = HifzRecitation(lesson.unit, NOON, HifzStrength.STRONG, from = lesson.from, to = lesson.to)
        tablet.hifz(HifzCommand.Recite(listOf(at)))
        tablet.sync()
        for ((device, surah, lines) in listOf(Triple(phone, 78, 5), Triple(tablet, 67, 8))) {
            val target = HifzTarget(HifzScope(surahs = listOf(surah)))
            device.hifz(
                HifzCommand.Plan(
                    device.record.hifz.plan
                        .aimedAt(target, lines),
                ),
            )
        }
        repeat(2) { meet(phone, tablet) }
        assertSame(phone, tablet)
        // Of the eight lines there are some left after the lesson that was done.
        val items =
            phone.record.hifz.day
                ?.items
                .orEmpty()
        assertEquals(listOf(true, false), items.filter { it.part == HifzPart.NEW }.map { it.done })
    }

    @Test
    fun theWidgetsOfTwoPhonesAddUp() {
        phone.read(1)
        meet(phone, tablet)
        phone.wird(WirdCommand.Widget(TODAY, WirdTaps(pages = 3)))
        tablet.wird(WirdCommand.Widget(TODAY, WirdTaps(pages = 2)))
        meet(phone, tablet)
        assertEquals(5, phone.today.handPages)
        // The widget says its total again, as it does whenever the app opens.
        tablet.wird(WirdCommand.Widget(TODAY, WirdTaps(pages = 2)))
        assertEquals(5, tablet.today.handPages)
        // Erased, and filled from the account again: the widget still says the total it had.
        tablet.record = SyncRecord(wird = tablet.record.wird.erased())
        tablet.state = SyncState()
        meet(tablet, phone)
        tablet.wird(WirdCommand.Widget(TODAY, WirdTaps(pages = 2)))
        assertEquals(5, tablet.today.handPages)
    }

    @Test
    fun aDayErasedOnAnotherPhoneIsNotFilledByTheWidgetAgain() {
        phone.wird(WirdCommand.Khatma(WirdKhatmaPlan(rate = 4), from = TODAY))
        val taps = WirdCommand.Widget(TODAY, WirdTaps(pages = 2))
        phone.wird(taps)
        meet(phone, tablet)
        // As the backup of a day before leaves it: the khatma goes on, and nothing was read today.
        tablet.record = tablet.record.copy(wird = tablet.record.wird.copy(days = emptyList()))
        meet(tablet, phone)
        phone.wird(taps)
        meet(phone, tablet)
        assertEquals(0, phone.today.handPages)
        assertTrue(
            tablet.record.wird.days
                .isEmpty(),
        )
    }

    @Test
    fun aRecordLostHereComesBackFromTheAccount() {
        phone.hifz(HifzCommand.Begin(HifzPlan(), (0..9).map { HifzKnown(it) }))
        meet(phone, tablet)
        // As an app does with a record it cannot read.
        phone.record = SyncRecord()
        phone.state = SyncState()
        meet(phone, tablet)
        assertEquals(10, phone.record.hifz.units.size)
        assertSame(phone, tablet)
    }

    @Test
    fun aTestKeptOnOneDeviceIsOnTheOtherAndItsLaterChangeCounts() {
        val request = scopeRequest(HifzScope(juzs = listOf(30)), listOf(HifzQuestionKind.CONTINUE), 5)
        phone.hifz(HifzCommand.Save(HifzSavedTest(1, "الفجر", request)))
        tablet.hifz(HifzCommand.Save(HifzSavedTest(2, "العصر", request)))
        meet(phone, tablet)
        phone.hifz(HifzCommand.Save(HifzSavedTest(1, "الضحى", request, at = 20)))
        tablet.hifz(HifzCommand.Save(HifzSavedTest(1, "الليل", request, at = 10)))
        phone.hifz(HifzCommand.Unsave(2))
        meet(phone, tablet)
        assertEquals(
            listOf("الضحى"),
            phone.record.hifz.saved
                .map { it.name },
        )
        assertSame(phone, tablet)
    }

    @Test
    fun whatOneDeviceForgetsAnotherOneForgets() {
        phone.hifz(HifzCommand.Begin(HifzPlan(), (0..3).map { HifzKnown(it) }))
        meet(phone, tablet)
        phone.hifz(HifzCommand.Forget(listOf(0, 1)))
        tablet.recite(unit = 1, at = NOON)
        meet(phone, tablet)
        assertSame(phone, tablet)
        // Recited since: that says more than having been removed.
        assertEquals(
            listOf(1, 2, 3),
            phone.record.hifz.units
                .map { it.id },
        )
    }

    @Test
    fun starsGivenAndTakenOnTwoDevicesAllCount() {
        phone.record = phone.record.copy(favorites = ListeningFavorites(setOf("husary", "newer"), setOf("tvquran-707")))
        tablet.record = tablet.record.copy(favorites = ListeningFavorites(setOf("alafasy"), setOf("husary")))
        meet(phone, tablet)
        val all = ListeningFavorites(setOf("husary", "newer", "alafasy"), setOf("tvquran-707", "husary"))
        assertEquals(all, phone.record.favorites)
        phone.record = phone.record.copy(favorites = all.copy(reciters = all.reciters - "husary"))
        tablet.record = tablet.record.copy(favorites = all.copy(excerpts = all.excerpts + "abkar-20-37"))
        meet(phone, tablet)
        assertSame(phone, tablet)
        assertEquals(setOf("newer", "alafasy"), tablet.record.favorites.reciters)
        assertEquals(all.excerpts + "abkar-20-37", phone.record.favorites.excerpts)
    }

    @Test
    fun anIdTooLongForTheServerStaysOnTheDevice() {
        val longest = "x".repeat(200 - "favorite/reciter/".length)
        val stars = setOf(longest, longest + "x")
        phone.record = phone.record.copy(favorites = ListeningFavorites(reciters = stars))
        meet(phone, tablet)
        assertEquals(setOf("favorite/reciter/$longest"), server.values.keys)
        assertEquals(stars, phone.record.favorites.reciters)
    }

    /** Three devices doing anything in any order, with answers lost on the way: all end the same, and no minute is lost. */
    @Test
    fun devicesAlwaysEndTheSame() {
        repeat(60) { seed ->
            val random = Random(seed)
            val server = Server()
            val devices = List(3) { Device(server) }
            devices.first().hifz(HifzCommand.Begin(HifzPlan(), (0..8).map { HifzKnown(it) }))
            devices.first().wird(WirdCommand.Goal(WirdKind.READING, WirdUnit.MINUTES, List(7) { 10 }))
            meet(*devices.toTypedArray())
            var seconds = 0
            repeat(60) { step ->
                val device = devices.random(random)
                when (random.nextInt(9)) {
                    0, 1 -> {
                        val more = random.nextInt(1, 90)
                        seconds += more
                        val day = TODAY + random.nextInt(3)
                        device.wird(WirdCommand.Read(day, more, pages = listOf(random.nextInt(1, 9))), TODAY + 2)
                    }

                    2 -> {
                        device.recite(random.nextInt(0, 9), NOON + step)
                    }

                    3 -> {
                        device.hifz(HifzCommand.Forget(listOf(random.nextInt(0, 9))))
                    }

                    4 -> {
                        device.wird(
                            WirdCommand.Khatma(WirdKhatmaPlan(rate = random.nextInt(1, 9)), from = TODAY),
                            TODAY + 2,
                        )
                    }

                    5 -> {
                        device.hifz(
                            HifzCommand.Plan(
                                device.record.hifz.plan
                                    .copy(minutes = random.nextInt(5, 60)),
                            ),
                        )
                    }

                    6 -> {
                        device.sync(answerLost = true)
                    }

                    else -> {
                        device.sync()
                    }
                }
            }
            repeat(2) { meet(*devices.toTypedArray()) }
            assertSame(devices[0], devices[1])
            assertSame(devices[1], devices[2])
            assertEquals(
                seconds,
                devices[0]
                    .record.wird.days
                    .sumOf { it.seconds },
                "seed $seed",
            )
        }
    }

    private fun Device.recite(
        unit: Int,
        at: Long,
    ) = hifz(HifzCommand.Recite(listOf(HifzRecitation(unit, at, HifzStrength.STRONG))))
}

/** The rules for the rows that are the reader's own words and places. */
class SyncMergeTest {
    private fun note(
        text: String,
        at: Long,
    ) = SavedBackup("2:255", null, 42, at, text)

    private fun bookmark(
        ayah: String?,
        at: Long = NOON,
        name: String? = null,
    ) = BookmarkBackup(name, BookmarkColorBackup.RED, ayah?.let { BookmarkPlacementBackup(it, null, 1, at) })

    private fun library(
        bookmark: BookmarkBackup? = null,
        note: SavedBackup? = null,
    ) = SyncLibrary(bookmark?.let { mapOf("red" to it) }.orEmpty(), listOfNotNull(note)).rows()

    /** What a device that holds [local] makes of the account's [remote]; [before] is what both had. */
    private fun meeting(
        local: SyncRows,
        remote: SyncRows,
        before: SyncRows? = null,
    ): SyncRows {
        val key = (local.keys + remote.keys).first()
        val rows = listOf(SyncRemote(key, 2, remote[key]?.toString()))
        val first = before?.let { listOf(SyncRemote(key, 1, it.getValue(key).toString())) }
        val state =
            first?.let { SyncState().received(emptyMap(), SyncAnswer(SyncSpace.LIBRARY, rows = it, cursor = 1)).state }
                ?: SyncState()
        val changes = state.received(local, SyncAnswer(SyncSpace.LIBRARY, rows = rows, cursor = 2)).changes
        return (local + changes).filterValues { it != null }.mapValues { it.value as JsonElement }
    }

    private fun SyncRows.bookmarks() =
        entries
            .mapNotNull { (key, value) ->
                syncItem(key, value) as? SyncItem.Bookmark
            }.associate { it.id to it.value }

    @Test
    fun aNoteWrittenOnTwoDevicesKeepsBothTexts() {
        val merged = meeting(library(note = note("ثانيًا", NOON + 1)), library(note = note("أولًا", NOON)))
        val saved = merged.map { (key, value) -> syncItem(key, value) as SyncItem.Saved }.single()
        assertEquals("أولًا\n\nثانيًا", saved.value?.note)
        val longer = meeting(library(note = note("أولًا وأكثر", NOON + 1)), library(note = note("أولًا", NOON)))
        assertEquals("أولًا وأكثر", (syncItem("note/2:255", longer["note/2:255"]) as SyncItem.Saved).value?.note)
    }

    @Test
    fun theRedBookmarksOfTwoDevicesKeepBothPlaces() {
        val merged = meeting(library(bookmark("2:255")), library(bookmark("18:10"))).bookmarks()
        assertEquals("18:10", merged["red"]?.placed?.ayah)
        assertEquals(setOf("2:255", "18:10"), merged.values.map { it?.placed?.ayah }.toSet())
        // Not placed there yet: it is one bookmark, and it is here.
        val one = meeting(library(bookmark("2:255")), library(bookmark(null, name = "وردي"))).bookmarks()
        assertEquals(mapOf<String, BookmarkBackup?>("red" to bookmark("2:255", name = "وردي")), one)
    }

    @Test
    fun aBookmarkMovedOnOneAndRenamedOnTheOtherIsBoth() {
        val before = library(bookmark("1:1"))
        val merged = meeting(library(bookmark("2:2", NOON + 1)), library(bookmark("1:1", name = "الختمة")), before)
        assertEquals(bookmark("2:2", NOON + 1, "الختمة"), merged.bookmarks()["red"])
    }

    @Test
    fun aDeletedDefaultStaysDeletedAndAPlacedOneComesBack() {
        assertTrue(meeting(library(bookmark(null)), emptyMap()).isEmpty())
        assertEquals(1, meeting(library(bookmark("2:255")), emptyMap()).size)
    }

    @Test
    fun aDeletionTravelsButNotOverAChange() {
        val before = library(note = note("نص", NOON))
        assertTrue(meeting(before, emptyMap(), before).isEmpty())
        assertEquals(1, meeting(library(note = note("نص آخر", NOON + 5)), emptyMap(), before).size)
    }

    @Test
    fun aRowThisVersionCannotReadIsLeftAloneOnTheServer() {
        val rows = listOf(SyncRemote("star/2:255", 1, """{"later":true}"""), SyncRemote("later/1", 2, "{}"))
        val received = SyncState().received(emptyMap(), SyncAnswer(SyncSpace.LIBRARY, rows = rows, cursor = 2))
        assertTrue(received.changes.isEmpty())
        assertNull(received.state.preparing(emptyMap()) { "id" }.pending)
    }

    @Test
    fun theFirstBookmarkOfAColourIsTheSameOneEverywhere() {
        var next = 0
        val ids = { "new-${next++}" }
        val list = listOf("red" to null, "blue" to "وردي", "red" to null, "blue" to null, "orange" to null)
        val first = bookmarkIds(list, emptyList(), ids)
        assertEquals(listOf("red", "new-0", "blue", "orange"), first - first[1])
        // Named alike on two phones, after a backup went from one to the other: one bookmark, not two.
        assertEquals(first[1], bookmarkIds(listOf("blue" to "وردي"), emptyList(), ids).single())
        assertEquals("kept", bookmarkIds(listOf("red" to null), listOf("kept"), ids).single())
    }
}
