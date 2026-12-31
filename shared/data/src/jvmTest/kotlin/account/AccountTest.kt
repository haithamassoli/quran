package com.haithamassoli.aywabayan.data.account

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room3.Room
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.hifz.HifzCommand
import com.haithamassoli.aywabayan.core.hifz.HifzKnown
import com.haithamassoli.aywabayan.core.hifz.HifzPlan
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.core.hifz.after
import com.haithamassoli.aywabayan.core.listening.ListeningFavorites
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.core.sync.SyncSpace
import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.data.annotations.AnnotationPassage
import com.haithamassoli.aywabayan.data.annotations.RoomTafsirAnnotationRepository
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.data.bookmarks.RoomBookmarkRepository
import com.haithamassoli.aywabayan.data.db.AyWaBayanDatabase
import com.haithamassoli.aywabayan.data.db.buildAyWaBayanDatabase
import com.haithamassoli.aywabayan.data.hifz.DataStoreHifzRepository
import com.haithamassoli.aywabayan.data.hifz.HIFZ
import com.haithamassoli.aywabayan.data.hifz.HIFZ_UNREADABLE
import com.haithamassoli.aywabayan.data.listening.DiskListeningLibrary
import com.haithamassoli.aywabayan.data.listening.LISTENING_PREFERENCES
import com.haithamassoli.aywabayan.data.listening.ListeningPreferences
import com.haithamassoli.aywabayan.data.mushaf.OnePageMushaf
import com.haithamassoli.aywabayan.data.saved.RoomSavedAyahRepository
import com.haithamassoli.aywabayan.data.settings.DataStoreSettingsRepository
import com.haithamassoli.aywabayan.data.settings.InMemoryPreferencesDataStore
import com.haithamassoli.aywabayan.data.settings.MarkColor
import com.haithamassoli.aywabayan.data.settings.WordMark
import com.haithamassoli.aywabayan.data.wird.DataStoreWirdRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/** The sync of whole devices: the real database, the settings' format and the requests, against the server's rules. */
class AccountTest {
    private val server = AccountServerDouble()
    private val devices = mutableListOf<Device>()
    private val phone = device()
    private val tablet = device()

    private fun device() = Device(server).also(devices::add)

    @AfterTest
    fun close() = devices.forEach(Device::close)

    @Test
    fun whatOneDeviceHasTheOtherGets() =
        runBlocking {
            phone.fill()
            phone.signIn()
            tablet.signIn()

            assertEquals(phone.seen(), tablet.seen())
            assertEquals("آية الكرسي", tablet.notes().single())
            assertEquals(42, tablet.settings.lastPage.first())
            assertEquals(SyncStatus.SYNCED, tablet.status)

            // And back, with what the first one had taken away meanwhile.
            tablet.saved.remove(
                tablet.saved
                    .entries(notes = true)
                    .first()
                    .single(),
            )
            tablet.bookmarks.create("وردي", BookmarkColor.GREEN)
            tablet.settings.setLastPage(43)
            tablet.account.syncs.run()
            phone.account.syncs.run()
            assertEquals(tablet.seen(), phone.seen())
            assertEquals(emptyList(), phone.notes())
            assertEquals(
                5,
                phone.bookmarks.bookmarks
                    .first()
                    .size,
            )
        }

    @Test
    fun minutesReadOnBothDevicesCountOnceThoughAnAnswerIsLost() =
        runBlocking {
            phone.signIn()
            tablet.signIn()
            phone.read(600)
            tablet.read(300)

            server.losesAnswer = true
            phone.account.syncs.run()
            assertEquals(SyncStatus.OFFLINE, phone.status)
            repeat(2) { devices.forEach { it.account.syncs.run() } }

            assertEquals(900, phone.minutes())
            assertEquals(900, tablet.minutes())
        }

    @Test
    fun openingTheAppDoesNotTakeThePlaceReadSinceOnAnotherDevice() =
        runBlocking {
            phone.settings.setLastPage(50)
            phone.signIn()
            tablet.signIn()
            tablet.settings.setLastPage(100)
            tablet.account.syncs.run()

            // The reader screen settles on the page it was left on.
            phone.settings.setLastPage(50)
            phone.account.syncs.run()

            assertEquals(100, phone.settings.lastPage.first())
        }

