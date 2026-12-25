package com.haithamassoli.aywabayan.ui.similar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.hifz.MemorizedAyahs
import com.haithamassoli.aywabayan.core.hifz.memorized
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject

/** What the reader memorized, again only when that changes: every recitation changes the record it is read from. */
internal val HifzRepository.memorized: Flow<MemorizedAyahs>
    get() =
        record
            .map { it.memorized }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

/** What the similar passages are compared within; `null` until it is read, and while it is not [wanted]. */
@Composable
internal fun rememberMemorized(wanted: Boolean = true): MemorizedAyahs? {
    val hifz = koinInject<HifzRepository>()
    val ayahs by remember(hifz, wanted) {
        if (wanted) hifz.memorized else emptyFlow()
    }.collectAsStateWithLifecycle(initialValue = null)
    return ayahs
}
