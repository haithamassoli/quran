package com.haithamassoli.aywabayan.core.study

/**
 * A book we keep a copy of ourselves, because its publisher let the apps carry it and offers no file of it, or one many
 * times its size: one file, compressed with gzip, with a line of JSON for each surah in order. A line is
 * `{"surah":1,"passages":{"1":"…"},"verses":{"1":1,"2":1}}`: the passages by their first ayah, in the markup of the
 * study texts, and the passage each ayah reads. The first line can have a `source` too, the credit of the book.
 * `tools/quran-data/muharrar.py` and `tools/quran-data/quranpedia.mjs` write it.
 */
data class HostedTafsir(
    /** The name of the file. A corrected book gets a new one: installed apps keep asking for the old. */
    val file: String,
    /** Size of the compressed file. */
    val downloadBytes: Long,
) {
    /** On Cloudflare R2, which lets every web page read it (CORS). docs/internals/books-and-reciters.md has the upload. */
    val url: String get() = "https://models.assoli.site/tafsirs/$file"
}