    @Test
    fun aRecordThatCannotBeReadComesBackFromTheAccount() =
        runBlocking {
            phone.fill()
            phone.signIn()
            val before = phone.hifz.record.first()
            phone.store.edit { it[HIFZ] = "{\"units\":" }

            phone.account.syncs.run()

            assertEquals(before, phone.hifz.record.first())
            assertEquals("{\"units\":", phone.store.data.first()[HIFZ_UNREADABLE])
            assertTrue(server.held(READER, SyncSpace.RECORD).keys.any { it.startsWith("hifz/unit/") })
        }

    @Test
    fun aRecordWrittenOverWhileSignedOutDeletesNothingFromTheAccount() =
        runBlocking {
            phone.fill()
            phone.signIn()
            tablet.signIn()
            val before = tablet.hifz.record.first()
            phone.account.signOut(erase = false)
            phone.store.edit { it[HIFZ] = "{\"units\":" }
            // The first write keeps the text and begins a new record in its place.
            phone.know(9)

            phone.signIn()
            tablet.account.syncs.run()

            assertEquals(listOf(3, 9), phone.known())
            assertEquals(
                before.units + phone.unit(9),
                tablet.hifz.record
                    .first()
                    .units,
            )
        }

    /** The recitation writes its place with every ayah, from what it read when the app opened. */
    @Test
    fun aStarFromTheAccountOutlivesWhatTheListeningSaves() =
        runBlocking {
            tablet.fill()
            tablet.signIn()
            val opened = phone.listening.restore()
            phone.signIn()

            phone.listening.save(opened.copy(surah = 2, positions = mapOf(2 to 255)))
            phone.account.syncs.run()
            tablet.account.syncs.run()

            assertEquals(ListeningFavorites(setOf("husary", "newer"), setOf("tvquran-707")), phone.stars())
            assertEquals(phone.stars(), tablet.stars())
            assertEquals(mapOf(2 to 255), phone.listening.restore().positions)
        }

    @Test
    fun starsThatCannotBeReadComeBackFromTheAccount() =
        runBlocking {
            phone.fill()
            phone.signIn()
            val before = phone.stars()
            phone.store.edit { it[LISTENING_PREFERENCES] = "{" }
            // The next ayah heard takes the place of the text, before any sync has seen it.
            phone.listening.save(ListeningPreferences(surah = 2))

            phone.account.syncs.run()

            assertEquals(before, phone.stars())
        }

    @Test
    fun aSpaceWithoutRoomDoesNotHoldUpTheOthers() =
        runBlocking {
            phone.signIn()
            tablet.signIn()
            tablet.saved.save(BAQARAH, null)
            tablet.account.syncs.run()
            server.full = SyncSpace.LIBRARY
            phone.fill()
            phone.account.syncs.run()

            assertEquals(SyncStatus.FAILED, phone.status)
            assertTrue(server.held(READER, SyncSpace.RECORD).keys.any { it.startsWith("hifz/unit/") })
            // What is new there still comes.
            assertEquals(
                2,
                phone.saved
                    .entries(notes = false)
                    .first()
                    .size,
            )
            assertEquals(AccountResult.UNSENT, phone.account.signOut(erase = true))
            phone.settle()

            server.full = null
            phone.account.syncs.run()
            assertEquals(SyncStatus.SYNCED, phone.status)
            assertTrue(server.held(READER, SyncSpace.LIBRARY).keys.any { it.startsWith("note/") })
        }

    @Test
    fun devicesMeetTheAccountAnewAfterItsDataWasDeleted() =
        runBlocking {
            phone.fill()
            phone.signIn()
            tablet.signIn()
            server.wipe(READER)
            repeat(2) { devices.forEach { it.account.syncs.run() } }

            assertEquals(phone.seen(), tablet.seen())
            assertEquals(600, tablet.minutes())
            assertTrue(server.held(READER, SyncSpace.LIBRARY).keys.any { it.startsWith("note/") })
        }

