package com.haithamassoli.aywabayan.data.sqlite

import androidx.sqlite.SQLITE_DATA_BLOB
import androidx.sqlite.SQLITE_DATA_NULL
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import okio.Buffer
import okio.Inflater
import okio.buffer
import okio.inflate
import okio.use

// The phone pack deflates the long texts of quran-study.db one by one (`pack_texts` in tools/quran-data/mobile_pack.py):
// a packed text is a BLOB where a plain one is TEXT. So every value says itself how it is to be read, and a pack that was
// never packed, as the tests and the web have it, reads the same.

/**
 * What a packed text of this database may repeat, as the first block of a deflate stream that each text continues; `null`
 * in a database without packed texts.
 */
internal fun SQLiteConnection.textDictionary(): ByteArray? =
    queryFirst("SELECT value FROM meta WHERE key = 'text_dictionary'") { getBlob(0) }

/** Column [index], a text that may be packed with [dictionary], or `null` for SQL `NULL`. */
internal fun SQLiteStatement.getLongTextOrNull(
    index: Int,
    dictionary: ByteArray?,
): String? =
    when (getColumnType(index)) {
        SQLITE_DATA_NULL -> {
            null
        }

        SQLITE_DATA_BLOB -> {
            unpackText(
                getBlob(index),
                checkNotNull(dictionary) { "A packed text without a dictionary" },
            )
        }

        else -> {
            getText(index)
        }
    }

/**
 * The text of [packed]. Inflating the dictionary along with it, instead of handing it to zlib, needs no code for each
 * platform; it is stored uncompressed, so that this is a copy of 32 KB.
 */
internal fun unpackText(
    packed: ByteArray,
    dictionary: ByteArray,
): String =
    // `true`: a bare deflate stream, without the header of zlib. The argument has no name on the JVM.
    Buffer().write(dictionary).write(packed).inflate(Inflater(true)).buffer().use { source ->
        source.skip((dictionary.size - STORED_BLOCK_HEADER).toLong())
        source.readUtf8()
    }

/** The bytes of a stored deflate block before its content: the kind of block, its length, and the length inverted. */
private const val STORED_BLOCK_HEADER = 5
