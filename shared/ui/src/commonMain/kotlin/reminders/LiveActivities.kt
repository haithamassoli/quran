package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.LivePrayers
import com.haithamassoli.aywabayan.core.reminders.ReminderSettings
import kotlinx.coroutines.flow.MutableStateFlow

/** What the phone in hand can show on the Lock Screen. Android never reports, so its settings leave the section out. */
enum class ActivityAccess {
    UNSUPPORTED,
    DENIED,

    /** The reader can start one, but the system cannot open one later by itself. */
    BY_HAND,
    SCHEDULED,
}

/** The host owns the activities. The reader can also end one on the Lock Screen, so the switch shows its report. */
class LiveActivities internal constructor(
    private val settings: () -> ReminderSettings,
    private val showTasbih: (Boolean) -> Unit,
) {
    internal val access = MutableStateFlow(ActivityAccess.UNSUPPORTED)
    internal val tasbih = MutableStateFlow(false)

    fun report(
        access: ActivityAccess,
        tasbih: Boolean,
    ) {
        this.access.value = access
        this.tasbih.value = tasbih
    }

    /** The prayers to count down to, none while the switch is off. */
    fun prayers(
        nowMillis: Long,
        count: Int,
    ): LivePrayers = settings().let { prayerPlanner(it).upcoming(nowMillis, if (it.livePrayer) count else 0) }

    internal fun turnTasbih(on: Boolean) = showTasbih(on)
}
