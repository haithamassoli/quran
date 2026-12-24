package com.haithamassoli.aywabayan.ui.study.tafsir

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.core.study.TafsirShelves
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.data.study.toTafsirBook
import com.haithamassoli.aywabayan.ui.designsystem.attempt
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * Something the tafsir mode can show under each ayah: a tafsir book, bundled or downloaded, or one of the
 * ayah-level sections of the pack (إعراب الآية, أسباب النزول).
 */
internal sealed interface TafsirSource {
    /** The id stored in the settings: a book's slug, or a `@` id for a section, which no slug starts with. */
    val id: String

    data class Book(
        val book: TafsirBook,
    ) : TafsirSource {
        override val id: String get() = book.slug
    }

    data object Irab : TafsirSource {
        override val id: String = "@irab"
    }

    data object Nozool : TafsirSource {
        override val id: String = "@nozool"
    }
}

/**
 * The sources the reader can choose from and the ids they chose, in the order the tafsir mode shows them.
 * [selectedIds] may name books that are not [available] (deleted downloads); they are kept so that downloading
 * the book again puts it back in its place, and they are left out of [selected].
 */
internal data class TafsirChoices(
    /** The bundled books, the installed downloaded books and the sections, in the order of [TafsirShelves]. */
    val available: List<TafsirSource>,
    val selectedIds: List<String>,
) {
    private val byId: Map<String, TafsirSource> = available.associateBy { it.id }

    val selected: List<TafsirSource> = selectedIds.distinct().mapNotNull(byId::get)

    val others: List<TafsirSource> = available.filter { it.id !in selectedIds }

    /** What the tafsir mode shows under each ayah. */
    val shown: TafsirModeChoice = TafsirModeChoice(selected)
}

/**
 * What a page of ayahs shows: the [sources] under each ayah in the reader's order (the tafsir mode), or with
 * [quranTextOnly] the ayahs alone, larger (the text mushaf, [QuranText]).
 */
internal data class TafsirModeChoice(
    val sources: List<TafsirSource>,
    val quranTextOnly: Boolean = false,
) {
    companion object {
        val QuranText = TafsirModeChoice(emptyList(), quranTextOnly = true)
    }
}

/**
 * The choices for [bundled] and the [installed] downloaded books. Until the reader chooses ([stored] `null`),
 * the tafsir mode shows the first bundled book, المختصر, as the Ayah app does.
 */
internal fun tafsirChoices(
    bundled: List<TafsirBook>,
    installed: List<TafsirBook>,
    stored: List<String>?,
): TafsirChoices {
    val available =
        bundled.map { TafsirSource.Book(it) } +
            installed.map { TafsirSource.Book(it) } +
            listOf(TafsirSource.Irab, TafsirSource.Nozool)
    return TafsirChoices(
        TafsirShelves.sorted(available) { it.id },
        stored ?: listOfNotNull(bundled.firstOrNull()?.slug),
    )
}

/**
 * These ids with the ones named in [shownOrder] put in that order, in the places they held, so that ids that are
 * not shown (books deleted from the device) keep theirs. Unchanged unless [shownOrder] names distinct ids of this
 * list.
 */
internal fun List<String>.reordered(shownOrder: List<String>): List<String> {
    val shown = shownOrder.toSet()
    if (shown.size != shownOrder.size || count { it in shown } != shown.size) return this
    val next = shownOrder.iterator()
    return map { if (it in shown) next.next() else it }
}

/**
 * Follows the reader's choice of tafsirs: the bundled books (read once), the downloaded books on the device, the
 * stored selection. Emits again when a book is installed or deleted or the selection changes.
 */
internal class TafsirChoiceReader(
    private val studyRepository: StudyRepository,
    private val downloadedTafsirRepository: DownloadedTafsirRepository,
    private val settings: SettingsRepository,
    logger: Logger,
) {
    private val log = logger.withTag("TafsirChoices")

    val choices: Flow<TafsirChoices> =
        flow {
            val bundled = log.loadOrNull("tafsir books") { studyRepository.tafsirBooks() }.orEmpty()
            emitAll(
                combine(downloadedTafsirRepository.onDevice, settings.tafsirSelection) { onDevice, stored ->
                    val installed =
                        DownloadableTafsirs.all
                            .filter { onDevice[it.slug] == TafsirDownloadState.Downloaded }
                            .map { it.toTafsirBook() }
                    tafsirChoices(bundled, installed, stored)
                },
            )
        }

    /**
     * Saves [ids] even when the caller is cancelled midway: the picker saves from its view model, which is cleared
     * as soon as the reader leaves the screen, often right after the last tick.
     */
    suspend fun save(ids: List<String>) {
        withContext(NonCancellable) {
            log.attempt("save the tafsir selection") { settings.setTafsirSelection(ids) }
        }
    }
}
