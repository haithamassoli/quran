package com.haithamassoli.aywabayan.ui.pack

/**
 * The parts of a palette PNG, found but not decoded: its size, its [depth] in bits a pixel (8 or 4), the alpha of
 * each of the 256 entries, and where its compressed pixels lie in [png].
 *
 * The pack's line images are palette PNGs of black ink: a pixel names an entry, of which only the alpha matters to a
 * mask ([decodeLineMask]). The platforms' decoders turn such an image into 32-bit colour first, 1.3 MB a line, for its
 * alpha to be taken out again. From these parts a mask is the inflated pixels and one table lookup.
 *
 * It takes only what the pack's lines are. For anything else, and for an image whose chunks are cut short, out of
 * order or of an impossible size, [of] gives `null`, and the caller decodes the image with the platform. So must it
 * when a row turns out to have a filter (its first byte is not 0: encoders choose none for a palette) or the pixels
 * are not [size] bytes. The chunks' own checksums are not looked at: the pack is part of the signed app, and the
 * pixels carry another one, which inflating them checks.
 */
internal class PaletteImage private constructor(
    val png: ByteArray,
    val width: Int,
    val height: Int,
    val depth: Int,
    chunks: PaletteChunks,
) {
    val alphas: ByteArray = chunks.alphas
    val data: List<IntRange> = chunks.data

    /** The bytes of a row once inflated: one that names its filter, then the pixels, the first in the high bits. */
    val stride = 1 + (width * depth + 7) / 8

    /** The bytes of all rows once inflated. */
    val size = stride * height

    companion object {
        fun of(png: ByteArray): PaletteImage? {
            val known = png.size >= HEADER_END && png.has(START, at = 0) && png.has(PALETTE_KIND, at = KIND)
            if (!known) return null
            val width = png.int(WIDTH)
            val height = png.int(HEIGHT)
            val depth = png[DEPTH].toInt()
            val chunks =
                if ((depth == EIGHT_BITS || depth == FOUR_BITS) && fits(width, height)) {
                    PaletteChunks.of(png, mostEntries = 1 shl depth)
                } else {
                    null
                }
            return chunks?.let { PaletteImage(png, width, height, depth, it) }
        }

        private fun fits(
            width: Int,
            height: Int,
        ) = width in 1..MAX_PIXELS && height in 1..MAX_PIXELS / width
    }
}

/** What the chunks after the header say. A PNG has them in one order: the palette, its alphas, the pixels. */
private class PaletteChunks(
    private val mostEntries: Int,
) {
    /** Opaque, for an entry the tRNS chunk does not name. */
    val alphas = ByteArray(PALETTE_SIZE) { BYTE.toByte() }
    val data = mutableListOf<IntRange>()
    private var entries = 0
    private var hasAlphas = false
    private var complete = false

    /**
     * Takes the chunk that begins at [at] in [png]; returns where the next one does, `null` after the last and after
     * one that cannot be right.
     */
    private fun take(
        png: ByteArray,
        at: Int,
    ): Int? {
        val length = png.int(at)
        val start = at + CHUNK_START
        val goesOn =
            length in 0..png.size - start - CRC &&
                when (png.int(at + CHUNK_NAME)) {
                    PLTE -> {
                        takePalette(length)
                    }

                    TRNS -> {
                        takeAlphas(png, start, length)
                    }

                    IDAT -> {
                        entries > 0 && data.add(start until start + length)
                    }

                    IEND -> {
                        complete = length == 0 && data.isNotEmpty()
                        false
                    }

                    else -> {
                        true
                    }
                }
        return if (goesOn) start + length + CRC else null
    }

    private fun takePalette(length: Int): Boolean {
        if (entries > 0 || length % COLOUR != 0) return false
        entries = length / COLOUR
        return entries in 1..mostEntries
    }

    private fun takeAlphas(
        png: ByteArray,
        start: Int,
        length: Int,
    ): Boolean {
        val expected = entries > 0 && !hasAlphas && data.isEmpty()
        if (!expected || length > entries) return false
        hasAlphas = true
        png.copyInto(alphas, 0, start, start + length)
        return true
    }

    companion object {
        /** Reads the chunks up to the last, IEND; `null` when one is missing or cannot be right. */
        fun of(
            png: ByteArray,
            mostEntries: Int,
        ): PaletteChunks? {
            val chunks = PaletteChunks(mostEntries)
            var at: Int? = HEADER_END
            while (at != null && at + CHUNK_START <= png.size) at = chunks.take(png, at)
            return chunks.takeIf { it.complete }
        }
    }
}

private fun ByteArray.has(
    bytes: ByteArray,
    at: Int,
): Boolean = bytes.indices.all { this[at + it] == bytes[it] }

private fun ByteArray.int(at: Int): Int =
    (0 until Int.SIZE_BYTES).fold(0) { value, byte -> (value shl Byte.SIZE_BITS) or (this[at + byte].toInt() and BYTE) }

/** The signature of every PNG, then the length and the name of the chunk that comes first: 13 bytes of IHDR. */
private val START = "89504e470d0a1a0a0000000d49484452".hexToByteArray()

// Where the header has its fields, and its end after a checksum.
private const val WIDTH = 16
private const val HEIGHT = 20
private const val DEPTH = 24
private const val KIND = 25
private const val HEADER_END = 33

/** The colour type of a palette, then the compression, the filter method and the interlacing, all 0 in the pack. */
private val PALETTE_KIND = byteArrayOf(3, 0, 0, 0)

private const val PLTE = 0x504C5445
private const val TRNS = 0x74524E53
private const val IDAT = 0x49444154
private const val IEND = 0x49454E44

/** A chunk is its length, its name, its data and a checksum. */
private const val CHUNK_NAME = 4
private const val CHUNK_START = 8
private const val CRC = 4

private const val EIGHT_BITS = 8
internal const val FOUR_BITS = 4
private const val PALETTE_SIZE = 256

/** An entry of the palette: red, green and blue. */
private const val COLOUR = 3
private const val BYTE = 0xFF

/** Three times a line of the pack (1440×232): the memory for a mask is taken before its pixels prove to be there. */
private const val MAX_PIXELS = 1 shl 20
