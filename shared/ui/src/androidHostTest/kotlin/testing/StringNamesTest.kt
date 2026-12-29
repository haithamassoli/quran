package com.haithamassoli.aywabayan.ui.testing

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Two files can give one name to two texts: it compiles, and the app ends when a screen with either of them opens.
 */
class StringNamesTest {
    @Test
    fun noNameIsGivenToTwoTexts() {
        val names =
            File("src/commonMain/composeResources/values")
                .listFiles { file -> file.extension == "xml" }
                .orEmpty()
                .flatMap { file -> NAME.findAll(file.readText()).map { it.groupValues[1] } }
        assertTrue(names.isNotEmpty(), "The strings are no longer where this test looks for them")
        assertEquals(
            emptyList(),
            names
                .groupBy { it }
                .filterValues { it.size > 1 }
                .keys
                .toList(),
        )
    }

    private companion object {
        val NAME = Regex("""<(?:string|plurals|string-array) name="([^"]+)"""")
    }
}
