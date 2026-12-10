package com.haithamassoli.aywabayan.core.util

/**
 * A small least-recently-used map of at most [capacity] entries. Not thread-safe: callers guard it with a lock
 * they already hold.
 *
 * The app's caches (decoded pages, line masks) are bounded in entries rather than bytes, which is simpler and
 * more predictable than weighing bitmaps or rows.
 */
class LruMap<K, V : Any>(
    private val capacity: Int,
) {
    init {
        require(capacity > 0) { "capacity must be positive: $capacity" }
    }

    // LinkedHashMap iterates in insertion order; re-inserting on access turns that into recency order, so the
    // first key is the least recently used one.
    private val entries = LinkedHashMap<K, V>()

    val size: Int get() = entries.size

    /** The value of [key], which becomes the most recently used entry; `null` when absent. */
    operator fun get(key: K): V? = entries.remove(key)?.also { entries[key] = it }

    /** Stores [value] as the most recently used entry, evicting the least recently used one when full. */
    operator fun set(
        key: K,
        value: V,
    ) {
        entries.remove(key)
        entries[key] = value
        while (entries.size > capacity) entries.remove(entries.keys.first())
    }

    /** The value of [key], or the result of [create] after storing it. */
    inline fun getOrPut(
        key: K,
        create: () -> V,
    ): V = get(key) ?: create().also { set(key, it) }

    /** Removes [key] only while it still maps to [value], so a newer entry for the same key survives. */
    fun remove(
        key: K,
        value: V,
    ) {
        if (entries[key] == value) entries.remove(key)
    }

    operator fun contains(key: K): Boolean = key in entries

    /** Evicts the least recently used entries until at most [size] are left, e.g. when memory runs low. */
    fun trimToSize(size: Int) {
        require(size >= 0) { "size must not be negative: $size" }
        while (entries.size > size) entries.remove(entries.keys.first())
    }
}