    @Test
    fun aPhoneSetUpFromTheBackupOfAnotherCountsNothingTwice() =
        runBlocking {
            phone.signIn()
            phone.read(600)
            phone.account.syncs.run()
            phone.read(300)
            val restored = Device(server, phone.store.data.first()).also(devices::add)
            // The old phone sends its last minutes after the backup was made.
            phone.account.syncs.run()

            restored.signIn()
            assertEquals(900, restored.minutes())
            restored.read(60)
            phone.read(40)
            repeat(2) { listOf(restored, phone).forEach { it.account.syncs.run() } }
            assertEquals(listOf(1000, 1000), listOf(restored.minutes(), phone.minutes()))
        }

    @Test
    fun aStoreThatCannotBeReadFailsTheSyncAndNothingElse() =
        runBlocking {
            val broken = Device(server, failReads = true).also(devices::add)
            broken.signIn()
            assertEquals(SyncStatus.FAILED, broken.status)
            assertNull(broken.crash)
        }

    @Test
    fun aSecondProviderJoinsTheAccountThatAskedForIt() =
        runBlocking {
            phone.fill()
            phone.signIn()
            assertEquals(AccountResult.DONE, phone.browse("empty"))
            assertEquals(mapOf("empty" to READER), server.joined)
            assertEquals(READER, (phone.account.state.value as AccountState.SignedIn).user.id)

            tablet.fill()
            tablet.signIn("other")
            assertEquals(AccountResult.TAKEN, phone.browse("other"))
            // Signed out before the browser came back: it signs nobody in.
            phone.account.page(AccountProvider.GOOGLE)
            phone.account.signOut(erase = false)
            assertEquals(AccountResult.CANCELLED, phone.account.finish("aywabayan://signed-in?code=empty"))
            assertEquals(AccountState.SignedOut, phone.account.state.value)
        }

    @Test
    fun anotherReadersDataIsNotSentBeforeTheReaderChose() =
        runBlocking {
            phone.fill()
            phone.signIn()
            phone.account.signOut(erase = false)

            phone.signIn("other")
            assertEquals(SyncStatus.OTHER_ACCOUNT, phone.status)
            assertEquals(emptyMap(), server.held("other", SyncSpace.LIBRARY))

            phone.account.takeOver(replaces = true)
            phone.account.syncs.run()
            assertEquals(emptyList(), phone.notes())
            assertEquals(
                listOf(null, null, null, null),
                phone.bookmarks.bookmarks
                    .first()
                    .map { it.placement },
            )
            assertEquals(HifzRecord(), phone.hifz.record.first())
            assertTrue(server.held(READER, SyncSpace.LIBRARY).keys.any { it.startsWith("note/") })
        }

    @Test
    fun signingOutErasesOnlyWhatTheAccountHas() =
        runBlocking {
            phone.signIn()
            phone.fill()
            server.offline = true
            assertEquals(AccountResult.UNSENT, phone.account.signOut(erase = true))
            assertEquals(1, phone.notes().size)

            server.offline = false
            phone.store.edit { it[HIFZ_UNREADABLE] = "{" }
            assertEquals(AccountResult.DONE, phone.account.signOut(erase = true))
            assertNull(phone.store.data.first()[HIFZ_UNREADABLE])
            assertEquals(1, phone.restErased)
            assertEquals(AccountState.SignedOut, phone.account.state.value)
            assertEquals(emptyList(), phone.notes())
            assertNull(phone.settings.lastPage.first())
            assertEquals(ListeningFavorites(), phone.stars())

            phone.signIn()
            assertEquals(listOf("آية الكرسي"), phone.notes())
        }

    @Test
    fun aDeletedAccountLeavesTheDataOnTheDevice() =
        runBlocking {
            phone.fill()
            phone.signIn()

            assertEquals(AccountResult.DONE, phone.account.delete())

            assertEquals(listOf(READER), server.deleted)
            assertEquals(AccountState.SignedOut, phone.account.state.value)
            assertEquals(listOf("آية الكرسي"), phone.notes())
            // A new account is met anew, with nothing taken for deleted.
            phone.signIn("other")
            assertEquals(SyncStatus.SYNCED, phone.status)
            assertEquals(listOf("آية الكرسي"), phone.notes())
        }

