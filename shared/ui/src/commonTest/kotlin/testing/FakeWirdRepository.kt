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

    override suspend fun update(transform: (WirdRecord) -> WirdRecord): WirdRecord = record.updateAndGet(transform)
}
