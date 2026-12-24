package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [HifzRepository]. */
internal class FakeHifzRepository(
    initial: HifzRecord = HifzRecord(),
) : HifzRepository {
    override val record = MutableStateFlow(initial)

    override suspend fun update(transform: (HifzRecord) -> HifzRecord) = record.update(transform)
}