    @Test
    fun anEndedSessionOrAnOldAppStopsTheSyncAndNothingElse() =
        runBlocking {
            phone.signIn()
            server.sessionsEnded = true
            phone.fill()
            phone.account.syncs.run()
            assertEquals(SyncStatus.SESSION_ENDED, phone.status)

            server.sessionsEnded = false
            phone.signIn()
            assertEquals(SyncStatus.SYNCED, phone.status)
            assertTrue(server.held(READER, SyncSpace.LIBRARY).keys.any { it.startsWith("note/") })

            server.failure = "outdated"
            phone.account.syncs.run()
            assertEquals(SyncStatus.OUTDATED, phone.status)
            assertEquals(listOf("آية الكرسي"), phone.notes())
        }

    /** The app opens while the session is still being read, and one sync does for both. */
    @Test
    fun theAppSyncsOnceAsItStartsAndOnlyWithAReasonTo() =
        runBlocking {
            phone.signIn()
            val before = server.exchanges
            phone.restart()
            assertEquals(before, server.exchanges, "Synced a moment ago")
            assertNotNull((phone.account.state.value as AccountState.SignedIn).providers)

            phone.clock += 2.minutes
            phone.restart()
            assertEquals(before + 1, server.exchanges)

            // Read within the minute, by a process that was ended before it sent it.
            phone.settings.setLastPage(60)
            phone.restart()
            assertEquals(before + 2, server.exchanges)
            assertFalse(phone.account.syncs.hasNews())

            // The clock was a day ahead at the last sync, and is right again.
            phone.clock -= 1.days
            phone.restart()
            assertEquals(before + 3, server.exchanges)

            // Ended as it erased the data to sign out, a moment after it had sent the last of it.
            RecordSyncStore(phone.store).erase()
            phone.restart()
            assertEquals(60, phone.settings.lastPage.first())
        }

    /** The first sync of an account may take a while, and the reader leave the app and come back meanwhile. */
    @Test
    fun theAppOpenedAgainDuringASyncAsksForNoOther() =
        runBlocking {
            phone.signIn()
            phone.clock += 2.minutes
            val before = server.exchanges
            server.exchanging = {
                val asked = phone.timeAsked.value
                phone.account.opened()
                // Until it has found that the last sync is too long ago.
                phone.timeAsked.first { it > asked }
            }
            phone.account.syncs.run()
            phone.settle()
            assertEquals(before + 1, server.exchanges)
        }

    /** On a slow line an answer may take many minutes. */
    @Test
    fun leavingDoesNotWaitForTheAnswerToASync() =
        runBlocking {
            for (leave in listOf<suspend () -> AccountResult>(
                { phone.account.signOut(false) },
                phone.account::delete,
            )) {
                phone.signIn()
                phone.fill()
                val asked = CompletableDeferred<Unit>()
                val answered = CompletableDeferred<Unit>()
                server.exchanging = {
                    asked.complete(Unit)
                    answered.await()
                }
                val syncs = List(2) { launch { phone.account.syncs.run() } }
                asked.await()
                val leaving = async { leave() }
                assertEquals(AccountResult.DONE, leaving.before(answered))
                syncs.joinAll()
                assertEquals(AccountState.SignedOut, phone.account.state.value)
                assertEquals(listOf("آية الكرسي"), phone.notes())
                server.exchanging = {}
            }
            phone.signIn()
            assertEquals(SyncStatus.SYNCED, phone.status)
            assertTrue(server.held(READER, SyncSpace.LIBRARY).keys.any { it.startsWith("note/") })
        }

    @Test
    fun signingOutErasesNothingWhileTheRestIsStillBeingSent() =
        runBlocking {
            val slow = Device(server, sentWithin = 50.milliseconds).also(devices::add)
            slow.signIn()
            slow.fill()
            val goesOn = CompletableDeferred<Unit>()
            server.exchanging = { goesOn.await() }
            val before = server.exchanges
            val leaving = async { slow.account.signOut(erase = true) }
            assertEquals(AccountResult.UNSENT, leaving.before(goesOn))
            assertEquals(1, slow.notes().size)

            slow.settle()
            assertEquals(SyncStatus.SYNCED, slow.status)
            assertEquals(before + 1, server.exchanges, "The sync under way was begun again")
        }

