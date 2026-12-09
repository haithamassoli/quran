package io.github.haithamassoli44.quran.core.study

import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef

/** Word-by-word study content shown in the word sheet. Text fields are `null` when the source has none. */
data class WordStudy(
    val ref: WordRef,
    /** The word with harakat. */
    val text: String,
    val textUthmani: String?,
    val root: String?,
    val translationEnglish: String?,
    /** المعنى */
    val meaning: String?,
    /** الإعراب */
    val irab: String?,
    /** التصريف */
    val sarf: String?,
    /** الرسم */
    val rasm: String?,
    /** القراءات */
    val qiraat: String?,
    val qiraatNote: String?,
    /** Occurrences of this word form in the Quran. */
    val wordFrequency: Int?,
    /** Occurrences of the root in the Quran. */
    val rootFrequency: Int?,
    /** Streamed recitation of this single word. */
    val audioUrl: String,
)

/** Ayah-level study content. */
data class AyahStudy(
    val key: AyahKey,
    val textUthmani: String,
    /** إعراب الآية */
    val irab: String?,
    /** أسباب النزول */
    val nozool: String?,
    val tajweedNotes: String?,
)

data class TafsirBook(
    val id: Int,
    val slug: String,
    val nameArabic: String,
    val authorArabic: String,
)

data class TafsirEntry(
    val book: TafsirBook,
    val text: String,
)

/** URL of the recitation of a single word on the Surah app's public audio server. */
fun wordAudioUrl(word: WordRef): String {
    val s = word.ayah.surah
    return "https://resources.surahpedia.com/Word_by-Word/$s/${s.pad3()}${word.ayah.ayah.pad3()}${word.word.pad3()}.mp3"
}

private fun Int.pad3(): String = toString().padStart(3, '0')
