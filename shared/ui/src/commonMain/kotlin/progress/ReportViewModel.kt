package com.haithamassoli.aywabayan.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.core.progress.ProgressReport
import com.haithamassoli.aywabayan.core.progress.ProgressSpan
import com.haithamassoli.aywabayan.core.progress.progressReport
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.data.wird.WirdRepository
import com.haithamassoli.aywabayan.ui.hifz.localDays
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** The page of «التقرير», worked out anew when the reader chooses another span. */
internal class ReportViewModel(
    wird: WirdRepository,
    hifz: HifzRepository,
    logger: Logger,
) : ViewModel() {
    // A week: what a teacher who sees the reader each week asks for, and the only one with its days.
    private val chosen = MutableStateFlow(ProgressSpan.WEEK)
    val span: StateFlow<ProgressSpan> = chosen.asStateFlow()

    /** `null` until the records have been read. */
    val report: StateFlow<ProgressReport?> =
        combine(wird.record, hifz.record, localDays(), chosen) { read, memorized, day, span ->
            progressReport(read, memorized.on(day), span, day)
        }.flowOn(Dispatchers.Default)
            .catch { e -> logger.w(e) { "Could not work out the report" } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), initialValue = null)

    fun choose(span: ProgressSpan) {
        chosen.value = span
    }

    private companion object {
        /** Outlives a rotation, so the page does not blink. */
        const val KEEP_MILLIS = 5_000L
    }
}
