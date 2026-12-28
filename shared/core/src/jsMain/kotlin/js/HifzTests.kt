@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.hifz.HifzHeard
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzRequest
import com.haithamassoli.aywabayan.core.hifz.heard
import com.haithamassoli.aywabayan.core.hifz.juzRequest
import com.haithamassoli.aywabayan.core.hifz.lines
import com.haithamassoli.aywabayan.core.hifz.quickRequest

/** The `HifzRequest` of «اختبار سريع», the same as on the phones. */
@JsExport
fun hifzQuickRequest(): String = json.encodeToString(HifzRequest.serializer(), quickRequest())

@JsExport
fun hifzJuzRequest(juz: Int): String = json.encodeToString(HifzRequest.serializer(), juzRequest(juz))

/** The lines of the mushaf that the answer to a `HifzQuestion` fills. */
@JsExport
fun hifzLines(question: String): Int = json.decodeFromString(HifzQuestion.serializer(), question).lines

/**
 * What the microphone made of an answer, a `HifzHeard`: its `grade` is `null` when it heard too little. [question] is a
 * `HifzQuestion`; [words] is how many each ayah of its answer has; [read], [left], [changed] and [told] are places of
 * words in it, from 0.
 *
 * LongParameterList is suppressed: only plain values cross, so what the shared code passes as sets comes one by one.
 */
@Suppress("LongParameterList")
@JsExport
fun hifzHeard(
    question: String,
    words: Array<Int>,
    given: Int,
    read: Array<Int>,
    left: Array<Int>,
    changed: Array<Int>,
    told: Array<Int>,
    lines: Int,
): String {
    val asked = json.decodeFromString(HifzQuestion.serializer(), question)
    val heard = asked.heard(words.toList(), given, read.toSet(), left.toSet(), lines, changed.toSet(), told.toSet())
    return json.encodeToString(HifzHeard.serializer(), heard)
}
