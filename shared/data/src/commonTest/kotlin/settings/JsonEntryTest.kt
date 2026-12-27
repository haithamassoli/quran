package com.haithamassoli.aywabayan.data.settings

import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class JsonEntryTest {
    private val store = InMemoryPreferencesDataStore()
    private val entry =
        JsonEntry(
            store,
            key = stringPreferencesKey("count"),
            aside = stringPreferencesKey("count_unreadable"),
            decode = String::toIntOrNull,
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
}