    /** Cut off at a time of its own, a long answer on a slow line is begun again for ever. */
    @Test
    fun aSyncHasTheTimeASlowLineTakesAndNotForEver() =
        runBlocking {
            phone.signIn()
            val answering = assertNotNull(server.limits["/api/mutation"])
            assertTrue(
                assertNotNull(answering.requestTimeoutMillis) in
                    5.minutes.inWholeMilliseconds..30.minutes.inWholeMilliseconds,
            )
            phone.saved.save(BAQARAH, "ن".repeat(100_000))
            phone.account.syncs.run()
            val sending = assertNotNull(server.limits["/api/mutation"])
            assertTrue(assertNotNull(sending.socketTimeoutMillis) > assertNotNull(answering.socketTimeoutMillis))
        }

    /** It would keep the radio on for as long again, on a line that is too slow. */
    @Test
    fun aSyncThatTookTheLongestIsNotTriedAgainAtOnce() =
        runBlocking {
            var asked = 0
            val client =
                HttpClient(
                    MockEngine {
                        asked++
                        throw HttpRequestTimeoutException(it)
                    },
                ) {
                    install(HttpRequestRetry)
                    install(HttpTimeout)
                }
            val api = AccountApi(AccountServer(deployment = "test", scheme = "aywabayan"), lazyOf(client))
            val failure = assertFailsWith<AccountFailure> { api.exchange(READER, emptyList()) }
            assertEquals(AccountFailure.Reason.OFFLINE, failure.reason)
            assertEquals(1, asked)
        }

    @Test
    fun aLateAnswerDoesNotHideTheProviderAddedMeanwhile() =
        runBlocking {
            phone.signIn()
            server.providers = {
                server.providers = { listOf("apple", "google") }
                phone.browse("empty")
                listOf("apple")
            }
            phone.restart()
            assertEquals(
                setOf(AccountProvider.APPLE, AccountProvider.GOOGLE),
                (phone.account.state.value as AccountState.SignedIn).providers,
            )
        }

    @Test
    fun aLateAnswerAboutOneReaderIsNotShownToTheNext() =
        runBlocking {
            phone.signIn()
            server.providers = { user ->
                // The next one gets no answer, which would hide a late one that is shown.
                if (user != READER) throw IOException("Connection reset")
                phone.account.signOut(erase = false)
                phone.account.signIn(AccountProvider.GOOGLE, SystemToken("other", "nonce"))
                listOf("apple")
            }
            phone.restart()
            val shown = phone.account.state.value as AccountState.SignedIn
            assertEquals("other", shown.user.id)
            assertNull(shown.providers)
        }

    @Test
    fun anAddressTheAppDidNotAskForSignsNobodyIn() =
        runBlocking {
            assertEquals(AccountResult.CANCELLED, phone.account.finish("aywabayan://signed-in?code=stolen"))
            assertEquals(AccountState.SignedOut, phone.started())
        }

