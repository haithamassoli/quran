package com.haithamassoli.aywabayan.data.mushaf

import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.toByteString
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TajweedFontsTest {
    @Test
    fun verifiesBothCachedAndDownloadedPagesBeforeRendering() =
        runTest {
            val cache = createTempDirectory().toFile()
            try {
                val original = byteArrayOf(1, 2, 3)
                val digest = original.toByteString().sha256().hex()
                var calls = 0
                val fonts =
                    TajweedFonts(cache.path) { page ->
                        assertEquals(3, page)
                        calls++
                        original.copyOf()
                    }
                fonts.page(3, digest).fill(0)
                assertContentEquals(original, fonts.page(3, digest))
                assertEquals(1, calls)
                cache.resolve("qcf4/3.ttf").writeBytes(byteArrayOf(3, 2, 1))
                assertContentEquals(original, fonts.page(3, digest))
                assertEquals(2, calls)
                assertFailsWith<IllegalStateException> { fonts.page(3, "wrong digest") }
                assertFailsWith<IllegalArgumentException> { fonts.page(605, digest) }
            } finally {
                cache.deleteRecursively()
            }
        }
}
