package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.core.study.SurahStatistics
import com.haithamassoli.aywabayan.core.study.SurahStudy
import com.haithamassoli.aywabayan.core.study.TafsirBook
import com.haithamassoli.aywabayan.core.study.WordStudy
import com.haithamassoli.aywabayan.core.study.wordAudioUrl
import com.haithamassoli.aywabayan.data.sqlite.ayahKeys
import com.haithamassoli.aywabayan.data.sqlite.dbKey
import com.haithamassoli.aywabayan.data.sqlite.getIntOrNull
import com.haithamassoli.aywabayan.data.sqlite.getTextOrNull
import com.haithamassoli.aywabayan.data.sqlite.query
import com.haithamassoli.aywabayan.data.sqlite.queryFirst
import com.haithamassoli.aywabayan.data.sqlite.wordKeys

// Queries of quran-study.db (tools/quran-data/schema/study.sql).

/**
 * The study columns of a word with its long texts resolved: the six `*_id` columns point into the de-duplicated
 * `word_text` table, and each LEFT JOIN is a rowid lookup. Read the rows with [wordStudy].
 */
private const val SELECT_WORDS =
    "SELECT w.word, w.text, w.text_uthmani, w.root, " +
        "meaning.body, irab.body, sarf.body, rasm.body, qiraat.body, qiraat_note.body, " +
        "w.word_freq, w.word_surahs, w.word_ayahs, w.word_rank, " +
        "w.root_freq, w.root_surahs, w.root_ayahs, w.root_rank " +
        "FROM word w " +
        "LEFT JOIN word_text meaning ON meaning.id = w.meaning_id " +
        "LEFT JOIN word_text irab ON irab.id = w.irab_id " +
        "LEFT JOIN word_text sarf ON sarf.id = w.sarf_id " +
        "LEFT JOIN word_text rasm ON rasm.id = w.rasm_id " +
        "LEFT JOIN word_text qiraat ON qiraat.id = w.qiraat_id " +
        "LEFT JOIN word_text qiraat_note ON qiraat_note.id = w.qiraat_note_id "

/** One word, or `null` when the pack has no such word. */
internal fun SQLiteConnection.loadWord(ref: WordRef): WordStudy? =
    queryFirst("${SELECT_WORDS}WHERE w.word_key = ?", { bindInt(1, ref.dbKey) }) { wordStudy(ref.ayah) }

/** Every word of [ayah] in order: one range of `word_key`, the rowid, so a single B-tree range scan. */
internal fun SQLiteConnection.loadWords(ayah: AyahKey): List<WordStudy> =
    query(
        "${SELECT_WORDS}WHERE w.word_key BETWEEN ? AND ? ORDER BY w.word_key",
        {
            bindInt(1, ayah.wordKeys.first)
            bindInt(2, ayah.wordKeys.last)
        },
    ) { wordStudy(ayah) }

/** The current row of a [SELECT_WORDS] query, a word of [ayah]. */
private fun SQLiteStatement.wordStudy(ayah: AyahKey): WordStudy {
    val ref = WordRef(ayah, getInt(0))
    return WordStudy(
        ref = ref,
        text = getText(1),
        textUthmani = getTextOrNull(2),
        root = getTextOrNull(3),
        meaning = getTextOrNull(4),
        irab = getTextOrNull(5),
        sarf = getTextOrNull(6),
        rasm = getTextOrNull(7),
        qiraat = getTextOrNull(8),
        qiraatNote = getTextOrNull(9),
        wordFrequency = getIntOrNull(10),
        wordSurahCount = getIntOrNull(11),
        wordAyahCount = getIntOrNull(12),
        wordRank = getIntOrNull(13),
        rootFrequency = getIntOrNull(14),
        rootSurahCount = getIntOrNull(15),
        rootAyahCount = getIntOrNull(16),
        rootRank = getIntOrNull(17),
        audioUrl = wordAudioUrl(ref),
    )
}

