package com.haithamassoli.aywabayan.ui.navigation

import android.content.Context
import android.content.Intent

/**
 * Brings the app forward as its icon does, for a notification to hold. It names the activity behind the icon: the icon
 * can be another one by the time of the tap (`AppIcons`), and an intent to the one before would open nothing.
 */
internal fun Context.openAppIntent(): Intent? {
    val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
    val activity = launch.resolveActivityInfo(packageManager, 0)?.targetActivity
    if (activity != null) launch.setClassName(this, activity)
    return launch.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
}
