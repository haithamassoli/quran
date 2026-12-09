package io.github.haithamassoli44.quran.ui.pack

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class LruMapTest {
    @Test
    fun evictsTheLeastRecentlyUsedEntry() {
        val map = LruMap<Int, String>(capacity = 2)
        map.put(1, "a")
        map.put(2, "b")
        assertEquals("a", map[1])
        map.put(3, "c")

        assertTrue(1 in map)
        assertFalse(2 in map)
        assertTrue(3 in map)
        assertEquals(2, map.size)
    }

    @Test
    fun getOrPutCreatesOnlyOnAMiss() {
        val map = LruMap<Int, String>(capacity = 2)
        var created = 0
        repeat(3) { map.getOrPut(1) { "a".also { created++ } } }
        assertEquals(1, created)
    }

    @Test
    fun removeLeavesANewerValueAlone() {
        val map = LruMap<Int, String>(capacity = 2)
        map.put(1, "old")
        map.put(1, "new")
        map.remove(1, "old")
        assertEquals("new", map[1])
        map.remove(1, "new")
        assertNull(map[1])
    }
}