/** علوم السورة and the statistics of surah [number]; `null` when the pack has no row for it. */
internal fun SQLiteConnection.loadSurahStudy(number: Int): SurahStudy? =
    queryFirst(
        "SELECT names, revelation, virtues, goals, ayah_count_dani, ayah_count_jabari, " +
            "revelation_order, period, length_class, opening, ayah_count, unique_ayah_count, repeated_ayahs, " +
            "word_count, longest_word, most_frequent_words, letter_count, letters_missing, letters_in_every_ayah, " +
            "most_frequent_letter, harakat_count, harakat_missing, harakat_in_every_ayah " +
            "FROM surah_study WHERE surah = ?",
        { bindInt(1, number) },
    ) {
        SurahStudy(
            surah = number,
            names = getTextOrNull(0),
            revelation = getTextOrNull(1),
            virtues = getTextOrNull(2),
            goals = getTextOrNull(3),
            ayahCountDani = getTextOrNull(4),
            ayahCountJabari = getTextOrNull(5),
            statistics =
                SurahStatistics(
                    revelationOrder = getInt(6),
                    period = getText(7),
                    lengthClass = getTextOrNull(8),
                    opening = getTextOrNull(9),
                    ayahCount = getInt(10),
                    uniqueAyahCount = getIntOrNull(11),
                    repeatedAyahs = getTextOrNull(12),
                    wordCount = getIntOrNull(13),
                    longestWord = getTextOrNull(14),
                    mostFrequentWords = getTextOrNull(15),
                    letterCount = getIntOrNull(16),
                    lettersMissing = getTextOrNull(17),
                    lettersInEveryAyah = getTextOrNull(18),
                    mostFrequentLetter = getTextOrNull(19),
                    harakatCount = getIntOrNull(20),
                    harakatMissing = getTextOrNull(21),
                    harakatInEveryAyah = getTextOrNull(22),
                ),
        )
    }

/** The الفوائد of mushaf page [page] in source order; the primary key `(page, position)` makes this one range. */
internal fun SQLiteConnection.loadPageBenefits(page: Int): List<String> =
    query("SELECT text FROM page_benefit WHERE page = ? ORDER BY position", { bindInt(1, page) }) { getText(0) }

/** The `ayah_study` columns of [key]; `null` when the ayah has no row. */
internal fun SQLiteConnection.loadAyahStudyTexts(key: AyahKey): AyahStudyTexts? =
    queryFirst("SELECT irab, nozool, tajweed_notes FROM ayah_study WHERE ayah_key = ?", { bindInt(1, key.dbKey) }) {
        AyahStudyTexts(irab = getTextOrNull(0), nozool = getTextOrNull(1), tajweedNotes = getTextOrNull(2))
    }

internal class AyahStudyTexts(
    val irab: String?,
    val nozool: String?,
    val tajweedNotes: String?,
)

/** Books ordered by id, which is the display order (1 = المختصر). */
internal fun SQLiteConnection.loadTafsirBooks(): List<TafsirBook> =
    query("SELECT book, slug, name_ar, author_ar FROM tafsir_book ORDER BY book") {
        TafsirBook(id = getInt(0), slug = getText(1), nameArabic = getText(2), authorArabic = getText(3))
    }

/** `(book id, text)` of every tafsir of [key], ordered by book. */
internal fun SQLiteConnection.loadTafsirTexts(key: AyahKey): List<Pair<Int, String>> =
    query("SELECT book, text FROM tafsir WHERE ayah_key = ? ORDER BY book", { bindInt(1, key.dbKey) }) {
        getInt(0) to getText(1)
    }

/** `(book id, text)` of the tafsirs of [key] in [books] (not empty), ordered by book. */
internal fun SQLiteConnection.loadTafsirTexts(
    key: AyahKey,
    books: Set<Int>,
): List<Pair<Int, String>> {
    val ids = books.toList()
    val placeholders = ids.joinToString(", ") { "?" }
    return query(
        "SELECT book, text FROM tafsir WHERE ayah_key = ? AND book IN ($placeholders) ORDER BY book",
        {
            bindInt(1, key.dbKey)
            ids.forEachIndexed { index, id -> bindInt(index + 2, id) }
        },
    ) { getInt(0) to getText(1) }
}

/** The uthmani text of [key] from quran-core.db, which is where the ayah texts live. */
internal fun SQLiteConnection.loadAyahText(key: AyahKey): String? =
    queryFirst("SELECT text_uthmani FROM ayah WHERE ayah_key = ?", { bindInt(1, key.dbKey) }) { getText(0) }

/**
 * The uthmani and imla'i texts of the ayahs [ayahs] of [surah] from quran-core.db, in order. Read as a range of
 * the primary key ([ayahKeys]): about 0.04 ms a call on a phone, where filtering on the unindexed `surah` and
 * `ayah` columns took 1.1 ms (docs/perf/PERFORMANCE_AUDIT.md, F6).
 */
internal fun SQLiteConnection.loadAyahTexts(
    surah: Int,
    ayahs: IntRange,
): List<AyahTexts> {
    val keys = ayahKeys(surah, ayahs)
    if (keys.isEmpty()) return emptyList()
    return query(
        "SELECT ayah, text_uthmani, text_imlaei FROM ayah WHERE ayah_key BETWEEN ? AND ? ORDER BY ayah_key",
        {
            bindInt(1, keys.first)
            bindInt(2, keys.last)
        },
    ) { AyahTexts(AyahKey(surah, getInt(0)), uthmani = getText(1), imlaei = getText(2)) }
}
