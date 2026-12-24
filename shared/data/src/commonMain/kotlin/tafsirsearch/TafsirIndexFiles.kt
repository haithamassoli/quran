package com.haithamassoli.aywabayan.data.tafsirsearch

import com.haithamassoli.aywabayan.core.tafsirsearch.IndexBytes
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirIndex
import com.haithamassoli.aywabayan.core.tafsirsearch.TafsirIndexException
import okio.BufferedSink
import okio.FileHandle
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath

/**
 * The indexes on disk, one file per book: `<book>@<version of its text>.idx`. The version is in the name, so an index is
 * the right one or it is not there, and no list of them has to be kept in step with the files.
 *
 * Every index can be built again from its book, so whatever is wrong with a file is answered by deleting it.
 */
internal class TafsirIndexFiles(
    private val directory: suspend () -> String,
    private val files: FileSystem = FileSystem.SYSTEM,
) {
    /** An index and the file it reads; [close] it before the file goes. */
    class OpenIndex(
        val index: TafsirIndex,
        private val handle: FileHandle,
    ) {
        fun close() = withoutFileErrors { handle.close() }
    }

    /** The index of [book] at [version], or `null` when there is none that can be read. */
    suspend fun open(
        book: String,
        version: String,
    ): OpenIndex? {
        val path = pathOf(book, version)
        if (!files.exists(path)) return null
        val handle = files.openReadOnly(path)
        var index: TafsirIndex? = null
        try {
            index = TafsirIndex(FileIndexBytes(handle))
        } catch (_: TafsirIndexException) {
            files.delete(path)
        } finally {
            if (index == null) withoutFileErrors { handle.close() }
        }
        return index?.let { OpenIndex(it, handle) }
    }

    /** Keeps what [content] writes as the index of [book] at [version], in place of any other: a reader finds all of it or none. */
    suspend fun write(
        book: String,
        version: String,
        content: BufferedSink.() -> Unit,
    ) {
        files.createDirectories(directory().toPath())
        delete(book)
        val path = pathOf(book, version)
        val partial = "$path$PARTIAL".toPath()
        try {
            files.write(partial, writerAction = content)
            files.atomicMove(partial, path)
        } catch (e: IOException) {
            // Half an index would hold on to the space that was missing.
            files.delete(partial, mustExist = false)
            throw e
        }
    }

    /** Deletes the index of [book], whatever its version. */
    suspend fun delete(book: String) = deleteWhere { it == book }

    /** Deletes the indexes of all books but [books]. */
    suspend fun keepOnly(books: Set<String>) = deleteWhere { it !in books }

    private suspend fun deleteWhere(matches: (book: String) -> Boolean) {
        files.listOrNull(directory().toPath())?.forEach {
            if (matches(it.name.substringBefore(VERSION_MARK))) files.delete(it, mustExist = false)
        }
    }

    private suspend fun pathOf(
        book: String,
        version: String,
    ): Path = directory().toPath() / "$book$VERSION_MARK$version.idx"

    private class FileIndexBytes(
        private val handle: FileHandle,
    ) : IndexBytes {
        override val size: Int = handle.size().toInt()

        override fun read(
            offset: Int,
            count: Int,
        ): ByteArray {
            val bytes = ByteArray(count)
            var done = 0
            while (done < count) {
                val read = handle.read(offset.toLong() + done, bytes, done, count - done)
                if (read == -1) throw TafsirIndexException("The file ends at ${offset + done}")
                done += read
            }
            return bytes
        }
    }

    private companion object {
        /** No slug has one. */
        const val VERSION_MARK = '@'
        const val PARTIAL = ".tmp"
    }
}

/** What the index of the topics is filed under: no slug starts so. */
internal const val TAFSIR_TOPICS = "_topics"

/** For the files that may fail without harm: a leftover index costs its space until the next start. */
internal inline fun withoutFileErrors(action: () -> Unit) {
    try {
        action()
    } catch (_: IOException) {
        return
    }
}
