package com.haithamassoli.aywabayan.ui.study.tafsir

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.TafsirDownloadState
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.data.study.toTafsirBook
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import kotlinx.coroutines.CancellationException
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
    /** The bundled books in pack order, the installed downloaded books in catalog order, then the sections. */
    val available: List<TafsirSource>,
    val selectedIds: List<String>,
    /** The reader chose the Quran text alone: the tafsir mode shows none of [selected], which stay chosen. */
    val quranTextOnly: Boolean = false,
) {
    private val byId: Map<String, TafsirSource> = available.associateBy { it.id }

    val selected: List<TafsirSource> = selectedIds.distinct().mapNotNull(byId::get)

    val others: List<TafsirSource> = available.filter { it.id !in selectedIds }

    /** What the tafsir mode shows under each ayah. */
    val shown: TafsirModeChoice = TafsirModeChoice(if (quranTextOnly) emptyList() else selected, quranTextOnly)
}

/**
 * What the tafsir mode shows: the [sources] under each ayah in the reader's order, or with [quranTextOnly] the
 * ayahs alone, as the Ayah app's «نص القرآن» book does.
 */
internal data class TafsirModeChoice(
    val sources: List<TafsirSource>,
    val quranTextOnly: Boolean = false,
)

/**
 * The choices for [bundled] and the [installed] downloaded books. Until the reader chooses ([stored] `null`),
 * the tafsir mode shows the first bundled book, المختصر, as the Ayah app does.
 */
internal fun tafsirChoices(
    bundled: List<TafsirBook>,
    installed: List<TafsirBook>,
    stored: List<String>?,
    quranTextOnly: Boolean = false,
): TafsirChoices {
    val available =
        bundled.map { TafsirSource.Book(it) } +
            installed.map { TafsirSource.Book(it) } +
            listOf(TafsirSource.Irab, TafsirSource.Nozool)
    return TafsirChoices(available, stored ?: listOfNotNull(bundled.firstOrNull()?.slug), quranTextOnly)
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
 * stored selection and the Quran text choice. Emits again when a book is installed or deleted or a choice changes.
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
                combine(
                    downloadedTafsirRepository.onDevice,
                    settings.tafsirSelection,
                    settings.quranTextOnly,
                ) { onDevice, stored, quranTextOnly ->
                    val installed =
                        DownloadableTafsirs.all
                            .filter { onDevice[it.slug] == TafsirDownloadState.Downloaded }
                            .map { it.toTafsirBook() }
                    tafsirChoices(bundled, installed, stored, quranTextOnly)
                },
            )
        }

    /**
     * Saves [ids] and [quranTextOnly] even when the caller is cancelled midway: the picker saves from its view
     * model, which is cleared as soon as the reader leaves the screen, often right after the last tick.
     */
    suspend fun save(
        ids: List<String>,
        quranTextOnly: Boolean,
    ) = withContext(NonCancellable) {
        try {
            settings.setTafsirChoice(ids, quranTextOnly)
        } catch (e: CancellationException) {
            throw e
        } catch (
            // The settings file throws IOException and others that common code cannot all name; the screen
            // keeps its copy of the choice, so a failed save only costs it the next launch.
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            log.w(e) { "Could not save the tafsir selection" }
        }
    }
}
