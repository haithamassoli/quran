package io.github.haithamassoli44.quran.ui.pack

/**
 * A small least-recently-used map. Not thread-safe: callers guard it with their own lock.
 *
 * The pack caches need a bound that is counted in entries (a page of line masks is one entry), which is
 * simpler and more predictable than weighing bitmaps by bytes.
 */
internal class LruMap<K, V>(
    private val capacity: Int,
) {
    init {
        require(capacity > 0) { "capacity must be positive: $capacity" }
    }

    // Insertion order is access order: every hit moves the key to the end, so the first key is the eldest.
    private val entries = LinkedHashMap<K, V>()

    val size: Int get() = entries.size

    operator fun get(key: K): V? {
        val value = entries.remove(key) ?: return null
        entries[key] = value
        return value
    }

    fun getOrPut(
        key: K,
        create: () -> V,
    ): V = get(key) ?: create().also { put(key, it) }

    fun put(
        key: K,
        value: V,
    ) {
        entries.remove(key)
        entries[key] = value
        while (entries.size > capacity) entries.remove(entries.keys.first())
    }

    /** Removes [key] only while it still maps to [value], so a newer entry for the same key survives. */
    fun remove(
        key: K,
        value: V,
    ) {
        if (entries[key] == value) entries.remove(key)
    }

    operator fun contains(key: K): Boolean = key in entries
}
