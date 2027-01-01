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

    /** Only a surah file can be of another riwaya than Hafs: the files per ayah are cut by the mushaf's own count. */
    val riwaya: Riwaya
        get() =
            when (audio) {
                is RecitationAudio.PerAyah -> Riwaya.HAFS
                is RecitationAudio.PerSurah -> audio.riwaya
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
     * number alone. An ayah is a stretch of that file, found with [timing], whose ayahs are counted as [riwaya] does.
     */
    data class PerSurah(
        val url: String,
        val timing: SurahTiming,
        val riwaya: Riwaya = Riwaya.HAFS,
    ) : RecitationAudio
}

/**
 * The ayah timings of a surah file. [Wahy] is Wahy's own alignment of the file (https://web.wahy.net/mushaf),
 * [QuranCom] its copy of Quran.com's timings for that file, and [Mp3Quran] and [Itqan] what those two publish for their
 * own files (https://docs.mp3quran.net, https://cms.itqan.dev): each fits only the file it was made for.
 */
sealed interface SurahTiming {
    /** Where the timings of one surah are. */
    fun url(surah: Int): String

    data class Wahy(
        val id: Int,
    ) : SurahTiming {
        override fun url(surah: Int) = "https://web.wahy.net/api/verse-timing/$id/$surah"
    }

    data class QuranCom(
        val id: Int,
    ) : SurahTiming {
        override fun url(surah: Int) = "https://web.wahy.net/api/timing/$id/$surah"
    }

    /**
     * @property folder the recitation, `<reciter>/r<number>`: the name of its files' folder too.
     * @property formerRead its number in MP3Quran's former API (v3), for a voice that was released with the timings of
     *   that one: a browser keeps them under their address, which [formerUrl] gives.
     * @property former the surahs that are still timed by the former API alone.
     */
    data class Mp3Quran(
        val folder: String,
        val formerRead: Int? = null,
        val former: List<Int> = emptyList(),
    ) : SurahTiming {
        override fun url(surah: Int) =
            formerUrl(surah)?.takeIf { surah in former }
                ?: "https://api.mp3quran.net/v4/recitations/$folder/surahs/$surah/ayah-timings"

        fun formerUrl(surah: Int): String? =
            formerRead?.let { "https://www.mp3quran.net/api/v3/ayat_timing?read=$it&surah=$surah" }
    }

    /**
     * @property version the published version that was checked. Itqan never changes one, so a correction there reaches
     *   the apps with an update of theirs, after it was compared with the files.
     * @property quality the encoding of the files that [version] is asked for, null for the recitation's own.
     */
    data class Itqan(
        val id: Int,
        val version: String,
        val quality: String? = null,
    ) : SurahTiming {
        override fun url(surah: Int) =
            "https://api.cms.itqan.dev/recitations/$id/?surah=$surah&version=$version" +
                quality?.let { "&quality=$it" }.orEmpty()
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
    return audio.timing.url(surah)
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
    return audio.riwaya.numbering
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
