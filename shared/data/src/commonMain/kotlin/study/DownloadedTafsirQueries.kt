package com.haithamassoli.aywabayan.data.study

import androidx.sqlite.SQLiteConnection
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.data.sqlite.dbKey
import com.haithamassoli.aywabayan.data.sqlite.query
import com.haithamassoli.aywabayan.data.sqlite.queryFirst

// Queries of a downloaded tafsir database ({slug}.db).
// Schema: tafsir_meta(slug, name_ar, author_ar), tafsir(ayah_key INTEGER PRIMARY KEY, text TEXT NOT NULL).

/** The tafsir text for [key] in a downloaded database, or `null` when the tafsir has no entry for the ayah. */
internal fun SQLiteConnection.loadDownloadedTafsirText(key: AyahKey): String? =
    queryFirst("SELECT text FROM tafsir WHERE ayah_key = ?", { bindInt(1, key.dbKey) }) { getText(0) }

/**
 * Why this is not a usable database of the tafsir [slug], or `null` when it is. A file of another book would
 * otherwise be shown under this book's name, and a file without the expected columns would fail on every ayah.
 *
 * [thorough] adds SQLite's `quick_check`, which reads every page: worth its cost once, before a copied file is
 * installed, not on every start. Throws `SQLiteException` when the file is not an SQLite database at all.
 */
internal fun SQLiteConnection.downloadedTafsirProblem(
    slug: String,
    thorough: Boolean,
): String? {
    if (thorough) {
        val check = query("PRAGMA quick_check") { getText(0) }
        if (check != listOf("ok")) return "quick_check failed: ${check.take(MAX_REPORTED_ERRORS)}"
    }
    // Compiling the statement checks that the table and both columns exist, without reading a row.
    prepare("SELECT ayah_key, text FROM tafsir WHERE ayah_key = ?").close()
    val found = queryFirst("SELECT slug FROM tafsir_meta") { getText(0) }
    return if (found == slug) null else "tafsir_meta names ${found ?: "no book"}, expected $slug"
}

private const val MAX_REPORTED_ERRORS = 3
