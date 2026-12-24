package com.haithamassoli.aywabayan.ui.study

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * The tafsirs of the real data pack for the host tests, read with the `sqlite3` command line tool: the host tests have no
 * SQLite driver. Without a pack a test skips itself, unless one was named.
 */
internal object PackTexts {
    private val pack = File(System.getProperty("QURAN_PACK_DIR").orEmpty())
    private val required = System.getProperty("aywabayan.packRequired") == "true"

    /** The file of the pack's database [name]. */
    fun database(name: String): File = File(pack, name)

    /** Whether there is a pack; says so when there is none. */
    fun available(): Boolean {
        val found = database(STUDY).isFile
        if (!found) {
            check(!required) { "No data pack at $pack" }
            println("Skipped: no data pack at $pack")
        }
        return found
    }

    /** The texts [sql] selects as `hex(text)`, so that line breaks in them survive the command line output. */
    fun texts(sql: String): List<String> {
        val process = ProcessBuilder("sqlite3", database(STUDY).path, sql).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        check(process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS) && process.exitValue() == 0) { output }
        return output.lines().filter { it.isNotBlank() }.map { hex -> hex.hexToByteArray().decodeToString() }
    }

    private const val STUDY = "quran-study.db"
    private const val PROCESS_TIMEOUT_SECONDS = 30L
}