    private class Device(
        private val server: AccountServerDouble,
        settings: Preferences = emptyPreferences(),
        failReads: Boolean = false,
        private val sentWithin: Duration = 1.minutes,
    ) {
        /** What nothing in the account caught: it would end the app. */
        var crash: Throwable? = null

        /** Stands still until a test turns it on. */
        var clock = Clock.System.now()

        /** How often the account asked for the time. */
        val timeAsked = MutableStateFlow(0)
        private var scope = process()
        private val database = Room.inMemoryDatabaseBuilder<AyWaBayanDatabase>().buildAyWaBayanDatabase()
        private val vault = MemoryVault()
        private val device = InMemoryPreferencesDataStore()
        val store = InMemoryPreferencesDataStore(settings, failReads)
        val settings = DataStoreSettingsRepository(store)
        val hifz = DataStoreHifzRepository(store)
        val listening = DiskListeningLibrary(store, { error("No recordings") })
        val wird = DataStoreWirdRepository(store)
        val bookmarks = RoomBookmarkRepository(database.bookmarkDao())
        private val mushaf = OnePageMushaf(42)
        val saved = RoomSavedAyahRepository(database.savedAyahDao(), mushaf)
        val passages = RoomTafsirAnnotationRepository(database.tafsirAnnotationDao(), mushaf)
        var account = repository()
            private set

        /** How often what is kept besides the stores of the sync was erased. */
        var restErased = 0

        private fun process() =
            CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> crash = e })

        private fun repository() =
            LocalAccountRepository(
                api = server.api(),
                vault = vault,
                device = device,
                stores =
                    listOf(
                        LibrarySyncStore(database, mushaf::pageOf),
                        PassageSyncStore(database),
                        RecordSyncStore(store),
                    ),
                scope = scope,
                eraseRest = { restErased++ },
                now = {
                    timeAsked.update { it + 1 }
                    clock.toEpochMilliseconds()
                },
                sentWithin = sentWithin,
            )

        /** The process is ended, and the app opened again: returns when it has nothing more to do for that. */
        suspend fun restart() {
            scope.coroutineContext.job.cancelAndJoin()
            scope = process()
            account = repository()
            account.opened()
            settle()
            // A sync that waits for another is one more of the start.
            account.syncs.lock.withLock {}
        }

        val status get() = (account.state.value as AccountState.SignedIn).sync

        suspend fun started() = account.state.first { it != AccountState.Loading }

        suspend fun signIn(user: String = READER) {
            started()
            assertEquals(AccountResult.DONE, account.signIn(AccountProvider.APPLE, SystemToken(user, "nonce")))
            settle()
            account.syncs.run()
        }

        /**
         * Waits for the syncs the account began by itself: when the app opens, when a reader signs in, and when it could
         * not send everything before they sign out. The first of its jobs watches the stores and never ends.
         */
        suspend fun settle() =
            scope.coroutineContext.job.children
                .drop(1)
                .toList()
                .joinAll()

        /** A sign-in in the browser as [user]: its code is their id ([AccountServerDouble]). */
        suspend fun browse(user: String): AccountResult {
            account.page(AccountProvider.GOOGLE)
            return account.finish("aywabayan://signed-in?code=$user")
        }

        suspend fun know(unit: Int) =
            hifz.update { it.after(HifzCommand.Know(listOf(HifzKnown(unit, HifzStrength.WEAK))), TODAY) }

        suspend fun known() =
            hifz.record
                .first()
                .units
                .map { it.id }

        suspend fun unit(id: Int) =
            hifz.record
                .first()
                .units
                .first { it.id == id }

        suspend fun stars() = listening.favorites.first()

        suspend fun notes() = saved.entries(notes = true).first().map { it.note }

        suspend fun minutes() =
            wird.record
                .first()
                .days
                .single()
                .seconds

        suspend fun read(seconds: Int) {
            wird.update { it.after(WirdCommand.Read(day = TODAY, seconds = seconds, pages = emptyList()), TODAY) }
        }

        /** What the screens show of it all. */
        suspend fun seen(): List<Any?> =
            listOf(
                bookmarks.bookmarks.first().map { Triple(it.name, it.color, it.placement) },
                saved.entries(notes = true).first(),
                saved.entries(notes = false).first(),
                passages.all().first(),
                hifz.record.first(),
                wird.record.first(),
                settings.memorization.first().marks,
                settings.lastPage.first(),
                listening.favorites.first(),
            )

        suspend fun fill() {
            bookmarks.place(1, BAQARAH, "saadi")
            saved.save(BAQARAH, "آية الكرسي")
            saved.save(BAQARAH, null, source = "@irab")
            val passage = AnnotationPassage(2, 1, "أي: ننزهك.", "أي:ننزهك.", "", "")
            passages.save(null, AyahKey(2, 30), "saadi", passage, AnnotationColor.Benefit, "فائدة")
            hifz.update {
                it.after(HifzCommand.Begin(HifzPlan(minutes = 35), listOf(HifzKnown(3, HifzStrength.WEAK))), TODAY)
            }
            read(600)
            settings.updateMemorization { it.copy(marks = mapOf("2:255:3" to WordMark(42, MarkColor.GREEN))) }
            settings.setLastPage(42)
            listening.updateFavorites { ListeningFavorites(setOf("husary", "newer"), setOf("tvquran-707")) }
        }

        fun close() {
            // A sync in the middle of a query on a closed database takes the whole JVM down.
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            database.close()
        }
    }

    /** What came of it before the server [answers]. One that waits for that gets it in the end, and fails, not hangs. */
    private suspend fun <T> Deferred<T>.before(answers: CompletableDeferred<Unit>): T? =
        withTimeoutOrNull(2.minutes) { await() }.also { answers.complete(Unit) }

    private companion object {
        const val READER = "reader"
        const val TODAY = 20_000
        val BAQARAH = AyahKey(2, 255)
    }
}
