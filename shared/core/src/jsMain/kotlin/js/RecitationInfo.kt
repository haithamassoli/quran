@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.practice.RecitationAudio
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.practice.SurahTiming
import com.haithamassoli.aywabayan.core.practice.ayahSpans as spans
import com.haithamassoli.aywabayan.core.practice.surahUrl as surahFile
import com.haithamassoli.aywabayan.core.practice.timedAyahs as openings
import com.haithamassoli.aywabayan.core.practice.timingUrl as timing

// The reciter catalog for the web player. The web app asks by id and gets plain values back: the sealed audio types
// become a kind string and nullable URLs, which a client component can keep without holding Kotlin objects.

/** One voice of the catalog, as the web lists it. */
@JsExport
class RecitationInfo internal constructor(
    reciter: Reciter,
) {
    val id = reciter.id
    val name = reciter.name

    /** [name] in its two parts, for a list that sets them apart; no recording for a person's plain one. */
    val person = reciter.person
    val recording = reciter.recording

    /** `ayah`: one file per ayah (EveryAyah); `surah`: one file per surah, cut at each ayah by its timings. */
    val kind = if (reciter.audio is RecitationAudio.PerAyah) "ayah" else "surah"

    /** The approximate size of all the voice recorded. A Double: JavaScript has no Long. */
    val bytes = reciter.downloadBytes.toDouble()

    /** The surahs of the voice in the order of the mushaf, fewer than 114 for one that recorded only some. */
    val surahs = reciter.surahs.toTypedArray()
}

/** Every voice in the native catalog's order: the six the apps started with, then the others by name. */
@JsExport
fun recitations(): Array<RecitationInfo> = Reciters.all.map(::RecitationInfo).toTypedArray()

/**
 * The id of the voice that [surah] is heard in when the reader asked for that surah: [reciter], or who stands in where
 * it lacks the surah (`Reciters.forSurah`). An id the catalog does not have comes back as it is.
 */
@JsExport
fun voiceForSurah(
    reciter: String,
    surah: Int,
): String = Reciters.find(reciter)?.let { Reciters.forSurah(surah, it).id } ?: reciter

private fun surahAudio(reciter: String) = Reciters.find(reciter)?.audio as? RecitationAudio.PerSurah

private fun surahAudio(
    reciter: String,
    surah: Int,
) = surahAudio(reciter)?.takeIf { Reciters.require(reciter).recites(surah) }

/**
 * HTTPS audio of a whole surah, or null for an unknown reciter, one with a file per ayah, or a surah the voice does
 * not have.
 */
@JsExport
fun surahAudioUrl(
    reciter: String,
    surah: Int,
): String? = surahAudio(reciter, surah)?.let { audio -> runCatching { surahFile(audio, surah) }.getOrNull() }

/** Where the ayah timings of one surah file are, or null as for [surahAudioUrl]. */
@JsExport
fun surahTimingUrl(
    reciter: String,
    surah: Int,
): String? = surahAudio(reciter, surah)?.let { audio -> runCatching { timing(audio, surah) }.getOrNull() }

/**
 * Where the timings of one surah file were before MP3Quran's present API, or null for a voice that never had them from
 * there: what a browser kept of them lies under this address.
 */
@JsExport
fun formerTimingUrl(
    reciter: String,
    surah: Int,
): String? = (surahAudio(reciter, surah)?.timing as? SurahTiming.Mp3Quran)?.formerUrl(surah)

/**
 * Who publishes the timings of a surah-file reciter, and so how they are written: `wahy`, `qurancom`, `mp3quran` or
 * `itqan` (`reader/listening/timing.ts` reads them); null for any other reciter.
 */
@JsExport
fun surahTimingKind(reciter: String): String? =
    when (surahAudio(reciter)?.timing) {
        is SurahTiming.Wahy -> "wahy"
        is SurahTiming.QuranCom -> "qurancom"
        is SurahTiming.Mp3Quran -> "mp3quran"
        is SurahTiming.Itqan -> "itqan"
        null -> null
    }

/**
 * The ayah of the mushaf that each ayah timed in one surah file opens, 0 for one that begins inside an ayah of the
 * mushaf: a recitation of Warsh, for one, is timed by another count. Null when the timings count as the mushaf does, and where
 * [surahTimingUrl] is null.
 */
@JsExport
fun surahTimedAyahs(
    reciter: String,
    surah: Int,
): Array<Int>? =
    surahAudio(reciter, surah)
        ?.let { audio -> runCatching { openings(audio, surah) }.getOrNull() }
        ?.map { it ?: 0 }
        ?.toTypedArray()

/**
 * The stretches of a surah file's ayahs from their starts, in milliseconds, flattened as `[start, end, start, end, …]`
 * with -1 for an end that runs to the end of the file. Empty when [starts] is empty or out of order.
 */
@JsExport
fun ayahSpans(
    starts: Array<Double>,
    start: Double?,
    end: Double?,
): Array<Double> =
    runCatching { spans(starts.map { it.toLong() }, start?.toLong(), end?.toLong()) }
        .getOrDefault(emptyList())
        .flatMap { listOf(it.start.toDouble(), it.end?.toDouble() ?: -1.0) }
        .toTypedArray()
