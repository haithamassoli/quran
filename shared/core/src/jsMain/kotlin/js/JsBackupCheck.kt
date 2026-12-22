@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.backup.BackupProblem
import com.haithamassoli.aywabayan.core.backup.BackupReading
import com.haithamassoli.aywabayan.core.backup.WebBooks
import com.haithamassoli.aywabayan.core.backup.decodeBackup
import com.haithamassoli.aywabayan.core.backup.encodeBackup
import com.haithamassoli.aywabayan.core.backup.backupFileName as coreBackupFileName

// The backup file (shared/core's backup package), for the web app: it checks a file exactly as the phones do, and
// a file the web writes passes the same checks before it is offered. The backup itself crosses as JSON text, so no
// Kotlin collection or Long reaches JavaScript.

/** What [readBackup] found: [json] when the file is a backup, else [problem]. */
@JsExport
@JsName("BackupCheck")
class JsBackupCheck internal constructor(
    /**
     * The backup as JSON, checked and tidied (history and reports cut to what the apps keep); `null` when it is not
     * one.
     */
    val json: String?,
    /** `"not-json"`, `"not-a-backup"`, `"newer-version"` or `"damaged"`; `null` for a backup. */
    val problem: String?,
    /** What was wrong, for the console; never shown to the reader. */
    val detail: String?,
)

/** Checks [text] as a backup file, before anything is written. */
@JsExport
fun readBackup(text: String): JsBackupCheck =
    when (val reading = decodeBackup(text)) {
        is BackupReading.Valid -> JsBackupCheck(encodeBackup(reading.backup), null, null)
        is BackupReading.Invalid -> JsBackupCheck(null, reading.problem.id, reading.detail)
    }

/** The name of a backup made on [date], the device's own day as `YYYY-MM-DD`. */
@JsExport
fun backupFileName(date: String): String = coreBackupFileName(date)

/** The backup's id (a book's slug, `@irab` or `@nozool`) of the web's tafsir [book], or `null` for an unknown one. */
@JsExport
fun backupSourceOfBook(book: Int): String? = WebBooks.sourceOf(book)

/** The web's tafsir number of a backup's [source], or `null` for a book the web app cannot show. */
@JsExport
fun bookOfBackupSource(source: String): Int? = WebBooks.numberOf(source)

private val BackupProblem.id: String
    get() =
        when (this) {
            BackupProblem.NOT_JSON -> "not-json"
            BackupProblem.NOT_A_BACKUP -> "not-a-backup"
            BackupProblem.NEWER_VERSION -> "newer-version"
            BackupProblem.DAMAGED -> "damaged"
        }
