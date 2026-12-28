package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs

/**
 * The two ends of a passage, each with its handle. The reader changes the passage of «استمع وردّد» on the page by these,
 * or by a tap on an ayah: it is always one range within one surah, and its ends never cross.
 */
internal enum class PassageEnd { FROM, TO }

internal operator fun Passage.contains(ayah: AyahKey) = ayah.surah == surah && ayah.ayah in from..to

internal fun Passage.at(end: PassageEnd): AyahKey = AyahKey(surah, if (end == PassageEnd.FROM) from else to)

/**
 * This passage with [end] brought to [ayah]. A handle dragged past the other end stops there, and one dragged into the
 * surah before or after, which a page can print too, stops at this surah's own first or last ayah.
 */
internal fun Passage.moved(
    end: PassageEnd,
    ayah: AyahKey,
): Passage {
    val count = Surahs.all[surah - 1].ayahCount
    val number =
        when {
            ayah.surah < surah -> 1
            ayah.surah > surah -> count
            else -> ayah.ayah
        }
    return if (end == PassageEnd.FROM) copy(from = minOf(number, to)) else copy(to = maxOf(number, from))
}

/** Which end a tap on [ayah] brings to it: the nearer one, or the last of two as near. The passage grows or shrinks. */
internal fun Passage.endNear(ayah: AyahKey): PassageEnd =
    if (ayah.surah == surah && ayah.ayah - from >= to - ayah.ayah) PassageEnd.TO else PassageEnd.FROM

/** This passage after a tap on [ayah]: its nearer end comes there. In another surah a new passage begins at the ayah. */
internal fun Passage.reaching(ayah: AyahKey): Passage =
    if (ayah.surah == surah) moved(endNear(ayah), ayah) else Passage(ayah.surah, ayah.ayah, ayah.ayah)
