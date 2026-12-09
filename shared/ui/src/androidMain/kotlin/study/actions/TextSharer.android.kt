package io.github.haithamassoli44.quran.ui.study.actions

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberTextSharer(): (text: String) -> Unit {
    val context = LocalContext.current
    return remember(context) { { text -> context.shareText(text) } }
}

/** Opens the system chooser with an `ACTION_SEND` of [text]. */
private fun Context.shareText(text: String) {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
    val chooser = Intent.createChooser(send, null)
    // Starting an activity from a non-activity context needs a task of its own.
    if (findActivity() == null) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(chooser)
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
