package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.saveable.listSaver

/**
 * A surah whose card is open, or «علوم السورة» of the study panel once the card led there.
 *
 * @param page the page its name was pressed on; `null` from the index.
 * @param studied the page the surah starts on, while the panel shows it.
 */
@Immutable
internal data class SurahRequest(
    val surah: Int,
    val page: Int? = null,
    val studied: Int? = null,
) {
    companion object {
        val Saver =
            listSaver<SurahRequest?, Int?>(
                save = { it?.run { listOf(surah, page, studied) }.orEmpty() },
                restore = { saved -> saved.firstOrNull()?.let { SurahRequest(it, saved[1], saved[2]) } },
            )
    }
}
