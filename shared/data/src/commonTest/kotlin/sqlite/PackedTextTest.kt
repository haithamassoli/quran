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
}
