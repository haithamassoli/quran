package com.haithamassoli.aywabayan.shortcuts

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.core.net.toUri
import com.haithamassoli.aywabayan.MainActivity
import com.haithamassoli.aywabayan.core.links.QuranLink
import com.haithamassoli.aywabayan.ui.navigation.AppLink

/**
 * Takes the addresses of the site that Android opens in the app (App Links: the manifest's filter, verified against the
 * site's `/.well-known/assetlinks.json`) and hands them to [MainActivity] as a shortcut is. It shows nothing itself.
 *
 * Not a filter of [MainActivity]: the app that holds the link would start a second reader inside its own task, and Back
 * would return from it into that app while the first reader waits behind the launcher's icon.
 *
 * The system's page of the mode «قراءة القرآن» (AndroidDoNotDisturb) opens the app through here for the same reason.
 *
 * An address this version cannot place, from a newer version of the site or a mistyped one, goes to the browser, which
 * shows the page or says it does not exist.
 */
class LinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Another app can start this one with any address: what is not the site's is not passed on in this app's name.
        intent.data?.takeIf { it.scheme == "https" && it.host == QuranLink.HOST }?.let(::open)
        // The page of the mode names this activity alone, with neither an address nor an action.
        if (intent.data == null) bringForward()
        finish()
    }

    /** As the launcher's icon does: to the task the app has, on the screen it was left on. */
    private fun bringForward() {
        packageManager.getLaunchIntentForPackage(packageName)?.let(::startActivity)
    }

    private fun open(address: Uri) {
        val link = AppLink.of(address.toString())
        if (link == null && openInBrowser(address)) return
        val app = link?.let { openIntent(this, it.id) } ?: Intent(this, MainActivity::class.java)
        startActivity(app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Looks for what opens any address (the selector), not this one: this app opens the site's, and would get it again.
     */
    private fun openInBrowser(address: Uri): Boolean =
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, address)
                    .addCategory(Intent.CATEGORY_BROWSABLE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .apply {
                        selector = Intent(Intent.ACTION_VIEW, "https:".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
                    },
            )
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
}
