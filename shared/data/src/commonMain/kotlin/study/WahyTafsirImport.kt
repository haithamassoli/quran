package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.SurahInfo
import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.data.sqlite.dbKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Makes [path] the database of [book], with the passages [fill] inserts: all of them or none. */
internal inline fun writeTafsir(
    book: DownloadableTafsir,
    path: String,
    fill: (SQLiteConnection) -> Unit,
) {
    BundledSQLiteDriver().open(path).use { db ->
        // Only the repository's disposable .tmp file is open. Keep a crash from leaving sidecars
        // beside it, where they could be picked up by a later download of the same slug.
        db.execSQL("PRAGMA journal_mode = MEMORY")
        db.execSQL("BEGIN")
        db.createTafsir(book)
        fill(db)
        db.execSQL("COMMIT")
    }
}

/** Keep the original read contract while storing a passage shared by several ayahs only once. */
internal fun SQLiteConnection.createTafsir(book: DownloadableTafsir) {
    execSQL("CREATE TABLE tafsir_meta(slug TEXT NOT NULL, name_ar TEXT NOT NULL, author_ar TEXT NOT NULL)")
    prepare("INSERT INTO tafsir_meta VALUES (?, ?, ?)").use { statement ->
        listOf(book.slug, book.nameArabic, book.authorArabic).forEachIndexed { index, value ->
            statement.bindText(index + 1, value)
        }
        statement.step()
    }
    execSQL("CREATE TABLE passage(id INTEGER PRIMARY KEY, text TEXT NOT NULL)")
    execSQL("CREATE TABLE verse(ayah_key INTEGER PRIMARY KEY, passage_id INTEGER NOT NULL)")
    execSQL("CREATE VIEW tafsir AS SELECT ayah_key, text FROM verse JOIN passage ON verse.passage_id = passage.id")
}

private val json = Json { ignoreUnknownKeys = true }

/** Wahy keys each response by ayah number. An empty object is normal for a book with selective coverage. */
internal fun SQLiteConnection.importSurah(
    surah: SurahInfo,
    response: String,
): Int {
    val entries =
        try {
            json.decodeFromString<Map<Int, WahyEntry>>(response)
        } catch (_: SerializationException) {
            // Deserialization errors can include source text, which must not be logged.
            invalidTafsir("Invalid response for surah ${surah.number}")
        }
    val passages = mutableMapOf<Int, Int>()
    prepare("INSERT INTO passage VALUES (?, ?)").use { insert ->
        for ((ayah, entry) in entries) {
            // A few source records are numbered past the end of a surah. Never guess their destination.
            // Only valid ayahs contribute to the coverage checked before installation.
            if (ayah !in 1..surah.ayahCount || !entry.hasText()) continue
            insert.bindInt(1, AyahKey(surah.number, ayah).dbKey)
            insert.bindText(2, entry.studyText())
            insert.step()
            insert.reset()
            // As in the web reader, a verse's own text wins over a range that also covers it.
            passages[ayah] = ayah
            for (number in entry.range(ayah, surah.ayahCount)) {
                if (number !in passages) passages[number] = ayah
            }
        }
    }
    insertVerses(surah.number, passages)
    return passages.size
}

/** Records which passage each ayah of [surah] reads: [passages] maps its ayahs to the ayah the passage is under. */
internal fun SQLiteConnection.insertVerses(
    surah: Int,
    passages: Map<Int, Int>,
) {
    prepare("INSERT INTO verse VALUES (?, ?)").use { insert ->
        for ((ayah, first) in passages) {
            insert.bindInt(1, AyahKey(surah, ayah).dbKey)
            insert.bindInt(2, AyahKey(surah, first).dbKey)
            insert.step()
            insert.reset()
        }
    }
}

@Serializable
private data class WahyEntry(
    val t: String,
    val r: String? = null,
    val f: List<WahyFootnote> = emptyList(),
) {
    // In the Samani and tajwid books a bare ellipsis stands for a missing entry.
    fun hasText(): Boolean = t.isNotBlank() && t.trim() != "..."

    fun range(
        ayah: Int,
        last: Int,
    ): IntRange {
        val match = r?.let(rangePattern::matchEntire) ?: return IntRange.EMPTY
        val start = match.groupValues[1].toInt()
        val end = match.groupValues[2].toInt()
        return if (start >= 1 && end <= last && ayah in start..end) start..end else IntRange.EMPTY
    }

    // Wahy marks emphasis with paired $n$ codes. Preserve the source's footnote numbers, including
    // notes without a matching marker, and keep {[n]} out of the reader's Quran quotation parser.
    fun studyText(): String =
        buildString {
            append(plainText(t))
            if (f.isNotEmpty()) appendLine()
            f.forEachIndexed { index, note ->
                append("\n[${note.number ?: index + 1}] ")
                append(plainText(note.footnote))
            }
        }
}

@Serializable
private data class WahyFootnote(
    val number: Int? = null,
    val footnote: String,
)

private val rangePattern = Regex("""([0-9]{1,3})\s*-\s*([0-9]{1,3})""")
private val formatting = Regex("""\$\d+\$""")
private val marker = Regex("""\{\[(\d+)\]\}""")

private fun plainText(raw: String): String = marker.replace(formatting.replace(raw, "")) { "[${it.groupValues[1]}]" }

internal fun invalidTafsir(detail: String): Nothing =
    throw TafsirOperationException(TafsirOperationException.Reason.InvalidFile, detail)
