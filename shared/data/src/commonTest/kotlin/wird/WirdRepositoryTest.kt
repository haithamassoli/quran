package com.haithamassoli.aywabayan.data.wird

import com.haithamassoli.aywabayan.core.wird.WirdCommand
import com.haithamassoli.aywabayan.core.wird.WirdKind
import com.haithamassoli.aywabayan.core.wird.after
import com.haithamassoli.aywabayan.data.settings.InMemoryPreferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class WirdRepositoryTest {
    /** A portion that was given up has no amounts until the record is read again, and the caller has to know the rest. */
    @Test
    fun anEditAnswersWithTheRecordAsItIsReadAgain() =
        runTest {
            val store = InMemoryPreferencesDataStore()
            val given = DataStoreWirdRepository(store).update { it.after(WirdCommand.End(WirdKind.READING), TODAY) }
            assertEquals(DataStoreWirdRepository(store).record.first(), given)
        }

    private companion object {
        const val TODAY = 20_807
    }
}
