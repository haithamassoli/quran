package com.haithamassoli.aywabayan.ui.study.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.SurahInfo
import com.haithamassoli.aywabayan.core.links.LinkMode
import com.haithamassoli.aywabayan.core.links.LinkPlace
import com.haithamassoli.aywabayan.core.links.QuranLink
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.settings.ShareFormat
import com.haithamassoli.aywabayan.data.settings.SharePreferences
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicRangeReference
import com.haithamassoli.aywabayan.ui.designsystem.loadOrNull
import com.haithamassoli.aywabayan.ui.study.basmala
import com.haithamassoli.aywabayan.ui.study.opensWithBasmala
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirChoiceReader
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The tafsir shared after the ayahs: the book's name and its raw text (study markup) of each ayah it covers. */
internal data class ShareTafsir(
    val bookName: String,
    val texts: Map<AyahKey, String>,
)

/** What the share page shows. Parts read from the pack stay `null` until they arrive (or when they cannot be read). */
internal data class AyahShareUiState(
    val surah: SurahInfo,
    /** The first and last ayah shared, both in [surah]. */
    val range: IntRange,
    val preferences: SharePreferences = SharePreferences(),
    /** The texts of [range]; `null` while they load. */
    val ayahs: List<AyahTexts>? = null,
    /** The basmala, drawn above the first ayah of a surah that opens with it, as the mushaf does. */
    val basmala: String? = null,
    /** The glyph of «سورة …» in the pack's title font, for the image's header. */
    val titleCodePoint: Int? = null,
    /** The tafsir books on the device, bundled and downloaded. */
    val tafsirBooks: List<TafsirBook> = emptyList(),
    /** The chosen tafsir's texts of [range]; `null` while they load, or when no tafsir is chosen. */
    val tafsir: ShareTafsir? = null,
    /** The mode the reader is in, which the link may open too. */
    val mode: LinkMode? = null,
    /** The link opens [mode]. Asked for each share, as it is about what is on the page now. */
    val sameMode: Boolean = false,
    /** The id of the first tafsir under each ayah in the tafsir mode ([TafsirSource.id]), which that link names. */
    val reading: String? = null,
) {
    val count: Int get() = range.last - range.first + 1

    /** The tafsir the reader chose, when it is still on the device. */
    val chosenTafsir: TafsirBook? get() = tafsirBooks.firstOrNull { it.slug == preferences.tafsir }

    /** The texts of the whole [range] have been read; a stale list from the range before does not count. */
    val loaded: List<AyahTexts>?
        get() = ayahs?.takeIf { list -> list.map { it.key.ayah } == range.toList() }

    /** The image would be too tall to send: more text than about two mushaf pages. */
    val imageTooLong: Boolean get() = (loaded?.sumOf { it.uthmani.length } ?: 0) > IMAGE_TEXT_LIMIT

    /**
     * The text to share, or `null` while it cannot be made yet: the ayahs or the chosen tafsir are still loading. Made
     * once per state, as the preview, the warning and the button all read it and a long tafsir is slow to parse.
     */
    val text: String? by lazy {
        val ayahs = loaded ?: return@lazy null
        val tafsir = if (chosenTafsir == null) null else tafsir ?: return@lazy null
        ayahShareText(ayahs, preferences.script, tafsir)
    }

    /** The address of the ayahs on the site, which opens the app where it is installed ([QuranLink]). */
    val url: String
        get() {
            val opened = mode?.takeIf { sameMode }
            return QuranLink(
                place = LinkPlace.Ayahs(AyahKey(surah.number, range.first), range.last),
                mode = opened,
                tafsir = reading.takeIf { opened == LinkMode.TAFSIR },
            ).url
        }

    /** [text] with the link under it, as it is sent. */
    val message: String? get() = text?.let { if (preferences.link) "$it\n$url" else it }

    /** What goes with the image: which ayahs it holds and their link. */
    val caption: String?
        get() {
            if (!preferences.link) return null
            val reference = arabicRangeReference(AyahKey(surah.number, range.first), AyahKey(surah.number, range.last))
            return "$reference\n$url"
        }

    /** Long tafsirs (الطبري) over many ayahs would make a message no app accepts, and Android refuses to pass on. */
    val textTooLong: Boolean get() = (text?.length ?: 0) > TEXT_LIMIT

    val canShare: Boolean
        get() =
            when (preferences.format) {
                ShareFormat.IMAGE -> loaded != null && !imageTooLong
                ShareFormat.TEXT -> text != null && !textTooLong
            }

    companion object {
        /** About two mushaf pages (1,150 characters each on average); the longest ayah, 2:282, has 1,188. */
        const val IMAGE_TEXT_LIMIT = 2_400

        /** Well under the 1 MB Android lets an intent carry, at two bytes a character. */
        const val TEXT_LIMIT = 100_000
    }
}

