@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.practice.CheckGroup
import com.haithamassoli.aywabayan.core.practice.CheckLevel
import com.haithamassoli.aywabayan.core.practice.PageStanding
import com.haithamassoli.aywabayan.core.practice.Slip
import com.haithamassoli.aywabayan.core.practice.coversPage as covers
import com.haithamassoli.aywabayan.core.practice.isMemorizationNote as memorizationNote
import com.haithamassoli.aywabayan.core.practice.vowelId as vowel

/** The groups a recitation can check besides the words: `letters`, `vowels`, `madd`, `tafkheem`, `ghunna`, `qalqalah`. */
@JsExport
fun checkGroups(): Array<String> = CheckGroup.entries.map { it.id }.toTypedArray()

/** The groups a level (`easy`, `normal` or `strict`) checks. */
@JsExport
fun checkGroupsOf(level: String): Array<String> =
    CheckLevel.entries
        .first { it.id == level }
        .groups
        .map { it.id }
        .toTypedArray()

/** The level that checks exactly [groups], or `null` for the reader's own choice of them. */
@JsExport
fun checkLevelOf(groups: Array<String>): String? = CheckLevel.of(CheckGroup.of(groups.toList()))?.id

/** Tilawa's error classes of [groups]: what its `pronunciation.classes` takes. */
@JsExport
fun checkClasses(groups: Array<String>): Array<String> =
    CheckGroup.of(groups.toList()).flatMap { it.classes }.toTypedArray()

/** The group of an error class, or `null` for a change in the words. */
@JsExport
fun checkGroupOfClass(kind: String): String? = CheckGroup.ofClass(kind)?.id

/** Whether an error class is a mistake of memory rather than a note on pronunciation. */
@JsExport
fun isMemorizationNote(kind: String): Boolean = memorizationNote(kind)

/** The one sound a note is about: a letter or a vowel's sign ([vowelId]); [heard] is `null` for a vowel left out. */
@JsExport
@JsName("RecitationSlip")
class JsSlip internal constructor(
    val expected: String,
    val heard: String?,
)

/** What to show of a checker event's phonemes, or `null` when they are not one plain change. */
@JsExport
fun recitationSlip(
    kind: String,
    expected: String?,
    observed: String?,
): JsSlip? = Slip.of(kind, expected, observed)?.let { JsSlip(it.expected, it.heard) }

/** Whether a saved sign is one [recitationSlip] gives. */
@JsExport
fun isSlipSign(sign: String): Boolean = Slip.isSign(sign)

/** `fatha`, `kasra`, `damma`, `alif`, `ya` or `waw` for a vowel's sign; `null` for a letter. */
@JsExport
fun vowelId(sign: String): String? = vowel(sign)

/** `clean`, `few` or `many`: how a page went ([mistakes] of memory only, [hints] in words). */
@JsExport
fun pageStanding(
    words: Int,
    mistakes: Int,
    hints: Int,
): String = PageStanding.of(words, mistakes, hints).id

/** Whether a recitation covered a page; [reached] has an entry for each of its words, in reading order. */
@JsExport
fun coversPage(reached: Array<Boolean>): Boolean = covers(reached.toList())
