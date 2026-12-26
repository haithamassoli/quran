@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.search.SimilarPassages
import com.haithamassoli.aywabayan.core.search.comparePassages

/** Ranked locations in the supplied mushaf, indexed from zero. */
@JsExport
class PassageIndex(
    texts: Array<String>,
) {
    private val index = SimilarPassages(texts.toList())

    fun matches(position: Int): Array<Int> = index.matches(position).toTypedArray()
}

/** Flags parallel to each space-separated Uthmani text, in argument order. */
@JsExport
fun passageDifferences(
    first: String,
    second: String,
): Array<Array<Boolean>> {
    val diff = comparePassages(first, second)
    return listOf(diff.first, diff.second).map { words -> words.map { it.different }.toTypedArray() }.toTypedArray()
}
