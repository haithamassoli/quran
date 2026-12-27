package com.haithamassoli.aywabayan.data.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class JsonEntryTest {
    private val store = InMemoryPreferencesDataStore()
    private var reads = 0
    private val entry =
        JsonEntry(
            store,
            key = COUNT,
            aside = stringPreferencesKey("count_unreadable"),
            decode = { text -> text.toIntOrNull().also { reads++ } },
            encode = Int::toString,
        )

    /** The marks of a word and an option touched twice are such edits: the last one asked for has the last word. */
    @Test
    fun quickEditsAreWrittenInTheOrderTheyWereMade() =
        runTest {
            val written = mutableListOf<Int>()
            val asked = List(200) { it }
            asked.map { number -> launch { entry.update { number.also(written::add) } } }.joinAll()
            assertEquals(asked, written)
        }

    /** A word marked just before the reader closes the app. */
    @Test
    fun editsOfAScreenThatGoesAwayAreWritten() =
        runTest {
            val written = mutableListOf<Int>()
            val asked = List(200) { it }
            val edits =
                asked.map { number ->
                    launch(start = CoroutineStart.UNDISPATCHED) { entry.update { number.also(written::add) } }
                }
            edits.forEach { it.cancel() }
            edits.joinAll()
            assertEquals(asked, written)
        }

    @Test
    fun aRecordIsReadOnceForAllWhoFollowItAndAnewWhenASyncWroteIt() =
        runTest {
            store.edit { it[COUNT] = "7" }
            val seen = List(20) { async(Dispatchers.Default) { entry.read("7") } }.awaitAll()
            assertEquals(List(20) { 7 }, seen)
            assertEquals(8, entry.update { stored -> (stored ?: 0) + 1 })
            assertEquals(8, entry.read("8"))
            assertEquals(1, reads)

            store.edit { it[COUNT] = "20" }
            assertEquals(21, entry.update { stored -> (stored ?: 0) + 1 })
        }

    private companion object {
        val COUNT = stringPreferencesKey("count")
    }
}
