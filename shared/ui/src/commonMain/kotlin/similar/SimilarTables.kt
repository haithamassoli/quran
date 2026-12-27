package com.haithamassoli.aywabayan.ui.similar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.SimilarTable
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * The scholars' table of similar passages, among the app's resources. A Koin singleton: 1.4 MB of text is read and
 * parsed once, off the main thread, and only when something asks for it: the lines of a page, the actions of an ayah,
 * which offer its similar passages only where it has some, a question of «حفظي» on them, or the review of a take.
 */
internal class SimilarTables(
    private val logger: Logger,
) {
    private val loading = Mutex()
    private val mutableTable = MutableStateFlow<SimilarTable?>(null)

    /** `null` until [load] is done. Nothing waits for it: what the table adds appears when it is there. */
    val table: StateFlow<SimilarTable?> = mutableTable.asStateFlow()

    /** The table, or `null` when it cannot be read; the next call tries again. */
    suspend fun load(): SimilarTable? =
        table.value ?: loading.withLock {
            table.value ?: logger.loadOrNull("the table of similar passages") {
                withContext(Dispatchers.Default) {
                    // The read too: it suspends, but reads (and on Android inflates) the file on the thread that asks.
                    val text = Res.readBytes("files/search/similar.tsv")
                    SimilarTable(text.decodeToString()).also {
                        // It builds each of its indexes on first use, which would be while a page is composed.
                        it.of(FIRST)
                        mutableTable.value = it
                    }
                }
            }
        }

    private companion object {
        val FIRST = AyahKey(1, 1)
    }
}

/** The table once it is read, which this asks for while [wanted]. */
@Composable
internal fun rememberSimilarTable(wanted: Boolean = true): SimilarTable? {
    val tables = koinInject<SimilarTables>()
    if (wanted) LaunchedEffect(tables) { tables.load() }
    val table by tables.table.collectAsStateWithLifecycle()
    return table.takeIf { wanted }
}
