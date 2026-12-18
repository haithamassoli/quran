package com.haithamassoli.aywabayan.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.haithamassoli.aywabayan.ui.designsystem.findActivity

internal actual fun deviceDetails(): DeviceDetails {
    val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercaseChar() }
    // Most models start with their maker's name already («Pixel 8» does not, «SM-S911B» does not either).
    val model = if (Build.MODEL.startsWith(maker, ignoreCase = true)) Build.MODEL else "$maker ${Build.MODEL}"
    return DeviceDetails("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", model)
}

@Composable
internal actual fun rememberMailComposer(): (mail: Mail, failed: () -> Unit) -> Unit {
    val context = LocalContext.current
    return remember(context) { { mail, failed -> if (!context.compose(mail)) failed() } }
}

/**
 * `ACTION_SENDTO` with a `mailto:` link reaches mail apps only, not every app that shares text. The link carries the
 * subject and the body for the apps that read only it, and the extras say them again for those that read only these.
 */
private fun Context.compose(mail: Mail): Boolean {
    val intent =
        Intent(Intent.ACTION_SENDTO, mail.toUri().toUri())
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(mail.to))
            .putExtra(Intent.EXTRA_SUBJECT, mail.subject)
            .putExtra(Intent.EXTRA_TEXT, mail.body)
    // Starting an activity from a non-activity context needs a task of its own.
    if (findActivity() == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
