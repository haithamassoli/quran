package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.AyahKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Ayahs that share the same pages, in the order the dump lists them. */
internal class DumpEntry(
    val content: List<DumpPage>,
) {
    val ayahs = mutableListOf<AyahKey>()
}

@Serializable
internal class DumpPage(
    val text: String = "",
    private val part: JsonPrimitive? = null,
    private val page: JsonPrimitive? = null,
) {
    /** Null for the pieces taken from another edition, which have no page numbers. */
    val number: BookPage?
        get() {
            val part = part?.contentOrNull?.toIntOrNull() ?: return null
            return page?.contentOrNull?.toIntOrNull()?.let { BookPage(part, it) }
        }
}

@Serializable
private class DumpAyah(
    val surah: Int,
    val ayah: Int,
    @SerialName("content") val content: List<DumpPage> = emptyList(),
)

/** The file is not a dump this reader understands. The message never holds text of the book. */
class InvalidDumpException(
    message: String,
) : Exception(message)

/**
 * Reads a dump piece by piece as it is unpacked.
 *
 * A whole-document parser is not an option: ayahs that share a passage repeat it in full, which makes
 * البحر المحيط 930 MB of JSON for 36 MB of text. So the bytes are only scanned for the end of each ayah's object,
 * and an object whose content is byte for byte that of the ayah before it is not parsed at all.
 */
internal class DumpReader(
    private val onEntry: (DumpEntry) -> Unit,
) {
    private var item = Bytes()
    private var previous = Bytes()
    private var previousContent = 0
    private var entry: DumpEntry? = null

    private var depth = 0
    private var inString = false
    private var escaped = false

    // Position inside ARRAY while the `"ayahs":[` that opens the list is still being looked for.
    private var matched = 0
    private var inList = false
    private var finished = false

    fun feed(
        bytes: ByteArray,
        count: Int,
    ) {
        var i = 0
        if (!inList) {
            while (i < count && !inList) findList(bytes[i++])
        }
        while (i < count && !finished) i = readItems(bytes, i, count)
    }

    fun finish() {
        if (!finished) throw InvalidDumpException("The dump ends early")
        entry?.let(onEntry)
        entry = null
    }

    private fun findList(byte: Byte) {
        // The list is a member of the outermost object. The same characters inside a string cannot match,
        // because their quotes would be escaped there.
        matched =
            when (byte) {
                ARRAY[matched] -> matched + 1
                ARRAY[0] -> 1
                else -> 0
            }
        inList = matched == ARRAY.size
        if (inList) matched = 0
    }

    /** Scans up to the end of one object, or of [bytes]; returns where to go on. */
    private fun readItems(
        bytes: ByteArray,
        start: Int,
        count: Int,
    ): Int {
        val from = if (depth == 0) findItem(bytes, start, count) else start
        if (from == count) return count
        var i = from
        do scan(bytes[i++]) while (i < count && depth > 0)
        item.append(bytes, from, i)
        if (depth == 0) endItem()
        return i
    }

    private fun findItem(
        bytes: ByteArray,
        start: Int,
        count: Int,
    ): Int {
        var i = start
        while (i < count && bytes[i] != OPEN && bytes[i] != END_OF_LIST) i++
        finished = i < count && bytes[i] == END_OF_LIST
        return if (finished) count else i
    }

    private fun scan(byte: Byte) {
        when {
            escaped -> escaped = false
            inString && byte == BACKSLASH -> escaped = true
            byte == QUOTE -> inString = !inString
            inString -> Unit
            byte == OPEN -> depth++
            byte == CLOSE -> depth--
        }
    }

    private fun endItem() {
        val content = item.indexOf(CONTENT)
        if (content < 0) throw InvalidDumpException("An ayah without content")
        val current = entry
        val key: AyahKey
        if (current != null && item.sameTail(content, previous, previousContent)) {
            // Only the numbers are read: closing the object where its content starts leaves valid JSON.
            key = decode(item.text(content).trimEnd().removeSuffix(",") + "}").key()
            current.ayahs += key
        } else {
            val ayah = decode(item.text(item.size))
            key = ayah.key()
            current?.let(onEntry)
            entry = DumpEntry(ayah.content).also { it.ayahs += key }
        }
        val free = previous
        previous = item
        previousContent = content
        item = free
        item.clear()
    }

    private fun decode(text: String): DumpAyah =
        try {
            json.decodeFromString<DumpAyah>(text)
        } catch (_: SerializationException) {
            // Its message quotes the text, which must not reach a log.
            throw InvalidDumpException("An ayah that is not valid JSON")
        }

    private fun DumpAyah.key(): AyahKey =
        AyahKey.of(surah, ayah) ?: throw InvalidDumpException("No such ayah: $surah:$ayah")

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val ARRAY = "\"ayahs\":[".encodeToByteArray()
        val CONTENT = "\"content\":".encodeToByteArray()
        const val QUOTE = '"'.code.toByte()
        const val BACKSLASH = '\\'.code.toByte()
        const val OPEN = '{'.code.toByte()
        const val CLOSE = '}'.code.toByte()
        const val END_OF_LIST = ']'.code.toByte()
    }
}

/** A byte buffer that is filled again and again without being allocated again. */
private class Bytes {
    private var data = ByteArray(INITIAL_SIZE)
    var size = 0
        private set

    fun clear() {
        size = 0
    }

    fun append(
        from: ByteArray,
        start: Int,
        end: Int,
    ) {
        val needed = size + end - start
        if (needed > data.size) data = data.copyOf(maxOf(needed, data.size * 2))
        from.copyInto(data, size, start, end)
        size = needed
    }

    fun text(end: Int): String = data.decodeToString(0, end)

    fun indexOf(needle: ByteArray): Int =
        (0..size - needle.size).firstOrNull { at -> needle.indices.all { data[at + it] == needle[it] } } ?: -1

    /** Whether everything from [start] on equals everything of [other] from [otherStart] on. */
    fun sameTail(
        start: Int,
        other: Bytes,
        otherStart: Int,
    ): Boolean {
        val length = size - start
        if (length != other.size - otherStart) return false
        // From the end: passages that differ usually do so in length, and otherwise in their last page.
        var i = length - 1
        while (i >= 0 && data[start + i] == other.data[otherStart + i]) i--
        return i < 0
    }

    private companion object {
        const val INITIAL_SIZE = 1 shl 16
    }
}
