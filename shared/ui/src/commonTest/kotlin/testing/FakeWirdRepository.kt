package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.core.wird.WirdRecord
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet

/** In-memory [WirdRepository]. */
internal class FakeWirdRepository(
    initial: WirdRecord = WirdRecord(),
) : WirdRepository {
    override val record = MutableStateFlow(initial)

    /** How often the store was asked for an edit, whether it changed anything or not. */
    var edits = 0
        private set

    override suspend fun update(transform: (WirdRecord) -> WirdRecord): WirdRecord {
        edits++
        return record.updateAndGet(transform)
    }
}
