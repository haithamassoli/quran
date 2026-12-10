package com.haithamassoli.aywabayan.data.sqlite

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.io.File
import kotlin.io.path.createTempDirectory

/**
 * Small hand-written pack databases created from the frozen schemas in `tools/quran-data/schema`, so the
 * repositories are tested against exactly the tables the pack builder produces. Gradle passes the schema
 * directory as the `aywabayan.schemaDir` system property (see `shared/data/build.gradle.kts`).
 */
internal object FixtureDatabases {
    private val schemaDirectory: File by lazy {
        val path =
            requireNotNull(System.getProperty("aywabayan.schemaDir")) {
                "Run the tests through Gradle, which sets the aywabayan.schemaDir system property"
            }
        File(path).also { require(it.isDirectory) { "No schema directory at $it" } }
    }

    /** Creates a database file from schema [schemaFile] (e.g. `core.sql`) plus the [rows] statements. */
    fun create(
        schemaFile: String,
        rows: List<String>,
    ): File {
        val directory = createTempDirectory("quran-fixture").toFile().apply { deleteOnExit() }
        val file = File(directory, schemaFile.replace(".sql", ".db")).apply { deleteOnExit() }
        val connection = BundledSQLiteDriver().open(file.path)
        try {
            (statements(File(schemaDirectory, schemaFile).readText()) + rows).forEach(connection::execSQL)
        } finally {
            connection.close()
        }
        return file
    }

    /** Splits an SQL script into statements; `--` comments are dropped first since they may contain `;`. */
    private fun statements(script: String): List<String> =
        script
            .lineSequence()
            .joinToString("\n") { it.substringBefore("--") }
            .split(';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
