package io.github.haithamassoli44.quran.data.sqlite

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class LruCacheTest {
    @Test
    fun theLeastRecentlyUsedEntryIsEvicted() {
        val cache = LruCache<Int, String>(capacity = 2)
        cache[1] = "one"
        cache[2] = "two"
        // Reading 1 makes 2 the least recently used entry.
        assertEquals("one", cache[1])

        cache[3] = "three"

        assertNull(cache[2])
        assertEquals("one", cache[1])
        assertEquals("three", cache[3])
    }

    @Test
    fun replacingAValueRefreshesItsRecency() {
        val cache = LruCache<Int, String>(capacity = 2)
        cache[1] = "one"
        cache[2] = "two"
        cache[1] = "uno"

        cache[3] = "three"

        assertEquals("uno", cache[1])
        assertNull(cache[2])
    }

    @Test
    fun getOrPutLoadsOnlyOnAMiss() {
        val cache = LruCache<Int, String>(capacity = 8)
        var loads = 0

        repeat(3) {
            val value =
                cache.getOrPut(5) {
                    loads++
                    "page 5"
                }
            assertEquals("page 5", value)
        }

        assertEquals(1, loads)
    }

    @Test
    fun capacityMustBePositive() {
        assertFailsWith<IllegalArgumentException> { LruCache<Int, String>(capacity = 0) }
    }
}
