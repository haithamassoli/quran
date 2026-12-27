package com.haithamassoli.aywabayan.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
internal class KeptPreferencesTest {
    @Test
    fun answersWithinTheCallOnceItWasRead() =
        runTest {
            val settings = KeptPreferences(LateStore(backgroundScope))
            assertNull(pageNow(settings), "nothing is known before the first read")

            assertEquals(3, settings.data.first()[PAGE])
            assertEquals(3, pageNow(settings))
        }

    @Test
    fun aReaderAfterAWriteNeverGetsWhatWasBeforeIt() =
        runTest {
            val settings = KeptPreferences(LateStore(backgroundScope))
            settings.data.first()

            settings.edit { it[PAGE] = 4 }

            assertEquals(4, pageNow(settings))
        }

    /** The store finishes such a write anyway, and what is kept would be behind it for good. */
    @Test
    fun aWriteWhoseCallerWentAwayIsKeptToo() =
        runTest {
            val settings = KeptPreferences(LateStore(backgroundScope))
            settings.data.first()

            val caller = launch { settings.edit { it[PAGE] = 4 } }
            runCurrent()
            caller.cancel()
            advanceTimeBy(1.seconds)

            assertEquals(4, pageNow(settings))
        }

    /** The store sends a change before the write returns, and who hears of it may ask again at once. */
    @Test
    fun whoAsksOnHearingOfAWriteGetsIt() =
        runTest {
            val settings = KeptPreferences(LateStore(backgroundScope, answers = ArrayDeque(listOf(9))))
            settings.data.first()
            val asked = mutableListOf<Int?>()
            backgroundScope.launch { settings.data.drop(1).collect { asked += settings.data.first()[PAGE] } }
            advanceTimeBy(1.seconds)

            settings.edit { it[PAGE] = 4 }
            advanceTimeBy(1.seconds)

            assertEquals(listOf<Int?>(4), asked)
        }

    /** The store answers two callers in no certain order: the later write is the one to keep. */
    @Test
    fun ofTwoWritesAtOnceTheLaterIsKept() =
        runTest {
            val settings = KeptPreferences(LateStore(backgroundScope, answers = ArrayDeque(listOf(9, 1))))
            settings.data.first()

            launch { settings.edit { it[PAGE] = 4 } }
            launch { settings.edit { it[PAGE] = 5 } }
            advanceTimeBy(1.seconds)

            assertEquals(5, pageNow(settings))
        }

    @Test
    fun tellsWhatFollowsOnceEach() =
        runTest {
            val settings = KeptPreferences(LateStore(backgroundScope))
            settings.data.first()
            val pages = mutableListOf<Int?>()
            backgroundScope.launch { settings.data.collect { pages += it[PAGE] } }
            advanceTimeBy(1.seconds)

            settings.edit { it[PAGE] = 4 }
            advanceTimeBy(1.seconds)

            assertEquals(listOf<Int?>(3, 4), pages)
        }

    /** What a caller gets that does not wait; `null` when it would have to. */
    private fun TestScope.pageNow(settings: DataStore<Preferences>): Int? {
        var page: Int? = null
        val reader = launch(start = CoroutineStart.UNDISPATCHED) { page = settings.data.first()[PAGE] }
        reader.cancel()
        return page
    }
}

private val PAGE = intPreferencesKey("page")

/**
 * Answers as a `DataStore` does, never within the call, and finishes in [scope] a write whose caller went away.
 *
 * @param answers how many milliseconds after its write each caller hears of it.
 */
private class LateStore(
    private val scope: CoroutineScope,
    private val answers: ArrayDeque<Int> = ArrayDeque(),
) : DataStore<Preferences> {
    private val state = MutableStateFlow(preferencesOf(PAGE to 3))

    override val data: Flow<Preferences> = state.onStart { delay(1.milliseconds) }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        scope
            .async {
                delay(1.milliseconds)
                transform(state.value).also {
                    state.value = it
                    delay((answers.removeFirstOrNull() ?: 0).milliseconds)
                }
            }.await()
}
