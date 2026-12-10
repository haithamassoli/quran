package io.github.haithamassoli44.quran

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit

/**
 * Makes Arabic the app language on the first launch, so the app opens in Arabic even on a phone set to another
 * language, as a mushaf app is expected to.
 *
 * This only fills in a default: it runs once, and only when the reader has not picked a language for the app
 * in the system settings yet. Afterwards their choice there (including "system default") always wins, which is
 * why a flag records that the default was applied instead of checking for an empty locale list on every start.
 *
 * Per-app languages exist from Android 13; older versions follow the language of the device.
 */
internal fun Context.applyDefaultAppLanguageOnce() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val preferences = getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    if (preferences.getBoolean(KEY_APPLIED, false)) return

    val localeManager = getSystemService(LocaleManager::class.java)
    if (localeManager.applicationLocales.isEmpty) {
        localeManager.applicationLocales = LocaleList.forLanguageTags(DEFAULT_LANGUAGE)
    }
    preferences.edit { putBoolean(KEY_APPLIED, true) }
}

private const val PREFERENCES_NAME = "app_language"
private const val KEY_APPLIED = "default_applied"
private const val DEFAULT_LANGUAGE = "ar"
