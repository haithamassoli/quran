package com.haithamassoli.aywabayan.ui.reminders

import kotlinx.coroutines.flow.MutableStateFlow

/** Whether the app may create the alarms that iOS plays in silent mode. Android needs no such access. */
enum class AlarmAccess { UNSUPPORTED, NOT_ASKED, DENIED, ALLOWED }

/**
 * The prayer switch for a silenced phone. It stays off until the system grants the alarms, so it never promises an
 * adhan it cannot play.
 */
class AlarmSwitch internal constructor(
    private val request: () -> Unit,
    private val save: (Boolean) -> Unit,
) {
    internal val access = MutableStateFlow(AlarmAccess.ALLOWED)
    private var awaiting = false

    /** Hosts report the access on launch, after a request and on every return to the foreground. */
    fun report(access: AlarmAccess) {
        this.access.value = access
        if (access == AlarmAccess.NOT_ASKED) return
        val turnOn = awaiting && access == AlarmAccess.ALLOWED
        awaiting = false
        if (turnOn) save(true)
    }

    internal fun turn(on: Boolean) {
        if (on && access.value != AlarmAccess.ALLOWED) {
            awaiting = true
            request()
        } else {
            save(on)
        }
    }
}
