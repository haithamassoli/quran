package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.plannedApartFrom

/** For the widget of «وردي», which takes a reminder away and may have to put it back (`DroppedReminders` in Swift). */
fun Reminders.plannedApartFrom(day: Int): String = settings.value.plannedApartFrom(day)
