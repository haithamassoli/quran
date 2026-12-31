package com.haithamassoli.aywabayan.data.listening

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

/**
 * A recording of [length] bytes on its way to the device, which a player may read as far as it has come. It is in
 * memory, not in a file: a part of an ayah can then never be taken for the ayah, whatever ends the app meanwhile. The
 * longest one has 4 MB.
 *
 * Only who fetches it calls [put] and [fail], one call at a time. Anyone may read, from any thread, up to what [arrival] says.
 */
class ArrivingAudio(
    val length: Int,
) {
    /** How many bytes are here, from the first on. [failed]: no more will come. */
    data class Arrival(
        val bytes: Int,
        val failed: Boolean = false,
    )

    private val content = ByteArray(length)
    private val mutable = MutableStateFlow(Arrival(0))
    val arrival: StateFlow<Arrival> = mutable.asStateFlow()

    val whole: Boolean get() = arrival.value.bytes == length

    /** Set by who plays it, once the voice began: a lost connection is then waited for longer than in silence. */
    @Volatile
    var isHeard = false

    /** The bytes from [start] until [end], which must have arrived. */
    fun read(
        start: Int,
        end: Int,
    ): ByteArray {
        require(end <= arrival.value.bytes) { "Not here yet: $end" }
        return content.copyOfRange(start, end)
    }

    /**
     * Takes [count] bytes of [piece], which belong at [position]. False when they are not those of this recording:
     * a host that begins again must send what a player may have read already.
     */
    fun put(
        position: Int,
        piece: ByteArray,
        count: Int,
    ): Boolean {
        val here = arrival.value.bytes
        val known = minOf(count, here - position)
        val belongs =
            position <= here && position + count <= length &&
                (0 until known).all { content[position + it] == piece[it] }
        if (belongs && count > known) {
            piece.copyInto(content, here, known, count)
            // Published last: a reader looks no further than this.
            mutable.value = Arrival(position + count)
        }
        return belongs
    }

    fun fail() {
        mutable.value = arrival.value.copy(failed = true)
    }

    internal fun content(): ByteArray {
        check(whole)
        return content
    }
}
