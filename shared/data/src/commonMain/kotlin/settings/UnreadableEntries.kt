package com.haithamassoli.aywabayan.data.settings

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences

/** Moves the text of [key] to [aside] when this version cannot read it ([setAside]). */
internal fun MutablePreferences.setAsideUnreadable(
    key: Preferences.Key<String>,
    aside: Preferences.Key<String>,
    reads: (String) -> Boolean,
) {
    if (this[key]?.let(reads) == false) setAside(key, aside)
}

/**
 * Moves the text of [key], if there is one, to [aside]. It may be years of a reader's work, which a fixed version could
 * still read: it is kept before another takes its place. The account is met anew after that, now or at the next
 * sign-in: compared with what both had, all that the new text lacks would pass for deleted, and go from every device.
 */
internal fun MutablePreferences.setAside(
    key: Preferences.Key<String>,
    aside: Preferences.Key<String>,
) {
    this[aside] = this[key] ?: return
    remove(key)
    remove(SYNC_RECORD)
}
