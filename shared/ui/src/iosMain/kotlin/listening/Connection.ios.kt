package com.haithamassoli.aywabayan.ui.listening

import platform.Network.nw_path_get_status
import platform.Network.nw_path_is_constrained
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_monitor_t
import platform.Network.nw_path_status_unsatisfied
import platform.darwin.dispatch_get_main_queue

/** What the system knows of the connection from [watch] on. Main thread only. */
internal interface Connection {
    /** There is none, as in flight mode. A host that does not answer is no sign of it. */
    val isGone: Boolean

    /** There may be one, and it is not in Low Data Mode; false until that is known. */
    val mayBeSpent: Boolean

    /** Asks the system once, however often it is called. */
    fun watch()

    fun close()
}

internal class SystemConnection : Connection {
    override var isGone = false
        private set
    override var mayBeSpent = false
        private set
    private var monitor: nw_path_monitor_t = null

    override fun watch() {
        if (monitor != null) return
        val asked = nw_path_monitor_create()
        monitor = asked
        nw_path_monitor_set_queue(asked, dispatch_get_main_queue())
        nw_path_monitor_set_update_handler(asked) { path ->
            // One that was on its way as the monitor was let go of tells nothing.
            if (monitor === asked) {
                isGone = nw_path_get_status(path) == nw_path_status_unsatisfied
                mayBeSpent = !isGone && !nw_path_is_constrained(path)
            }
        }
        nw_path_monitor_start(asked)
    }

    override fun close() {
        monitor?.let(::nw_path_monitor_cancel)
        monitor = null
        isGone = false
        mayBeSpent = false
    }
}
