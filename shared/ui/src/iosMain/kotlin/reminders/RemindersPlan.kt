package com.haithamassoli.aywabayan.ui.reminders

import com.haithamassoli.aywabayan.core.reminders.wishes

/** For the widget of «وردي», which takes a reminder away and may have to put it back (`DroppedReminders` in Swift). */
fun Reminders.wishes(): String = settings.value.wishes()
