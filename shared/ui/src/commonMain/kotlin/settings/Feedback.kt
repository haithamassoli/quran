package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.rememberCopier
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.feedback_body
import com.haithamassoli.aywabayan.ui.resources.feedback_copied
import com.haithamassoli.aywabayan.ui.resources.feedback_copy
import com.haithamassoli.aywabayan.ui.resources.feedback_no_mail
import com.haithamassoli.aywabayan.ui.resources.feedback_no_mail_title
import com.haithamassoli.aywabayan.ui.resources.feedback_subject
import com.haithamassoli.aywabayan.ui.resources.settings_dialog_close
import org.jetbrains.compose.resources.stringResource

/**
 * «ملاحظات واقتراحات»: the reader's mail app with a message to the developer, its subject and greeting written, and
 * under a line what helps with a problem: the app's version, the system and the device's model. Nothing that names
 * the reader or the device itself (no identifier, no name, no location, no reading history), and the reader sees and
 * can delete it before sending. Without a mail app a dialog gives the address to copy. The web app writes the same
 * message (`apps/web/src/lib/feedback.ts`).
 */
internal object Feedback {
    const val ADDRESS = "haitham.b.assoli@gmail.com"
}

/** A message for the mail app, written but not sent. */
internal data class Mail(
    val to: String,
    val subject: String,
    val body: String,
) {
    /**
     * As a `mailto:` link (RFC 6068): the subject and the body percent-encoded as UTF-8 once each, line breaks as
     * CRLF, so a mail app that reads only the link gets the Arabic text whole.
     */
    fun toUri(): String = "mailto:$to?subject=${percentEncode(subject)}&body=${percentEncode(body.toCrlf())}"
}

private fun String.toCrlf() = replace("\r\n", "\n").replace("\n", "\r\n")

/** Every byte but the unreserved characters of RFC 3986 as `%XX`: spaces as `%20`, never `+`. */
internal fun percentEncode(text: String): String =
    buildString {
        for (byte in text.encodeToByteArray()) {
            val code = byte.toInt() and BYTE
            val char = code.toChar()
            if ((code < ASCII && char.isLetterOrDigit()) || char in "-._~") {
                append(char)
            } else {
                append('%').append(HEX[code shr NIBBLE]).append(HEX[code and LOW_NIBBLE])
            }
        }
    }

private const val BYTE = 0xFF
private const val ASCII = 0x80
private const val NIBBLE = 4
private const val LOW_NIBBLE = 0x0F
private const val HEX = "0123456789ABCDEF"

/** The system and the model, as the platform names them: «Android 15 (API 35)», «Google Pixel 8». */
internal data class DeviceDetails(
    val system: String,
    val model: String,
)

internal expect fun deviceDetails(): DeviceDetails

/**
 * Returns a function that opens [Mail] in the reader's mail app, and calls `failed` when no app can take it. The
 * platforms answer at once (Android) or later (iOS), so the failure comes back as a callback.
 */
@Composable
internal expect fun rememberMailComposer(): (mail: Mail, failed: () -> Unit) -> Unit

/**
 * Returns what «ملاحظات واقتراحات» does, and shows the dialog with the address when no mail app opened. The dialog is
 * drawn by the composable that called this, wherever it is.
 */
@Composable
internal fun rememberFeedback(): () -> Unit {
    val compose = rememberMailComposer()
    var noMail by rememberSaveable { mutableStateOf(false) }
    val subject = stringResource(Res.string.feedback_subject)
    val details = remember { deviceDetails() }
    val body = stringResource(Res.string.feedback_body, appVersionName(), details.system, details.model)
    if (noMail) NoMailDialog { noMail = false }
    return remember(compose, subject, body) {
        { compose(Mail(Feedback.ADDRESS, subject, body)) { noMail = true } }
    }
}

/** No mail app took the message: the address, selectable, and a button that copies it. */
@Composable
private fun NoMailDialog(onDismiss: () -> Unit) {
    val copy = rememberCopier()
    val copied = stringResource(Res.string.feedback_copied)
    AppDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    copy(Feedback.ADDRESS, copied)
                    onDismiss()
                },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(Res.string.feedback_copy))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.settings_dialog_close))
            }
        },
        title = {
            Text(
                stringResource(Res.string.feedback_no_mail_title),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        containerColor = AyWaBayanThemeTokens.colors.dialogBackground,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.feedback_no_mail))
                SelectionContainer {
                    Text(
                        Feedback.ADDRESS,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
            }
        },
    )
}
