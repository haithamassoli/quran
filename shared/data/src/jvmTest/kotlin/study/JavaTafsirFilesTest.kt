package com.haithamassoli.aywabayan.data.study

import java.io.File
import kotlin.io.path.createTempDirectory

class JavaTafsirFilesTest : TafsirFilesContractTest() {
    override val files: TafsirFiles = platformTafsirFiles()

    override fun temporaryDirectory(): String =
        createTempDirectory("tafsir-files").toFile().apply { deleteOnExit() }.path

    override fun writeText(
        path: String,
        text: String,
    ) = File(path).writeText(text)

    override fun readText(path: String): String = File(path).readText()
}
