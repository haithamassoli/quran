@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.listening.ListeningRepeat
import com.haithamassoli.aywabayan.core.listening.RepeatScope

/** «التكرار» as plain numbers, for the player of the web: see [ListeningRepeat]. */
@JsExport
class RepeatInfo internal constructor(
    repeat: ListeningRepeat,
) {
    /** `ayah`, `passage`, `page` or `surah`. */
    val scope = repeat.scope.name.lowercase()
    val fromSurah = repeat.from.surah
    val fromAyah = repeat.from.ayah
    val toSurah = repeat.to.surah
    val toAyah = repeat.to.ayah

    /** 0 until the reader ends it. */
    val times = repeat.times
    val round = repeat.round
}

/** What is heard after an ayah of a repeat; [repeat] is null when it is complete. */
@JsExport
class RepeatNext internal constructor(
    val surah: Int,
    val ayah: Int,
    val again: Boolean,
    val repeat: RepeatInfo?,
)

private fun repeatOf(info: RepeatInfo) =
    ListeningRepeat(
        RepeatScope.valueOf(info.scope.uppercase()),
        AyahKey(info.fromSurah, info.fromAyah),
        AyahKey(info.toSurah, info.toAyah),
        info.times,
        info.round,
    )

/** A repeat, from its first round unless [round] of it is under way already. */
@JsExport
@Suppress("LongParameterList") // Plain numbers in place of two ayahs: JavaScript has no AyahKey.
fun listeningRepeat(
    scope: String,
    fromSurah: Int,
    fromAyah: Int,
    toSurah: Int,
    toAyah: Int,
    times: Int,
    round: Int = 1,
): RepeatInfo =
    RepeatInfo(
        ListeningRepeat(
            RepeatScope.valueOf(scope.uppercase()),
            AyahKey(fromSurah, fromAyah),
            AyahKey(toSurah, toAyah),
            times,
            round,
        ),
    )

/** [ListeningRepeat.after]. */
@JsExport
fun repeatAfter(
    repeat: RepeatInfo,
    surah: Int,
    ayah: Int,
): RepeatNext {
    val step = repeatOf(repeat).after(AyahKey(surah, ayah))
    return RepeatNext(step.key.surah, step.key.ayah, step.again, step.repeat?.let(::RepeatInfo))
}

/** [ListeningRepeat.movedTo]: null when the reader left the repeat. */
@JsExport
fun repeatMovedTo(
    repeat: RepeatInfo,
    surah: Int,
    ayah: Int,
): RepeatInfo? = repeatOf(repeat).movedTo(AyahKey(surah, ayah))?.let(::RepeatInfo)

/** The first and the last ayah of [surah] in the repeat, or null when it has none of them. */
@JsExport
fun repeatWithin(
    repeat: RepeatInfo,
    surah: Int,
): Array<Int>? = repeatOf(repeat).within(surah)?.let { arrayOf(it.first, it.last) }
