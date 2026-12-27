@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.backup.WebBooks

/** The backup's id (a book's slug, `@irab` or `@nozool`) of the web's tafsir [book], or `null` for an unknown one. */
@JsExport
fun backupSourceOfBook(book: Int): String? = WebBooks.sourceOf(book)

/** The web's tafsir number of a backup's [source], or `null` for a book the web app cannot show. */
@JsExport
fun bookOfBackupSource(source: String): Int? = WebBooks.numberOf(source)
