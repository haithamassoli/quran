package com.haithamassoli.aywabayan

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList

/**
 * Makes Arabic the app language whatever the language of the phone. The app is in Arabic only: its own strings
 * have no other translation, and this puts what the system and the libraries add (the text selection menu, the
 * accessibility labels of Material components) in Arabic too.
 *
 * The manifest declares no `localeConfig`, so the system settings offer no language for the app and nothing
 * overrides this; it still runs on every start, to replace a language picked while the app had one.
 *
 * Per-app languages exist from Android 13; older versions show the system's own text in the language of the device.
 */
internal fun Context.useArabicAppLanguage() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val localeManager = getSystemService(LocaleManager::class.java)
    if (localeManager.applicationLocales.toLanguageTags() != APP_LANGUAGE) {
        localeManager.applicationLocales = LocaleList.forLanguageTags(APP_LANGUAGE)
    }
}

private const val APP_LANGUAGE = "ar"
