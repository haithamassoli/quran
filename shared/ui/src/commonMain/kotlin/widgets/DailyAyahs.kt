package com.haithamassoli.aywabayan.ui.widgets

import com.haithamassoli.aywabayan.core.AyahKey

/**
 * The ayahs of «آية اليوم», one a day in this order, then again from the first. Each says something whole on its own:
 * none leans on the ayah before or after it, reports what someone in a story said, or asks for a prostration. They are
 * short enough to read at a glance in the smallest widget, and two days in a row never come from the same surah.
 *
 * Only the places are listed: the text is the data pack's. Raise [AYAHS_EDITION] with any change to this list or to
 * the pack's text of these ayahs, or the widgets keep showing what they have on disk.
 */
internal val dailyAyahs: List<AyahKey> =
    """
    2:45 11:115 38:29 3:200 17:82 55:60 9:119 33:41 2:195 14:41
    47:7 7:55 21:107 112:1 11:114 35:15 3:139 17:80 54:17 9:51
    29:69 2:163 14:40 42:19 6:162 20:132 95:4 10:62 35:5 3:92
    16:128 51:56 8:46 25:63 2:153 14:7 41:33 6:160 20:14 94:6
    10:58 33:70 3:31 15:49 50:16 7:204 24:56 2:152 13:28 40:60
    4:110 18:46 64:11 10:57 33:56 3:8 15:9 49:10 7:199 23:118
    """.trim().split(Regex("\\s+")).mapNotNull(AyahKey::parse)

internal const val AYAHS_EDITION = 2

/** The ayah of the calendar day [day], in days since 1970-01-01. The native widgets pick theirs by the same rule. */
internal fun ayahOf(day: Int): AyahKey = dailyAyahs[day.mod(dailyAyahs.size)]