/**
 * State of the share page opened from the sheet of [ayah] in the reader's [mode]: the ayahs to share, from [ayah]
 * onwards in its surah, and how to share them. The choices of how ([SharePreferences]) are saved for the next share; the range is not.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class AyahShareViewModel(
    ayah: AyahKey,
    mode: LinkMode?,
    private val studyRepository: StudyRepository,
    private val mushafRepository: MushafRepository,
    private val downloadedTafsirRepository: DownloadedTafsirRepository,
    private val settings: SettingsRepository,
    tafsirChoices: TafsirChoiceReader,
    logger: Logger,
) : ViewModel() {
    private val log = logger.withTag("AyahShare")
    private val surah = ayah.surahInfo
    private val range = MutableStateFlow(ayah.ayah..ayah.ayah)
    private val fixed = MutableStateFlow(AyahShareUiState(surah, range.value, mode = mode))

    private val ayahs =
        range
            .mapLatest { ayahs ->
                log.loadOrNull("texts of ${surah.number}:$ayahs") { studyRepository.ayahTexts(surah.number, ayahs) }
            }.onStart { emit(null) }

    private val books =
        tafsirChoices.choices
            .map { choices -> choices.available.filterIsInstance<TafsirSource.Book>().map { it.book } }
            .distinctUntilChanged()
            .onStart { emit(emptyList()) }

    private val tafsir =
        combine(range, settings.sharing, books) { ayahs, preferences, books ->
            books.firstOrNull { it.slug == preferences.tafsir }?.takeIf { preferences.format == ShareFormat.TEXT } to
                ayahs
        }.distinctUntilChanged()
            .transformLatest { (book, ayahs) ->
                // The texts of the range before must not be shared with this one.
                emit(null)
                if (book != null) emit(readTafsir(book, ayahs))
            }

    val state: StateFlow<AyahShareUiState> =
        combine(
            fixed,
            range,
            settings.sharing.onStart { emit(SharePreferences()) },
            ayahs,
            combine(books, tafsir, ::Pair),
        ) {
            base,
            range,
            preferences,
            texts,
            (books, tafsir),
            ->
            base.copy(range = range, preferences = preferences, ayahs = texts, tafsirBooks = books, tafsir = tafsir)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, fixed.value)

    init {
        viewModelScope.launch {
            val code = log.loadOrNull("surahs") { mushafRepository.surahs() }?.firstOrNull { it.number == surah.number }
            fixed.update { it.copy(titleCodePoint = code?.titleCodePoint) }
        }
        viewModelScope.launch {
            tafsirChoices.choices.collect { choices ->
                fixed.update { it.copy(reading = choices.selected.firstOrNull()?.id) }
            }
        }
        if (opensWithBasmala(surah.number)) {
            viewModelScope.launch {
                val basmala = log.loadOrNull("basmala") { studyRepository.basmala() }
                fixed.update { it.copy(basmala = basmala) }
            }
        }
    }

    /** Moves the first ayah to [ayah] of the surah, taking the last one with it when it would come before. */
    fun setFirst(ayah: Int) {
        val first = ayah.coerceIn(1, surah.ayahCount)
        range.update { first..maxOf(first, it.last) }
    }

    /** Moves the last ayah to [ayah] of the surah, taking the first one with it when it would come after. */
    fun setLast(ayah: Int) {
        val last = ayah.coerceIn(1, surah.ayahCount)
        range.update { minOf(it.first, last)..last }
    }

    fun openSameMode(same: Boolean) {
        fixed.update { it.copy(sameMode = same) }
    }

    fun update(transform: (SharePreferences) -> SharePreferences) {
        viewModelScope.launch {
            attemptOrNull(
                { settings.updateSharing(transform) },
            ) { e -> log.e(e) { "Could not save the share choices" } }
        }
    }

    /** The texts [book] has for [ayahs]; an ayah it cannot be read for is left out rather than failing the rest. */
    private suspend fun readTafsir(
        book: TafsirBook,
        ayahs: IntRange,
    ): ShareTafsir {
        val texts =
            ayahs.mapNotNull { number ->
                val key = AyahKey(surah.number, number)
                val entries =
                    log.loadOrNull("${book.slug} of $key") {
                        if (book.id > 0) {
                            studyRepository.tafsirs(key, setOf(book.id))
                        } else {
                            downloadedTafsirRepository.downloadedTafsirs(key, setOf(book.slug)).entries
                        }
                    }
                entries?.firstOrNull()?.let { key to it.text }
            }
        return ShareTafsir(book.nameArabic, texts.toMap())
    }
}
