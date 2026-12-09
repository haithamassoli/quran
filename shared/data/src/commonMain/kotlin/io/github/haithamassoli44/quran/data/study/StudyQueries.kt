package io.github.haithamassoli44.quran.data.study

import androidx.sqlite.SQLiteConnection
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.core.study.TafsirBook
import io.github.haithamassoli44.quran.core.study.WordStudy
import io.github.haithamassoli44.quran.core.study.wordAudioUrl
import io.github.haithamassoli44.quran.data.sqlite.dbKey
import io.github.haithamassoli44.quran.data.sqlite.getIntOrNull
import io.github.haithamassoli44.quran.data.sqlite.getTextOrNull
import io.github.haithamassoli44.quran.data.sqlite.query
import io.github.haithamassoli44.quran.data.sqlite.queryFirst

// Queries of quran-study.db (tools/quran-data/schema/study.sql).

/**
 * One word with its long texts resolved: the six `*_id` columns point into the de-duplicated `word_text` table,
 * and each LEFT JOIN is a rowid lookup.
 */
internal fun SQLiteConnection.loadWord(ref: WordRef): WordStudy? =
    queryFirst(
        "SELECT w.text, w.text_uthmani, w.root, w.translation_en, " +
            "meaning.body, irab.body, sarf.body, rasm.body, qiraat.body, qiraat_note.body, w.word_freq, w.root_freq " +
            "FROM word w " +
            "LEFT JOIN word_text meaning ON meaning.id = w.meaning_id " +
            "LEFT JOIN word_text irab ON irab.id = w.irab_id " +
            "LEFT JOIN word_text sarf ON sarf.id = w.sarf_id " +
            "LEFT JOIN word_text rasm ON rasm.id = w.rasm_id " +
            "LEFT JOIN word_text qiraat ON qiraat.id = w.qiraat_id " +
            "LEFT JOIN word_text qiraat_note ON qiraat_note.id = w.qiraat_note_id " +
            "WHERE w.word_key = ?",
        { bindInt(1, ref.dbKey) },
    ) {
        WordStudy(
            ref = ref,
            text = getText(0),
            textUthmani = getTextOrNull(1),
            root = getTextOrNull(2),
            translationEnglish = getTextOrNull(3),
            meaning = getTextOrNull(4),
            irab = getTextOrNull(5),
            sarf = getTextOrNull(6),
            rasm = getTextOrNull(7),
            qiraat = getTextOrNull(8),
            qiraatNote = getTextOrNull(9),
            wordFrequency = getIntOrNull(10),
            rootFrequency = getIntOrNull(11),
            audioUrl = wordAudioUrl(ref),
        )
    }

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

/** The uthmani text of [key] from quran-core.db, which is where the ayah texts live. */
internal fun SQLiteConnection.loadAyahText(key: AyahKey): String? =
    queryFirst("SELECT text_uthmani FROM ayah WHERE ayah_key = ?", { bindInt(1, key.dbKey) }) { getText(0) }
