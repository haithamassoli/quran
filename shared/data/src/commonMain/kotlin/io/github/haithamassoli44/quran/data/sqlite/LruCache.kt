package io.github.haithamassoli44.quran.data.sqlite

/**
 * A least-recently-used cache of at most [capacity] entries. Not thread-safe: callers guard it with the lock
 * they already hold (e.g. [ReadOnlyDatabase.read]).
 */
internal class LruCache<K, V : Any>(
    private val capacity: Int,
) {
    init {
        require(capacity > 0) { "capacity must be positive: $capacity" }
    }

    // LinkedHashMap iterates in insertion order; re-inserting on access turns that into recency order.
    private val entries = LinkedHashMap<K, V>()

    /** The value of [key], which becomes the most recently used entry; `null` when absent. */
    operator fun get(key: K): V? = entries.remove(key)?.also { entries[key] = it }

    /** Stores [value] as the most recently used entry, evicting the least recently used one when full. */
    operator fun set(
        key: K,
        value: V,
    ) {
        entries.remove(key)
        entries[key] = value
        if (entries.size > capacity) entries.remove(entries.keys.first())
    }

    /** The cached value of [key], or the result of [load] after storing it. */
    inline fun getOrPut(
        key: K,
        load: () -> V,
    ): V = get(key) ?: load().also { set(key, it) }
}
