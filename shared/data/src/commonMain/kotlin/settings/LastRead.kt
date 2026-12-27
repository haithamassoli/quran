package com.haithamassoli.aywabayan.data.settings

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Reads a stored text once for all who ask for it. The screens, the reminders and the widgets follow one record side by
 * side, and every change of it wakes them all: what was read last is kept with its text.
 *
 * They do not share a flow instead, as with `shareIn`: an error of the store would end the one collection rather than
 * reach each of them, and what is asked for right after an edit could be the record before it.
 */
internal class LastRead<T : Any>(
    /** `null` for a text this version cannot read. */
    private val decode: (String) -> T?,
) {
    private val reading = Mutex()
    private var text: String? = null
    private var record: T? = null

    /** What [text] holds. Those who ask while it is being read wait for that. */
    suspend fun read(text: String): T? =
        reading.withLock {
            if (text != this.text) {
                record = decode(text)
                this.text = text
            }
            record
        }

    /** What [text] holds if that was read already, without waiting; `null` otherwise. */
    fun known(text: String): T? {
        if (!reading.tryLock()) return null
        return try {
            record.takeIf { text == this.text }
        } finally {
            reading.unlock()
        }
    }

    /** [text] was made of [record], and need not be read to know. */
    suspend fun keep(
        text: String,
        record: T,
    ) = reading.withLock {
        this.text = text
        this.record = record
    }
}
