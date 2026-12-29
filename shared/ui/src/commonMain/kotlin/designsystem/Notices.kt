package com.haithamassoli.aywabayan.ui.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.AchievementNotice
import com.haithamassoli.aywabayan.ui.designsystem.components.Notice
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.app_name
import com.haithamassoli.aywabayan.ui.resources.copy_failed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The app's one place for short messages such as «نُسخ التفسير»: the snackbar host `App` draws over every screen,
 * and a scope that lives as long as the app. A message outlives the sheet that sent it: the sheet closes as the text
 * is copied, and the reader sees the message over the page instead. A sheet that stays open shows it itself
 * ([SheetNotices]).
 */
@Stable
internal class Notices(
    val host: SnackbarHostState,
    val scope: CoroutineScope,
) {
    /** How much higher than usual the messages stand: the reader's bars at the foot of the page may be two rows. */
    var raised by mutableStateOf(0.dp)

    /** The same in a sheet, for one whose controls stay at its foot. */
    var raisedInSheet by mutableStateOf(0.dp)

    /** The open sheets, the topmost last. Each is a window over the app's, whose messages would show behind it. */
    private val sheets = mutableStateListOf<Any>()

    /** Whether the messages show in the window of [sheet], or over the app's screens for `null`: in one place only. */
    fun showIn(sheet: Any?): Boolean = sheets.lastOrNull() == sheet

    fun sheetOpened(sheet: Any) {
        sheets += sheet
    }

    fun sheetClosed(sheet: Any) {
        sheets -= sheet
    }

    /** Shows [message] in place of the one on screen, if any: the latest is the one that matters. */
    fun say(message: String) {
        scope.launch { show(NoticeVisuals(message)) }
    }

    /**
     * Shows [message] with a button named [action], which calls [onAction] while the message is on screen. It goes
     * after a while like the others: a message with a button would otherwise stay until tapped, over the controls
     * under it. [onAction] runs in this app-long scope, so it can finish after the screen that sent the message is
     * gone: an «تراجع» tapped after the reader turned the page still undoes. Cancelling what is returned takes the
     * message away.
     */
    fun say(
        message: String,
        action: String,
        onAction: suspend () -> Unit,
    ): Job =
        scope.launch {
            val result = show(NoticeVisuals(message, action, SnackbarDuration.Long))
            if (result == SnackbarResult.ActionPerformed) onAction()
        }

    /** Says that the reader completed something, [title] over [line], in the look kept for that ([AchievementNotice]). */
    fun celebrate(
        title: String,
        line: String,
    ) {
        scope.launch { show(NoticeVisuals(title, line = line)) }
    }

    /** Puts [clip] on the [clipboard] and says [confirmation], if there is one, or that the copy [failed]. */
    fun copy(
        clipboard: Clipboard,
        clip: ClipEntry,
        confirmation: String?,
        failed: String,
    ) {
        scope.launch {
            var message = confirmation
            // The platforms throw their own errors (a SecurityException, a full binder): each is a failed copy.
            attemptOrNull({ clipboard.setClipEntry(clip) }) { message = failed }
            message?.let { show(NoticeVisuals(it)) }
        }
    }

    private suspend fun show(visuals: NoticeVisuals): SnackbarResult {
        host.currentSnackbarData?.dismiss()
        return host.showSnackbar(visuals)
    }
}

/** What Material's host queues and times, with the second [line] of an achievement, `null` for any other message. */
private class NoticeVisuals(
    override val message: String,
    override val actionLabel: String? = null,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
    val line: String? = null,
) : SnackbarVisuals {
    override val withDismissAction = false
}

/** Provided by [ProvideNotices]; `null` in previews and tests, where nothing is shown. */
internal val LocalNotices = staticCompositionLocalOf<Notices?> { null }

/**
 * Gives [content] the app's [Notices] and draws them over it, at the bottom, clear of the system bars and
 * of the reader's bottom bar, which stays on screen in the tafsir mode where most copies are made.
 */
@Composable
internal fun ProvideNotices(content: @Composable () -> Unit) {
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notices = remember(host, scope) { Notices(host, scope) }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalNotices provides notices, content = content)
        if (notices.showIn(null)) {
            NoticeHost(
                notices,
                Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(bottom = AboveBottomBar + notices.raised),
            )
        }
    }
}

/** Draws the messages at the foot of a sheet while it is the topmost, over its content and in its own window. */
@Composable
internal fun BoxScope.SheetNotices() {
    val notices = LocalNotices.current ?: return
    val sheet = remember { Any() }
    DisposableEffect(notices, sheet) {
        notices.sheetOpened(sheet)
        onDispose { notices.sheetClosed(sheet) }
    }
    if (!notices.showIn(sheet)) return
    // As tall as the sheet and no taller: a message must not make a short sheet grow.
    Box(Modifier.matchParentSize(), Alignment.BottomCenter) {
        NoticeHost(notices, Modifier.safeDrawingPadding().padding(bottom = notices.raisedInSheet))
    }
}

@Composable
private fun NoticeHost(
    notices: Notices,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(notices.host, modifier) { data ->
        val line = (data.visuals as? NoticeVisuals)?.line
        val around = Modifier.padding(12.dp)
        if (line == null) {
            Notice(data.visuals.message, around, data.visuals.actionLabel, data::performAction)
        } else {
            AchievementNotice(data.visuals.message, line, around)
        }
    }
}

/** The reader's bottom bar (64 dp) and a gap. */
private val AboveBottomBar = 72.dp

/** A clip of plain [text], named [label] where the system shows a name: Android and iOS build one differently. */
internal expect fun plainTextClip(
    text: String,
    label: String,
): ClipEntry

/**
 * Whether the system confirms a copy itself: Android 13 and later show the copied text, so the app does not say it
 * a second time (as Android's guidelines ask). iOS says nothing.
 */
internal expect val systemConfirmsCopy: Boolean

/**
 * Returns a function that puts plain text on the clipboard and says so with the message it is given, unless the
 * system says it already. A failure is always said. The clipboard is only written, never read: on iOS a read asks
 * the reader for permission.
 */
@Composable
internal fun rememberCopier(): (text: String, confirmation: String) -> Unit {
    val clipboard = LocalClipboard.current
    val notices = LocalNotices.current
    val failed = stringResource(Res.string.copy_failed)
    val label = stringResource(Res.string.app_name)
    return remember(clipboard, notices, failed, label) {
        { text, confirmation ->
            notices?.copy(clipboard, plainTextClip(text, label), if (systemConfirmsCopy) null else confirmation, failed)
        }
    }
}
