package com.haithamassoli.aywabayan.core.study

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef

/** Word-by-word study content shown in the word sheet. Text fields are `null` when the source has none. */
data class WordStudy(
    val ref: WordRef,
    /** The word with harakat. */
    val text: String,
    val textUthmani: String?,
    val root: String?,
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
    /** How often this word form occurs, where, and this occurrence's rank among them. */
    val wordSurahCount: Int? = null,
    val wordAyahCount: Int? = null,
    /** 1-based position of this occurrence among all occurrences of the word form, in mushaf order. */
    val wordRank: Int? = null,
    val rootSurahCount: Int? = null,
    val rootAyahCount: Int? = null,
    /** 1-based position of this occurrence among all words of the root, in mushaf order. */
    val rootRank: Int? = null,
    /** Streamed recitation of this single word. */
    val audioUrl: String,
)

/**
 * The texts of one ayah a reader can share: [uthmani] as the mushaf writes it, and [imlaei], the same words in
 * ordinary spelling with full vowels, which `Diacritics` lightens.
 */
data class AyahTexts(
    val key: AyahKey,
    val uthmani: String,
    val imlaei: String,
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

/**
 * علوم السورة: the Surah app's surah introduction and its statistics. Texts are `null` when the source has none;
 * they carry the study-text markup (`{…}` quotations, `¬…¥` footnotes, `*…*` heading lines).
 */
data class SurahStudy(
    val surah: Int,
    /** أسماء السورة */
    val names: String?,
    /** نزول السورة */
    val revelation: String?,
    /** فضائل السورة */
    val virtues: String?,
    /** مقاصد السورة */
    val goals: String?,
    /** عدد آيات السورة after البيان في عد آي القرآن (الداني). */
    val ayahCountDani: String?,
    /** عدد آيات السورة after حسن المدد في فن العدد (الجعبري). */
    val ayahCountJabari: String?,
    val statistics: SurahStatistics,
)

/**
 * إحصائيات السورة. List-valued fields keep the source's `/`-separated form, e.g. `ز/ض/ظ`. A field is `null` when
 * the source says there is none («لا يوجد», `0` or empty).
 */
data class SurahStatistics(
    /** ترتيب السورة في النزول */
    val revelationOrder: Int,
    /** زمن نزول السورة: «مكية» or «مدنية». */
    val period: String,
    /** نوع السورة من حيث الطول, e.g. «أوساط المفصل». */
    val lengthClass: String?,
    /** نوع بداية السورة, e.g. «خبر». */
    val opening: String?,
    val ayahCount: Int,
    val uniqueAyahCount: Int?,
    val repeatedAyahs: String?,
    val wordCount: Int?,
    val longestWord: String?,
    val mostFrequentWords: String?,
    val letterCount: Int?,
    val lettersMissing: String?,
    val lettersInEveryAyah: String?,
    val mostFrequentLetter: String?,
    val harakatCount: Int?,
    val harakatMissing: String?,
    val harakatInEveryAyah: String?,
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
