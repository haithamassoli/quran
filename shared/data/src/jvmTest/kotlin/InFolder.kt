package com.haithamassoli.aywabayan.data

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory

/** Runs [test] with a folder of its own, deleted when it ends. */
internal fun inFolder(test: suspend TestScope.(File) -> Unit) =
    runTest {
        val root = createTempDirectory().toFile()
        try {
            test(root)
        } finally {
            root.deleteRecursively()
        }
    }
