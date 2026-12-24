// The numbers below are the widths and masks of bytes, which names would only hide.
@file:Suppress("MagicNumber")

package com.haithamassoli.aywabayan.core.tafsirsearch

// The numbers of an index file as bytes, little endian: fixed ones, and «varints» of seven bits a byte for the lists,
// where nearly every number is small.

/** Bytes that grow as they are written. */
internal open class ByteSink(
    capacity: Int,
) {
    private var bytes = ByteArray(maxOf(capacity, 1))
    var size = 0
        private set

    fun byte(value: Int) {
        // By half: the lists of a book are hundreds of thousands, and what they grow by is mostly left empty.
        if (size == bytes.size) bytes = bytes.copyOf(size + size / 2 + 1)
        bytes[size++] = value.toByte()
    }

    fun short(value: Int) {
        byte(value)
        byte(value shr 8)
    }

    fun int(value: Int) {
        short(value)
        short(value shr 16)
    }

    fun varint(value: Int) {
        var rest = value
        while (rest >= 0x80) {
            byte(rest and 0x7F or 0x80)
            rest = rest shr 7
        }
        byte(rest)
    }

    fun bytes(other: ByteSink) {
        if (size + other.size > bytes.size) bytes = bytes.copyOf(maxOf(size * 2, size + other.size))
        other.bytes.copyInto(bytes, size, 0, other.size)
        size += other.size
    }

    fun writeTo(write: (bytes: ByteArray, count: Int) -> Unit) = write(bytes, size)

    /** The bytes written, without a copy when they fill the capacity asked for; nothing is written after it. */
    fun toByteArray(): ByteArray = if (size == bytes.size) bytes else bytes.copyOf(size)
}

/** Reads the numbers [ByteSink] wrote, one after the other from [position]. */
internal class ByteReader(
    private val bytes: ByteArray,
    var position: Int = 0,
) {
    fun int(): Int = bytes.intAt(position).also { position += Int.SIZE_BYTES }

    fun varint(): Int {
        var value = 0
        var shift = 0
        while (true) {
            val byte = bytes[position++].toInt()
            value = value or ((byte and 0x7F) shl shift)
            if (byte >= 0) return value
            shift += 7
        }
    }
}

internal fun ByteArray.shortAt(at: Int): Int = (this[at].toInt() and 0xFF) or ((this[at + 1].toInt() and 0xFF) shl 8)

internal fun ByteArray.intAt(at: Int): Int = shortAt(at) or (shortAt(at + 2) shl 16)
