@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.practice.DailyPages
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.practice.RepeatStep
import com.haithamassoli.aywabayan.core.practice.dailyPages as plan
import com.haithamassoli.aywabayan.core.practice.quizOrder as order
import com.haithamassoli.aywabayan.core.practice.quizSimilar as partner
import com.haithamassoli.aywabayan.core.practice.recitationUrl as recording
import com.haithamassoli.aywabayan.core.practice.repeatStep as step
import com.haithamassoli.aywabayan.core.practice.weaknessDue as due

/**
 * Stable keys of every voice in picker order, the six the apps started with first. [recitations] gives their names
 * and how each is played.
 */
@JsExport
fun reciterIds(): Array<String> = Reciters.all.map { it.id }.toTypedArray()

/** HTTPS audio for one valid ayah of a reciter with a file per ayah; it throws for one with a file per surah. */
@JsExport
fun recitationUrl(
    reciter: String,
    surah: Int,
    ayah: Int,
): String = recording(reciter, surah, ayah)

@JsExport
class PlaybackStep internal constructor(
    step: RepeatStep,
) {
    val ayah = step.ayah
    val repetition = step.repetition
    val round = step.round
    val visibleFraction = step.visibleFraction
}

/** The zero-based playback item or null at the end of the passage. */
@JsExport
fun repeatStep(
    from: Int,
    to: Int,
    each: Int,
    rounds: Int,
    index: Int,
): PlaybackStep? = step(from, to, each, rounds, index)?.let(::PlaybackStep)

@JsExport
class ReviewPages internal constructor(
    pages: DailyPages,
) {
    val fresh = pages.fresh.toTypedArray()
    val near = pages.near.toTypedArray()
    val far = pages.far.toTypedArray()
}

/** Today's page numbers given the local calendar day offset since starting. */
@JsExport
fun dailyPages(
    start: Int,
    newCount: Int,
    nearCount: Int,
    farCount: Int,
    day: Int,
): ReviewPages = ReviewPages(plan(start, newCount, nearCount, farCount, day))

/** Zero-based prompt indices relative to the supplied range. */
@JsExport
fun quizOrder(
    kind: String,
    texts: Array<String>,
    pages: Array<Int>,
    weak: Array<Int>,
): Array<Int> = order(kind, texts.toList(), pages.toList(), weak.toList()).toTypedArray()

/** Index of a contrasting ayah within the range, or -1. */
@JsExport
fun quizSimilar(
    texts: Array<String>,
    index: Int,
): Int = partner(texts.toList(), index)

/** Whether to offer practice for this item since it was last mastered. */
@JsExport
fun weaknessDue(
    peeks: Int,
    retries: Int,
    confirmed: Boolean,
): Boolean = due(peeks, retries, confirmed)
