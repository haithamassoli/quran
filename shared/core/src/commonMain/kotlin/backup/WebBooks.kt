package com.haithamassoli.aywabayan.core.backup

import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs

/**
 * The web app numbers its tafsirs where the phones and the backup name them by slug: 1 to 6 for the books it
 * bundles (the order of `TAFSIR_BOOKS` in tools/quran-data/build_data.py), 0 for «إعراب الآية», -1 for «أسباب
 * النزول», and Wahy's own id for a book it downloads ([com.haithamassoli.aywabayan.core.study.DownloadableTafsir.wahyId]).
 * A bundled number wins over a Wahy id: «التفسير الميسر» is 2 on the web, though Wahy knows it as 54.
 */
object WebBooks {
    private val bundled = listOf("mokhtasar", "moyassar", "saadi", "baghawy", "katheer", "tabary")

    private const val IRAB = 0
    private const val NOZOOL = -1

    /** The backup's id of the web's book [number], or `null` for a number no app knows. */
    fun sourceOf(number: Int): String? =
        when {
            number == IRAB -> IRAB_SOURCE
            number == NOZOOL -> NOZOOL_SOURCE
            number in 1..bundled.size -> bundled[number - 1]
            else -> DownloadableTafsirs.all.firstOrNull { it.wahyId == number }?.slug
        }

    /** The web's number of the backup's [source], or `null` for a book the web app cannot show. */
    fun numberOf(source: String): Int? =
        when (source) {
            IRAB_SOURCE -> {
                IRAB
            }

            NOZOOL_SOURCE -> {
                NOZOOL
            }

            else -> {
                bundled.indexOf(source).takeIf { it >= 0 }?.plus(1)
                    ?: DownloadableTafsirs.find(source)?.wahyId
            }
        }
}
