@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.Madd

/**
 * A madd cut short: its rule (`muttasil`, `muttasil_waqf`, `lazim` or `aarid`) and about how many counts it was [held],
 * where 1 is anything under two.
 */
@JsExport
@JsName("RecitationMadd")
class JsMadd internal constructor(
    val rule: String,
    val held: Int,
)

/** What to show of a checker event's `madd` in [ayah] of [surah], or of a saved one; `null` when it is none the app can explain. */
@JsExport
fun recitationMadd(
    rule: String?,
    held: Double?,
    surah: Int = 0,
    ayah: Int = 0,
): JsMadd? = Madd.of(rule, held, AyahKey.of(surah, ayah))?.let { JsMadd(it.rule.id, it.held) }
