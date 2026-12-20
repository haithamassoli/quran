package com.haithamassoli.aywabayan.ui.listening

import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_AYAHS
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.search.searchSurahs
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits

/**
 * What Android Auto and CarPlay list of the recitations. A car shows lists the system draws itself and allows a few
 * taps while driving, so the tree is shallow: three folders, and every row under them plays at once.
 *
 * - «السور»: «متابعة الاستماع» first, then the 114 surahs in the voice being heard, each from where it was left.
 * - «القرّاء»: every voice, the one being heard first; a row recites the current surah in that voice.
 * - «المنزّلة»: the voices downloaded in full, which need no connection on the road.
 *
 * Identifiers are what the car sends back. They name a surah number or a reciter ID and nothing else, never a path
 * or an address, and [CarChoice.of] reads back only what this file writes.
 */
object CarFolder {
    const val ROOT = "root"
    const val SURAHS = "surahs"
    const val RECITERS = "reciters"
    const val DOWNLOADS = "downloads"

    internal val all = listOf(SURAHS, RECITERS, DOWNLOADS)
}

/** A row of a car's list. Every row is playable but the folders of the root. */
class CarItem internal constructor(
    val id: String,
    val title: String,
    /** Empty when there is nothing to add under the title. */
    val subtitle: String,
    val playable: Boolean,
    /** The surah or the voice being heard, which CarPlay marks with its playing indicator. */
    val current: Boolean,
) {
    override fun toString() = "$id|$title|$subtitle|$playable|$current"
}

internal sealed interface CarChoice {
    val id: String

    /** Where the reader left off, in the voice they chose: the recitation resumes as the play button would. */
    data object Resume : CarChoice {
        override val id = "resume"
    }

    data class Surah(
        val number: Int,
    ) : CarChoice {
        override val id get() = "$SURAH_PREFIX$number"
    }

    data class Voice(
        val reciter: Reciter,
    ) : CarChoice {
        override val id get() = "$VOICE_PREFIX${reciter.id}"
    }

    companion object {
        private const val SURAH_PREFIX = "surah/"
        private const val VOICE_PREFIX = "reciter/"

        fun of(id: String): CarChoice? =
            when {
                id == Resume.id -> {
                    Resume
                }

                id.startsWith(SURAH_PREFIX) -> {
                    id
                        .removePrefix(SURAH_PREFIX)
                        .toIntOrNull()
                        ?.let(Surahs::get)
                        ?.let { Surah(it.number) }
                }

                id.startsWith(VOICE_PREFIX) -> {
                    Reciters.find(id.removePrefix(VOICE_PREFIX))?.let(::Voice)
                }

                else -> {
                    null
                }
            }
    }
}

/** The words of the lists, read from the resources once per listing, so that [carItems] needs none. */
internal class CarLabels(
    val surahs: String,
    val reciters: String,
    val downloads: String,
    val resume: String,
    val offline: String,
    /** «الكهف · الآية ١٠ · محمود خليل الحصري». */
    val resumeDetail: (surah: String, ayah: String, reciter: String) -> String,
    /** «تُتلى الآن · الآية ١٠». */
    val now: (ayah: String) -> String,
    /** «توقّفت عند الآية ١٠». */
    val stoppedAt: (ayah: String) -> String,
    /** «١١٠ آيات». */
    val ayahs: (count: Int) -> String,
)

/**
 * The rows of [folder] for [state], or null for an identifier no folder has. [remembered] is where each surah was
 * left, see [ListeningController.rememberedAyahs].
 */
