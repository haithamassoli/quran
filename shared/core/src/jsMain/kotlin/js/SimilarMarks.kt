@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.AyahKey

/** The words a page underlines for one reader, by ayah. */
@JsExport
class SimilarMarks internal constructor(
    private val words: Map<AyahKey, Set<Int>>,
) {
    fun of(
        surah: Int,
        ayah: Int,
    ): Array<Int> =
        AyahKey
            .of(surah, ayah)
            ?.let(words::get)
            .orEmpty()
            .toTypedArray()
}
