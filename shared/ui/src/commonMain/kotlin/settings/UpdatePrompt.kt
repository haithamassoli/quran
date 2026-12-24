package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.settings.UpdatePromptRecord
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.update_available_text
import com.haithamassoli.aywabayan.ui.resources.update_available_title
import com.haithamassoli.aywabayan.ui.resources.update_later
import com.haithamassoli.aywabayan.ui.resources.update_now
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * A newer version in the store, offered when the app opens, each platform in its own store's way: neither lets an
 * app install an update itself.
 *
 * - **Android**: Play's in-app update, flexible. Play asks the reader, downloads while they keep reading, and the
 *   app offers «أعد التشغيل» once the download is done. Only for an app installed from Play: a build from GitHub,
 *   a debug build or a device without Play gets nothing, and updates the way it was installed.
 * - **iOS**: Apple has no such API. The app reads the store's version ([AppStoreRelease][com.haithamassoli.aywabayan.data.update.AppStoreRelease])
 *   and, when it is newer, asks in [UpdateDialog]; «تحديث» opens the app's page of the App Store over the app, where
 *   the reader taps Update without leaving it.
 *
 * «لاحقًا» puts the same version off for [UpdatePrompt.LATER]; a newer one is offered at once.
 */
internal object UpdatePrompt {
    val LATER = 3.days
}

/** Whether [version] may be offered at [now]. */
internal fun UpdatePromptRecord.dueFor(
    version: String,
    now: Instant,
): Boolean {
    val at = laterAt
    if (laterVersion != version || at == null) return true
    // A clock set back after «لاحقًا» waits too, as the review prompt does: the rest is never shortened.
    return now.toEpochMilliseconds() - at >= UpdatePrompt.LATER.inWholeMilliseconds
}

/** The record once the reader put [version] off at [now]. */
internal fun laterRecord(
    version: String,
    now: Instant,
): UpdatePromptRecord = UpdatePromptRecord(laterVersion = version, laterAt = now.toEpochMilliseconds())

/**
 * Checks the store when the app opens, and offers its newer version if there is one the reader has not put off.
 * Composed once the reader is past the pack and the tour: a first launch has just installed the latest version.
 */
@Composable
internal expect fun AppUpdateEffect(settings: SettingsRepository = koinInject())

/** «يتوفّر إصدار جديد», with the store's [version]. Dismissing it is «لاحقًا». */
@Composable
internal fun UpdateDialog(
    version: String,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
) {
    AppDialog(
        onDismissRequest = onLater,
        confirmButton = {
            TextButton(
                onClick = onUpdate,
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) {
                Text(stringResource(Res.string.update_now))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onLater,
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) {
                Text(stringResource(Res.string.update_later))
            }
        },
        title = {
            Text(
                stringResource(Res.string.update_available_title),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = { Text(stringResource(Res.string.update_available_text, version)) },
        containerColor = AyWaBayanThemeTokens.colors.dialogBackground,
        textContentColor = MaterialTheme.colorScheme.onSurface,
    )
}