internal fun carItems(
    folder: String,
    state: ListeningState,
    remembered: Map<Int, Int>,
    labels: CarLabels,
): List<CarItem>? =
    when (folder) {
        CarFolder.ROOT -> {
            listOf(
                CarItem(CarFolder.SURAHS, labels.surahs, "", playable = false, current = false),
                CarItem(CarFolder.RECITERS, labels.reciters, "", playable = false, current = false),
                CarItem(CarFolder.DOWNLOADS, labels.downloads, "", playable = false, current = false),
            )
        }

        CarFolder.SURAHS -> {
            listOf(resumeItem(state, labels)) + Surahs.all.map { surahItem(it.number, state, remembered, labels) }
        }

        CarFolder.RECITERS -> {
            reciterOrder(Reciters.all, state.reciter).map { voiceItem(it, state, labels) }
        }

        CarFolder.DOWNLOADS -> {
            Reciters.all.filter { state.isOffline(it) }.map { voiceItem(it, state, labels) }
        }

        else -> {
            null
        }
    }

/** The row of [choice], to tell a car what it chose. */
internal fun carItem(
    choice: CarChoice,
    state: ListeningState,
    remembered: Map<Int, Int>,
    labels: CarLabels,
): CarItem =
    when (choice) {
        CarChoice.Resume -> resumeItem(state, labels)
        is CarChoice.Surah -> surahItem(choice.number, state, remembered, labels)
        is CarChoice.Voice -> voiceItem(choice.reciter, state, labels)
    }

private fun resumeItem(
    state: ListeningState,
    labels: CarLabels,
): CarItem {
    val key = state.key
    val detail = labels.resumeDetail(key.surahInfo.nameArabic, key.ayah.toArabicIndicDigits(), state.reciter.name)
    return CarItem(CarChoice.Resume.id, labels.resume, detail, playable = true, current = false)
}

private fun surahItem(
    number: Int,
    state: ListeningState,
    remembered: Map<Int, Int>,
    labels: CarLabels,
): CarItem {
    val surah = Surahs.all[number - 1]
    val subtitle =
        when (val note = surahNote(number, state.key, state.playing, remembered)) {
            is SurahNote.Now -> labels.now(note.ayah.toArabicIndicDigits())
            is SurahNote.StoppedAt -> labels.stoppedAt(note.ayah.toArabicIndicDigits())
            SurahNote.Details -> labels.ayahs(surah.ayahCount)
        }
    val current = state.playing && number == state.key.surah
    return CarItem(CarChoice.Surah(number).id, surah.nameArabic, subtitle, playable = true, current = current)
}

private fun voiceItem(
    reciter: Reciter,
    state: ListeningState,
    labels: CarLabels,
): CarItem {
    val subtitle = if (state.isOffline(reciter)) labels.offline else ""
    val current = state.playing && reciter == state.reciter
    return CarItem(CarChoice.Voice(reciter).id, reciter.name, subtitle, playable = true, current = current)
}

private fun ListeningState.isOffline(reciter: Reciter) = (downloads[reciter]?.count ?: 0) >= TOTAL_AYAHS

/**
 * What a spoken request asks for: «شغّل سورة الكهف», "play Surah Al-Kahf", «المنشاوي». The surah wins when the words
 * name both, as a surah name is the longer and rarer match; a blank request resumes. Null when nothing matches.
 */
internal fun carSearch(query: String): CarChoice? {
    if (query.isBlank()) return CarChoice.Resume
    val matches = carMatches(query)
    val surahs = matches.filterIsInstance<CarChoice.Surah>()
    // One surah named outright, else a voice, else the first of the surahs the words could be part of.
    return surahs.singleOrNull() ?: matches.firstOrNull { it is CarChoice.Voice } ?: surahs.firstOrNull()
}

/** Every surah and voice whose name holds [query], surahs first; none for words that match everything. */
internal fun carMatches(query: String): List<CarChoice> {
    if (query.isBlank()) return emptyList()
    val surahs = searchSurahs(query).takeIf { it.size < Surahs.all.size }.orEmpty()
    val voices = searchReciters(query).takeIf { it.size < Reciters.all.size }.orEmpty()
    return surahs.map { CarChoice.Surah(it.number) } + voices.map { CarChoice.Voice(it) }
}
