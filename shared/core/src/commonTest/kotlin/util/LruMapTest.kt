package com.haithamassoli.aywabayan.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LruMapTest {
    @Test
    fun theLeastRecentlyUsedEntryIsEvicted() {
        val map = LruMap<Int, String>(capacity = 2)
        map[1] = "one"
        map[2] = "two"
        // Reading 1 makes 2 the least recently used entry.
        assertEquals("one", map[1])

        map[3] = "three"

        assertTrue(1 in map)
        assertFalse(2 in map)
        assertTrue(3 in map)
        assertEquals(2, map.size)
    }

    @Test
    fun replacingAValueRefreshesItsRecency() {
        val map = LruMap<Int, String>(capacity = 2)
        map[1] = "one"
        map[2] = "two"
        map[1] = "uno"

        map[3] = "three"

        assertEquals("uno", map[1])
        assertNull(map[2])
    }

    @Test
    fun getOrPutCreatesOnlyOnAMiss() {
        val map = LruMap<Int, String>(capacity = 8)
        var created = 0

        repeat(3) {
            val value =
                map.getOrPut(5) {
                    created++
                    "page 5"
                }
            assertEquals("page 5", value)
        }

        assertEquals(1, created)
    }

    @Test
    fun removeLeavesANewerValueAlone() {
        val map = LruMap<Int, String>(capacity = 2)
        map[1] = "old"
        map[1] = "new"
        map.remove(1, "old")
        assertEquals("new", map[1])
        map.remove(1, "new")
        assertNull(map[1])
    }

    @Test
    fun trimmingKeepsTheMostRecentlyUsedEntries() {
        val map = LruMap<Int, String>(capacity = 4)
        map[1] = "one"
        map[2] = "two"
        map[3] = "three"
        map[1]

        map.trimToSize(2)

        assertEquals(2, map.size)
        assertTrue(1 in map)
        assertTrue(3 in map)
        assertFalse(2 in map)
        map.trimToSize(0)
        assertEquals(0, map.size)
    }

    @Test
    fun capacityMustBePositive() {
        assertFailsWith<IllegalArgumentException> { LruMap<Int, String>(capacity = 0) }
    }
}
