package com.haithamassoli.aywabayan.ui.study

import com.haithamassoli.aywabayan.data.study.StudyRepository

/**
 * Whether the mushaf prints the basmala above the first ayah of [surah]: over every surah but al-Fatihah, whose first
 * ayah it is, and at-Tawbah, which has none. The pack's text of a first ayah never holds it.
 */
internal fun opensWithBasmala(surah: Int): Boolean = surah != FATIHAH && surah != TAWBAH

/** The basmala as the pack writes it, the first ayah of al-Fatihah; `null` when the pack does not have it. */
internal suspend fun StudyRepository.basmala(): String? = ayahTexts(FATIHAH, 1..1).firstOrNull()?.uthmani

private const val FATIHAH = 1
private const val TAWBAH = 9
