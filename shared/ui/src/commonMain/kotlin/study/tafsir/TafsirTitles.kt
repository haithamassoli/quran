package com.haithamassoli.aywabayan.ui.study.tafsir

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_irab
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_nozool
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The name of each source a mark can belong to, by its id ([TafsirSource.id]): the books of the pack, every book of
 * the download catalog, whether it is on the device or not (a deleted book keeps its marks), and the sections.
 */
@Immutable
internal class TafsirTitles(
    private val books: Map<String, String>,
    private val irab: String,
    private val nozool: String,
) {
    /** `null` for a book of the pack while the pack's books are read, and for an id no version of the app knew. */
    fun of(source: String): String? =
        when (source) {
            TafsirSource.Irab.id -> irab
            TafsirSource.Nozool.id -> nozool
            else -> books[source]
        }
}

/** The [TafsirTitles] of this device; the names of the pack's books arrive once they are read. */
@Composable
internal fun rememberTafsirTitles(): TafsirTitles {
    val study = koinInject<StudyRepository>()
    val logger = koinInject<Logger>()
    val bundled by produceState(emptyMap<String, String>(), study, logger) {
        value =
            logger
                .withTag("TafsirTitles")
                .loadOrNull("tafsir books") { study.tafsirBooks() }
                .orEmpty()
                .associate { it.slug to it.nameArabic }
    }
    val irab = stringResource(Res.string.study_tafsir_irab)
    val nozool = stringResource(Res.string.study_tafsir_nozool)
    return remember(bundled, irab, nozool) {
        TafsirTitles(DownloadableTafsirs.all.associate { it.slug to it.nameArabic } + bundled, irab, nozool)
    }
}
