package com.haithamassoli.aywabayan.data.sqlite

import kotlin.test.Test
import kotlin.test.assertEquals

class PackedTextTest {
    /** The bytes are what the pack script writes, as `test_build_data.py` checks. */
    @Test
    fun aTextOfThePackScriptIsReadOnEveryPlatform() {
        val dictionary =
            "005a00a5ff".hexToByteArray() + "(الْحَمْدُ) مبتدأ مرفوع وعلامة رفعه الضمة الظاهرة".encodeToByteArray()
        val packed = "d3002ae9bbb1e2e6849b138126b6ddd8796315c8b43540e18e1b1bd14c038942ccbad97c6333483b9a6900"

        assertEquals("(رَبِّ) نعت مجرور وعلامة جره الكسرة الظاهرة", unpackText(packed.hexToByteArray(), dictionary))
    }

    /**
     * The sizes of the real pack, whose dictionary is nearly as long as deflate looks back and whose longest text is far
     * longer: the text begins with a passage from the far end of the dictionary, and repeats it from as far back in
     * itself. Its bytes are checked in `test_build_data.py` too.
     */
    @Test
    fun aTextLongerThanTheWindowIsReadWithADictionaryThatFillsIt() {
        val numbers = (0..<10_000).joinToString("") { "$it " }.encodeToByteArray().copyOf(32 * 1024)
        val opening = (200..<220).joinToString("") { "$it " }
        val packed =
            "eddd310d0030080030f71c33c224819b99e021eb57179dded4ebf6a9ec00000000000000000000000000000000000000" +
                "00000000000000000000000000000000000000000000000000000000000000000000000000000000000080afa1520700" +
                "000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
                "0000000000000000000000800595fa03"

        assertEquals(
            (opening + "بيان ".repeat(3555)).repeat(2) + opening,
            unpackText(packed.hexToByteArray(), "000080ff7f".hexToByteArray() + numbers),
        )
    }
}
