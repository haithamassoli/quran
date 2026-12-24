package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.key
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.quizOrder
import com.haithamassoli.aywabayan.core.search.SearchableAyah
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/** The ayahs that wait for a review, in the order to ask them. */
internal class Questions(
    rows: List<SearchableAyah>,
    weak: Set<AyahKey>,
) {
    val rows = rows.filter { it.key in weak }
    val order = quizOrder("weak", this.rows.map { it.text }, this.rows.map { it.page }, this.rows.indices.toList())
}
