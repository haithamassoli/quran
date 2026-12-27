package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS

/**
 * A voice the reader can listen to. The catalog is [Reciters]; [id] is what preferences and download folders keep,
 * so it never changes once released.
 *
 * @property person whose voice it is. Several recordings can be of the same person.
 * @property recording what sets a recording apart from the plain one of the same person, such as «مجوّد».
 * @property partial the surahs of a voice that recorded only some, in the order of the mushaf; null for all of them.
 *   What is listed, played next, drawn or downloaded goes by [surahs], never by the count of the mushaf.
 */
data class Reciter(
    val id: String,
    val person: String,
    val audio: RecitationAudio,
    /** Approximate size of all it recorded, measured when the entry was added. The source may re-encode. */
    val downloadBytes: Long,
    val recording: String? = null,
    val partial: List<Int>? = null,
) {
    /** The surahs of this voice, in the order of the mushaf. */
    val surahs: List<Int> get() = partial ?: wholeMushaf

    val complete: Boolean get() = partial == null

    /** Every ayah it recorded: what a finished download holds. */
    val ayahCount: Int get() = surahs.sumOf { Surahs.all[it - 1].ayahCount }

    fun recites(surah: Int): Boolean = surah in surahs

    /** The surah it recorded before or after [surah], which it need not have itself; null past either end. */
    fun surahAfter(surah: Int): Int? = surahs.firstOrNull { it > surah }

    fun surahBefore(surah: Int): Int? = surahs.lastOrNull { it < surah }

    /** [surah], or where this voice can go on instead: its next surah, and its first after its last. */
    fun surahAtOrAfter(surah: Int): Int = surahs.firstOrNull { it >= surah } ?: surahs.first()

    /**
     * The count of the ayahs in what is recited, and so its riwaya: only a surah file can be of another than Hafs, for
     * the files per ayah are cut by the mushaf's own count.
     */
    val numbering: AyahNumbering
        get() =
            when (audio) {
                is RecitationAudio.PerAyah -> AyahNumbering.HAFS
                is RecitationAudio.PerSurah -> audio.timing.numbering
            }

    /** Both in one line, «محمود خليل الحصري (مجوّد)», for a place without a layout: a widget, the car, a spoken label. */
    val name: String get() = if (recording == null) person else "$person ($recording)"
}

/** Where a reciter's voice comes from, and how the app finds one ayah in it. */
sealed interface RecitationAudio {
    /** One file per ayah under `https://everyayah.com/data/<directory>/`. */
    data class PerAyah(
        val directory: String,
    ) : RecitationAudio

    /**
     * One file per surah. [url] holds `{surah3}` for the surah number padded to three digits, or `{surah}` for the
     * number alone. An ayah is a stretch of that file, found with [timing].
     */
    data class PerSurah(
        val url: String,
        val timing: SurahTiming,
    ) : RecitationAudio
}

/**
 * The ayah timings of a surah file. [Wahy] is Wahy's own alignment of the file (https://web.wahy.net/mushaf),
 * [QuranCom] its copy of Quran.com's timings for that file, and [Mp3Quran] the timings MP3Quran publishes for its own
 * files (https://www.mp3quran.net/api): each fits only the file it was made for.
 */
sealed interface SurahTiming {
    /** The address without the surah number at its end. */
    val url: String

    /** How the timings number the ayahs: a recitation of Warsh counts them otherwise than the mushaf. */
    val numbering: AyahNumbering

    data class Wahy(
        val id: Int,
        override val numbering: AyahNumbering = AyahNumbering.HAFS,
    ) : SurahTiming {
        override val url get() = "https://web.wahy.net/api/verse-timing/$id/"
    }

    data class QuranCom(
        val id: Int,
    ) : SurahTiming {
        override val url get() = "https://web.wahy.net/api/timing/$id/"
        override val numbering get() = AyahNumbering.HAFS
    }

    data class Mp3Quran(
        val id: Int,
        override val numbering: AyahNumbering = AyahNumbering.HAFS,
    ) : SurahTiming {
        override val url get() = "https://www.mp3quran.net/api/v3/ayat_timing?read=$id&surah="
    }
}

/** One ayah inside a surah file, in milliseconds. [end] is null when the ayah runs to the end of the file. */
data class AyahSpan(
    val start: Long,
    val end: Long?,
)

private val wholeMushaf = (1..TOTAL_SURAHS).toList()

private const val FILE_DIGITS = 3

/** HTTPS audio for one ayah of a reciter that has a file per ayah. */
fun recitationUrl(
    reciter: String,
    surah: Int,
    ayah: Int,
): String {
    require(AyahKey.isValid(surah, ayah))
    val audio = Reciters.require(reciter).audio
    require(audio is RecitationAudio.PerAyah) { "$reciter has no file per ayah" }
    val file = surah.toString().padStart(FILE_DIGITS, '0') + ayah.toString().padStart(FILE_DIGITS, '0')
    return "https://everyayah.com/data/${audio.directory}/$file.mp3"
}

/** HTTPS audio for a whole surah of a reciter that has a file per surah. */
fun surahUrl(
    audio: RecitationAudio.PerSurah,
    surah: Int,
): String {
    require(surah in 1..TOTAL_SURAHS)
    return audio.url
        .replace("{surah3}", surah.toString().padStart(FILE_DIGITS, '0'))
        .replace("{surah}", surah.toString())
}

/** Where the ayah timings of one surah file are. */
fun timingUrl(
    audio: RecitationAudio.PerSurah,
    surah: Int,
): String {
    require(surah in 1..TOTAL_SURAHS)
    return audio.timing.url + surah
}

/**
 * The ayah of the mushaf that each ayah timed in one surah file opens, in order, or null for one that begins inside an
 * ayah of the mushaf ([AyahNumbering.mushafAyahs]). Null instead of a list when the timings count as the mushaf does:
 * the ayahs are then those of the pack the app holds, which decides how many there are.
 */
fun timedAyahs(
    audio: RecitationAudio.PerSurah,
    surah: Int,
): List<Int?>? {
    require(surah in 1..TOTAL_SURAHS)
    return audio.timing.numbering
        .takeIf { it != AyahNumbering.HAFS }
        ?.mushafAyahs(surah)
}

/**
 * The stretch of each ayah of a surah file, from the start of every ayah in order. An ayah ends where the next one
 * starts, so the voice runs on without a gap. The first one starts at [start] when the recitation has an opening to
 * skip, and at the beginning of the file otherwise, so the isti'adha and basmala are heard with it. The last one
 * runs to [end], or to the end of the file, also when a source gives an [end] that is not after its start. A time
 * before the file's beginning is its beginning. Ayahs that a source starts at one moment share the stretch from it.
 */
fun ayahSpans(
    starts: List<Long>,
    start: Long?,
    end: Long?,
): List<AyahSpan> {
    require(starts.isNotEmpty() && starts.zipWithNext().all { (a, b) -> a <= b })
    val times = starts.map { it.coerceAtLeast(0) }
    val last = end?.takeIf { it > times.last() }
    return times.map { at ->
        val from = if (at == times.first()) minOf(at, (start ?: 0).coerceAtLeast(0)) else at
        AyahSpan(from, times.firstOrNull { it > at } ?: last)
    }
}
