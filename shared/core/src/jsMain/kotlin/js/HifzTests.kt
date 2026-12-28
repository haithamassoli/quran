@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.hifz.HifzHeard
import com.haithamassoli.aywabayan.core.hifz.HifzQuestion
import com.haithamassoli.aywabayan.core.hifz.HifzRequest
import com.haithamassoli.aywabayan.core.hifz.askedWords
import com.haithamassoli.aywabayan.core.hifz.heard
import com.haithamassoli.aywabayan.core.hifz.juzRequest
import com.haithamassoli.aywabayan.core.hifz.lines
import com.haithamassoli.aywabayan.core.hifz.quickRequest
import com.haithamassoli.aywabayan.core.hifz.recitedThrough

/** The `HifzRequest` of «اختبار سريع», the same as on the phones. */
@JsExport
fun hifzQuickRequest(): String = json.encodeToString(HifzRequest.serializer(), quickRequest())

@JsExport
fun hifzJuzRequest(juz: Int): String = json.encodeToString(HifzRequest.serializer(), juzRequest(juz))

/** The lines of the mushaf that the answer to a `HifzQuestion` fills. */
@JsExport
fun hifzLines(question: String): Int = json.decodeFromString(HifzQuestion.serializer(), question).lines

/** How many of the [words] of the answer to a `HifzQuestion` are asked for, with the [given] ones it shows itself. */
@JsExport
fun hifzAsked(
    question: String,
    words: Int,
    given: Int,
    lines: Int,
): Int = json.decodeFromString(HifzQuestion.serializer(), question).askedWords(words, given, lines).last + 1

/** Whether the places [read] of the answer to a `HifzQuestion` reach the end of what it asks for. */
@JsExport
fun hifzRecitedThrough(
    question: String,
    words: Int,
    given: Int,
    read: Array<Int>,
    lines: Int,
): Boolean =
    json.decodeFromString(HifzQuestion.serializer(), question).recitedThrough(words, given, read.toSet(), lines)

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
