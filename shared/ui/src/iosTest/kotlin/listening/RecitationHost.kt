package com.haithamassoli.aywabayan.ui.listening

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.plus
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.posix.AF_INET
import platform.posix.INADDR_LOOPBACK
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_NOSIGPIPE
import platform.posix.accept
import platform.posix.bind
import platform.posix.close
import platform.posix.getsockname
import platform.posix.int32_tVar
import platform.posix.listen
import platform.posix.recv
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import platform.posix.usleep
import kotlin.concurrent.AtomicReference
import kotlin.concurrent.Volatile

/** Frames of an MP3 without a sound: 128 kbps, 44,100 samples a second, one channel. */
internal fun silence(seconds: Int): ByteArray {
    val frame = byteArrayOf(0xff.toByte(), 0xfb.toByte(), 0x90.toByte(), 0xc4.toByte()).copyOf(FRAME)
    return ByteArray(FRAME * FRAMES_A_SECOND * seconds) { frame[it % FRAME] }
}

private const val FRAME = 417
private const val FRAMES_A_SECOND = 38

/** Serves [files] as `/<name>.mp3` on this device, each answer after [delay], one request a connection. */
@OptIn(ExperimentalForeignApi::class)
internal class RecitationHost(
    private val files: Map<String, ByteArray>,
) {
    /** Milliseconds, as of a slow connection. */
    @Volatile var delay = 600

    /** Bytes a second of the file [paced], or of every file. */
    @Volatile var pace = 1_000_000

    @Volatile var paced: String? = null

    /** The file whose requests are cut. */
    @Volatile var refused: String? = null

    /** The file whose requests stay without an answer, those already made for good. */
    @Volatile var hanging: String? = null

    /** The byte of a file from which on nothing is sent for now. */
    @Volatile var holdBackAt = Int.MAX_VALUE

    private class Request(
        val name: String,
        val start: Int,
        val end: Int,
        private val size: Int,
    ) {
        @Volatile var sent = 0

        fun head(): String =
            listOf(
                "HTTP/1.1 206 Partial Content",
                "Content-Range: bytes $start-${end - 1}/$size",
                "Content-Type: audio/mpeg",
                "Accept-Ranges: bytes",
                """ETag: "$name"""",
                "Content-Length: ${end - start}",
                "Connection: close",
            ).joinToString("\r\n", postfix = "\r\n\r\n")
    }

    private val requests = AtomicReference(emptyList<Request>())
    private val listener = socket(AF_INET, SOCK_STREAM, 0)
    val port: Int

    init {
        port =
            memScoped {
                val address = alloc<sockaddr_in>()
                address.sin_family = AF_INET.convert()
                address.sin_addr.s_addr = swapped(INADDR_LOOPBACK.convert())
                check(bind(listener, address.ptr.reinterpret(), sizeOf<sockaddr_in>().convert()) == 0)
                check(listen(listener, BACKLOG) == 0)
                val size = alloc<socklen_tVar>().apply { value = sizeOf<sockaddr_in>().convert() }
                getsockname(listener, address.ptr.reinterpret(), size.ptr)
                val port = address.sin_port.toInt()
                (port and 0xff shl 8) or (port shr 8)
            }
        inBackground {
            while (true) {
                val connection = accept(listener, null, null)
                if (connection < 0) break
                inBackground {
                    answer(connection)
                    close(connection)
                }
            }
        }
    }

    fun close() = close(listener)

    fun size(name: String) = files.getValue(name).size

    /** The first byte of each request for [name]. */
    fun asked(name: String): List<Int> = requests.value.filter { it.name == name }.map { it.start }

    fun sent(name: String): Int = requests.value.filter { it.name == name }.sumOf { it.sent }

    private fun inBackground(work: () -> Unit) = dispatch_async(dispatch_get_global_queue(0, 0u), work)

    private fun answer(connection: Int) {
        memScoped {
            val on = alloc<int32_tVar>().apply { value = 1 }
            setsockopt(connection, SOL_SOCKET, SO_NOSIGPIPE, on.ptr, sizeOf<int32_tVar>().convert())
        }
        val request = request(read(connection)) ?: return
        while (true) {
            val before = requests.value
            if (requests.compareAndSet(before, before + request)) break
        }
        if (request.name == hanging) {
            usleep(HANGING_MICROS)
        } else {
            usleep((delay * 1000).convert())
            val head = request.head().encodeToByteArray()
            if (send(connection, head, 0, head.size)) sendFile(connection, request)
        }
    }

    /** What [text] asks for, or null when it is not to be had. */
    private fun request(text: String): Request? {
        val name = text.substringAfter("GET /").substringBefore(".mp3")
        val size = files[name]?.size
        val range = Regex("""bytes=(\d+)-(\d*)""").find(text)
        if (size == null || range == null || name == refused) return null
        val (start, last) = range.destructured
        return Request(name, start.toInt(), last.toIntOrNull()?.let { minOf(it + 1, size) } ?: size, size)
    }

    private fun sendFile(
        connection: Int,
        request: Request,
    ) {
        val name = request.name
        var at = request.start
        var open = true
        while (open && at < request.end && name != refused) {
            val speed = if (paced == null || paced == name) pace else DEFAULT_PACE
            val piece = minOf(speed / PIECES_A_SECOND, request.end - at, (holdBackAt - at).coerceAtLeast(0))
            open = piece == 0 || send(connection, files.getValue(name), at, piece)
            if (open) {
                at += piece
                request.sent += piece
                usleep((1_000_000 / PIECES_A_SECOND).convert())
            }
        }
    }

    private fun read(connection: Int): String =
        memScoped {
            val buffer = allocArray<ByteVar>(REQUEST_BYTES)
            var size = 0
            do {
                val read = recv(connection, buffer + size, (REQUEST_BYTES - 1 - size).convert(), 0).toInt()
                size += read.coerceAtLeast(0)
                buffer[size] = 0
            } while (read > 0 && size < REQUEST_BYTES - 1 && "\r\n\r\n" !in buffer.toKString())
            buffer.toKString()
        }

    private fun send(
        connection: Int,
        bytes: ByteArray,
        from: Int,
        count: Int,
    ): Boolean {
        var at = from
        while (at < from + count) {
            val sent = bytes.usePinned { send(connection, it.addressOf(at), (from + count - at).convert(), 0) }
            if (sent <= 0) return false
            at += sent.toInt()
        }
        return true
    }

    private fun swapped(value: UInt): UInt =
        (value shl 24) or (value and 0xff00u shl 8) or (value shr 8 and 0xff00u) or (value shr 24)

    private companion object {
        const val BACKLOG = 16
        const val DEFAULT_PACE = 1_000_000
        const val PIECES_A_SECOND = 50
        const val HANGING_MICROS = 60_000_000u
        const val REQUEST_BYTES = 8192
    }
}
