@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.study.DownloadableTafsirs
import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaImport
import com.haithamassoli.aywabayan.core.study.quranpedia.TafsirChapter

// The books of الموسوعة القرآنية, for the web app: it downloads the same files as the phones and must split them
// into the same passages. The file crosses in pieces, as it is unpacked.

/** One surah of a book: `texts[i]` is the passage under ayah `starts[i]`, and ayah `ayahs[i]` reads the one under `reads[i]`. */
@JsExport
@JsName("TafsirDumpChapter")
class JsTafsirDumpChapter internal constructor(
    val surah: Int,
    val starts: Array<Int>,
    val texts: Array<String>,
    val ayahs: Array<Int>,
    val reads: Array<Int>,
)

/**
 * Converts the file of the web's tafsir [book]. [ayahTexts] holds the words of all 6236 ayahs in mushaf order,
 * without tashkeel; they show where the passages of a book without headings open.
 */
@JsExport
@JsName("TafsirDump")
class JsTafsirDump(
    book: Int,
    ayahTexts: Array<String>,
) {
    private val entry = DownloadableTafsirs.all.first { it.webId == book }
    private val source = requireNotNull(entry.quranpedia)

    // Where each surah's first ayah is in the array.
    private val offsets = Surahs.all.runningFold(0) { sum, surah -> sum + surah.ayahCount }
    private val import =
        QuranpediaImport(source) { key: AyahKey -> ayahTexts.getOrNull(offsets[key.surah - 1] + key.ayah - 1) }

    /** Where to download the file; it is compressed with gzip. */
    val url: String = source.url

    /** How many ayahs the book covers. */
    val ayahCount: Int = entry.ayahCount

    /** Takes the next piece of the unpacked file. Throws when it is not the file of a book. */
    fun feed(bytes: ByteArray) = import.feed(bytes)

    /** The book, once the whole file has been fed. Throws when the file ended early. */
    fun chapters(): Array<JsTafsirDumpChapter> = import.chapters().map { it.toJs() }.toTypedArray()
}

private fun TafsirChapter.toJs() =
    JsTafsirDumpChapter(
        surah = surah,
        starts = passages.keys.toTypedArray(),
        texts = passages.values.toTypedArray(),
        ayahs = verses.keys.toTypedArray(),
        reads = verses.values.toTypedArray(),
    )
