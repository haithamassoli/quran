package com.haithamassoli.aywabayan.ui.pack

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.MemScope
import kotlinx.cinterop.Pinned
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.UnsafeNumber
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.plus
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.Pixmap
import platform.Accelerate.kvImageDoNotTile
import platform.Accelerate.kvImageNoError
import platform.Accelerate.vImageConvert_Indexed4toPlanar8
import platform.Accelerate.vImageTableLookUp_Planar8
import platform.Accelerate.vImage_Buffer
import platform.zlib.ZLIB_VERSION
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit_
import platform.zlib.z_stream

/**
 * Writes the alphas of [image] into these pixels, of the same size; `false` when the image turns out not to be what
 * [PaletteImage] reads.
 *
 * It inflates [ROWS_AT_ONCE] rows at a time and looks them up from there: inflated whole, the lines of a page are
 * 5 MB of arrays, which the Kotlin/Native collector leaves in the app's footprint for long. vImage does the lookup,
 * many bytes at once: the same loop in Kotlin took over half the time of a decode.
 */
@OptIn(ExperimentalForeignApi::class, UnsafeNumber::class)
internal fun Pixmap.writeAlphas(image: PaletteImage): Boolean =
    memScoped {
        val stream = alloc<z_stream>()
        if (inflateInit_(stream.ptr, ZLIB_VERSION, sizeOf<z_stream>().toInt()) != Z_OK) return false
        try {
            image.png.usePinned { png ->
                val pixels = InflatedPixels(stream, png, image.data)
                val rows = allocArray<ByteVar>(ROWS_AT_ONCE * image.stride)
                for (top in 0 until image.height step ROWS_AT_ONCE) {
                    val count = minOf(ROWS_AT_ONCE, image.height - top)
                    if (pixels.read(rows, count * image.stride) != count * image.stride) return false
                    // The first byte of a row names its filter.
                    if ((0 until count).any { rows[it * image.stride] != 0.toByte() }) return false
                    if (!lookUp(image, rows, count, this@writeAlphas, top)) return false
                }
                pixels.read(rows, 1) == 0 && pixels.finished
            }
        } finally {
            inflateEnd(stream.ptr)
        }
    }

/** Writes the alphas of [count] inflated [rows] of [image] into [pixels], from the row [top] on. */
@OptIn(ExperimentalForeignApi::class, UnsafeNumber::class)
private fun MemScope.lookUp(
    image: PaletteImage,
    rows: CPointer<ByteVar>,
    count: Int,
    pixels: Pixmap,
    top: Int,
): Boolean {
    val source = alloc<vImage_Buffer>()
    source.data = rows + 1
    source.width = image.width.convert()
    source.height = count.convert()
    source.rowBytes = image.stride.convert()
    val target = alloc<vImage_Buffer>()
    target.data = interpretCPointer<ByteVar>(pixels.addr + top.toLong() * pixels.rowBytes)
    target.width = image.width.convert()
    target.height = count.convert()
    target.rowBytes = pixels.rowBytes.convert()
    return image.alphas.usePinned { alphas ->
        val table = alphas.addressOf(0).reinterpret<UByteVar>()
        // Not tiled over more threads: the lines of a page already decode side by side.
        val flags = kvImageDoNotTile.convert<UInt>()
        val result =
            if (image.depth == FOUR_BITS) {
                vImageConvert_Indexed4toPlanar8(source.ptr, target.ptr, table, flags)
            } else {
                vImageTableLookUp_Planar8(source.ptr, target.ptr, table, flags)
            }
        result == kvImageNoError.toLong()
    }
}

/** The zlib stream made of [parts] of [png], inflated piece by piece. */
@OptIn(ExperimentalForeignApi::class, UnsafeNumber::class)
private class InflatedPixels(
    private val stream: z_stream,
    private val png: Pinned<ByteArray>,
    parts: List<IntRange>,
) {
    private val parts = parts.iterator()
    private var status = Z_OK

    /** Whether the stream has ended, undamaged. */
    val finished get() = status == Z_STREAM_END

    /** Inflates the next [size] bytes into [target]; returns how many there were. */
    fun read(
        target: CPointer<ByteVar>,
        size: Int,
    ): Int {
        stream.next_out = target.reinterpret()
        stream.avail_out = size.toUInt()
        while (status == Z_OK && stream.avail_out > 0u) {
            while (stream.avail_in == 0u && parts.hasNext()) {
                val part = parts.next()
                if (part.isEmpty()) continue
                stream.next_in = png.addressOf(part.first).reinterpret()
                stream.avail_in = (part.last - part.first + 1).toUInt()
            }
            // Without input left it gives what it still holds, then an error, which ends the loop.
            status = inflate(stream.ptr, Z_NO_FLUSH)
        }
        return size - stream.avail_out.toInt()
    }
}

/** 23 KB of a line of 1440 pixels: they stay in the processor's first cache from the one step to the next. */
private const val ROWS_AT_ONCE = 16
