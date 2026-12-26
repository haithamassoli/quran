@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.study.resolveSegments
import com.haithamassoli.aywabayan.core.study.segmentKey
import com.haithamassoli.aywabayan.core.study.studySegments

/**
 * The segments of a tafsir entry's running text (`studySegments`): what a reader highlights, flattened as
 * `[start0, end0, start1, end1, …]`, each end exclusive, the whitespace around a segment left out.
 */
@JsExport
fun tafsirSegments(text: String): IntArray = studySegments(text).flatMap { listOf(it.first, it.last + 1) }.toIntArray()

/** What identifies a segment's text, or a run of segments' (the concatenation of their keys), across layouts. */
@JsExport
fun tafsirSegmentKey(text: String): String = segmentKey(text)

/**
 * Where a highlight of [count] segments that started at [start] and read [key], between the segments keyed [before]
 * and [after] (empty at the entry's start or end), is now among the entry's segment [keys]; `null` when its text is
 * gone or now reads the same in several places, so the highlight is kept apart rather than moved (`resolveSegments`).
 */
@JsExport
fun resolveTafsirSegments(
    keys: Array<String>,
    start: Int,
    count: Int,
    key: String,
    before: String,
    after: String,
): Int? = resolveSegments(keys.asList(), start, count, key, before, after)
