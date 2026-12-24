package com.haithamassoli.aywabayan.core.practice

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.TOTAL_SURAHS

/**
 * A voice the reader can listen to. The catalog is [Reciters]; [id] is what preferences and download folders keep,
 * so it never changes once released.
 *
 * @property person whose voice it is. Several recordings can be of the same person.
 * @property recording what sets a recording apart from the plain one of the same person, such as «مجوّد».
 */
data class Reciter(
    val id: String,
    val person: String,
    val audio: RecitationAudio,
    /** Approximate size of the whole recitation, measured when the entry was added. The source may re-encode. */
    val downloadBytes: Long,
    val recording: String? = null,
) {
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
 * The ayah timings of a surah file. Both come from Wahy (https://web.wahy.net/mushaf), which aligned its own
 * catalog: [Wahy] is its own alignment of the file, [QuranCom] its copy of Quran.com's timings for that file.
 */
sealed interface SurahTiming {
    val url: String

    data class Wahy(
        val id: Int,
    ) : SurahTiming {
        override val url get() = "https://web.wahy.net/api/verse-timing/$id/"
    }

    data class QuranCom(
        val id: Int,
    ) : SurahTiming {
        override val url get() = "https://web.wahy.net/api/timing/$id/"
    }
}

/** One ayah inside a surah file, in milliseconds. [end] is null when the ayah runs to the end of the file. */
data class AyahSpan(
    val start: Long,
    val end: Long?,
)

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
 * The stretch of each ayah of a surah file, from the start of every ayah in order. An ayah ends where the next one
 * starts, so the voice runs on without a gap. The first one starts at [start] when the recitation has an opening to
 * skip, and at the beginning of the file otherwise, so the isti'adha and basmala are heard with it. The last one
 * runs to [end], or to the end of the file.
 */
fun ayahSpans(
    starts: List<Long>,
    start: Long?,
    end: Long?,
): List<AyahSpan> {
    require(starts.isNotEmpty() && starts.zipWithNext().all { (a, b) -> a <= b })
    return starts.mapIndexed { index, at ->
        val from = if (index == 0) minOf(at, start ?: 0) else at
        AyahSpan(from, starts.getOrNull(index + 1) ?: end)
    }
}
