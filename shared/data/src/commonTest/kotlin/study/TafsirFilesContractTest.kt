package com.haithamassoli.aywabayan.data.study

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What every [platformTafsirFiles] must do, run against the real file system of each platform. The failures are
 * provoked with paths the platform must refuse whoever runs the test (a non-empty folder to delete, a folder
 * under a regular file), not with permissions, which differ between CI and a developer machine.
 */
abstract class TafsirFilesContractTest {
    internal abstract val files: TafsirFiles

    /** A new empty folder for one test. */
    abstract fun temporaryDirectory(): String

    abstract fun writeText(
        path: String,
        text: String,
    )

    abstract fun readText(path: String): String

    @Test
    fun deletingAMissingFileSucceeds() {
        files.delete("${temporaryDirectory()}/missing.db")
    }

    @Test
    fun deletingRemovesTheFile() {
        val path = "${temporaryDirectory()}/book.db"
        writeText(path, "book")

        files.delete(path)

        assertFalse(files.exists(path))
    }

    @Test
    fun aDeletionThePlatformRefusesThrows() {
        val folder = "${temporaryDirectory()}/book.db"
        files.createDirectories(folder)
        writeText("$folder/inside", "keeps the folder non-empty")

        assertFailsWith<TafsirFileException> { files.delete(folder) }
    }

    @Test
    fun creatingDirectoriesCreatesParentsAndAcceptsExistingOnes() {
        val path = "${temporaryDirectory()}/a/b/c"

        files.createDirectories(path)
        files.createDirectories(path)

        writeText("$path/file", "x")
        assertTrue(files.exists("$path/file"))
    }

    @Test
    fun creatingADirectoryUnderAFileThrows() {
        val file = "${temporaryDirectory()}/file"
        writeText(file, "x")

        assertFailsWith<TafsirFileException> { files.createDirectories("$file/child") }
    }

    @Test
    fun copyingWritesTheContentAndReportsProgressToTheEnd() =
        runTest {
            val directory = temporaryDirectory()
            writeText("$directory/source", "content")
            val progress = mutableListOf<Float>()

            files.copy("$directory/source", "$directory/target") { progress += it }

            assertEquals("content", readText("$directory/target"))
            assertEquals(1f, progress.last())
        }

    @Test
    fun copyingAMissingSourceThrows() =
        runTest {
            val directory = temporaryDirectory()

            assertFailsWith<TafsirFileException> { files.copy("$directory/missing", "$directory/target") {} }
        }

    @Test
    fun replacingSwapsTheDestinationForTheSource() {
        val directory = temporaryDirectory()
        writeText("$directory/new", "new")
        writeText("$directory/book.db", "old")

        files.replace("$directory/new", "$directory/book.db")

        assertEquals("new", readText("$directory/book.db"))
        assertFalse(files.exists("$directory/new"))
    }

    @Test
    fun aFailedReplacementKeepsTheDestination() {
        val directory = temporaryDirectory()
        writeText("$directory/book.db", "old")

        assertFailsWith<TafsirFileException> { files.replace("$directory/missing", "$directory/book.db") }

        assertEquals("old", readText("$directory/book.db"))
    }
}
