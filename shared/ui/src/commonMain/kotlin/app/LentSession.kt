package com.haithamassoli.aywabayan.ui.app

/**
 * Remembers with [save] whether a session, the memorization or the listening screen, is open, for the next launch to
 * open it again. Not one a link opened ([lend]): who shared the link does not choose how the reader's app opens.
 */
internal class LentSession(
    private val save: (open: Boolean) -> Unit,
) {
    private var lent = false

    /** The session is about to open for a link; it is the reader's own again once it has closed. */
    fun lend() {
        lent = true
    }

    fun onChange(open: Boolean) {
        if (open && lent) return
        lent = false
        save(open)
    }
}
