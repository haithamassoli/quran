package com.haithamassoli.aywabayan.ui.search

import androidx.compose.runtime.Immutable

/** What the reader can do with the results. */
@Immutable
internal class ResultActions(
    val open: (SearchHit) -> Unit,
    val destinations: TafsirSearchDestinations,
    /** Searches for this instead, as if typed. */
    val search: (String) -> Unit,
)
