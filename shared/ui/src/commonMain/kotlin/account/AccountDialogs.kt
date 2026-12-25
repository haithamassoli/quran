package com.haithamassoli.aywabayan.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.account_busy
import com.haithamassoli.aywabayan.ui.resources.account_cancel
import com.haithamassoli.aywabayan.ui.resources.account_delete
import com.haithamassoli.aywabayan.ui.resources.account_delete_local
import com.haithamassoli.aywabayan.ui.resources.account_delete_text
import com.haithamassoli.aywabayan.ui.resources.account_delete_title
import com.haithamassoli.aywabayan.ui.resources.account_other_add
import com.haithamassoli.aywabayan.ui.resources.account_other_leave
import com.haithamassoli.aywabayan.ui.resources.account_other_replace
import com.haithamassoli.aywabayan.ui.resources.account_other_text
import com.haithamassoli.aywabayan.ui.resources.account_other_title
import com.haithamassoli.aywabayan.ui.resources.account_sign_out_erase
import com.haithamassoli.aywabayan.ui.resources.account_sign_out_keep
import com.haithamassoli.aywabayan.ui.resources.account_sign_out_text
import com.haithamassoli.aywabayan.ui.resources.account_sign_out_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Signing out keeps the data by default: erasing it is for a device that is not the reader's own. */
@Composable
internal fun SignOutDialog(
    busy: Boolean,
    onSignOut: (erase: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ChoiceDialog(
        Res.string.account_sign_out_title,
        listOf(Res.string.account_sign_out_text),
        onDismiss = { if (!busy) onDismiss() },
    ) {
        WideButton(stringResource(Res.string.account_sign_out_keep), { onSignOut(false) }, !busy)
        WideTonalButton(stringResource(Res.string.account_sign_out_erase), { onSignOut(true) }, !busy)
        WideTextButton(Res.string.account_cancel, busy, onDismiss)
    }
}

@Composable
internal fun DeleteDialog(
    busy: Boolean,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    ChoiceDialog(
        Res.string.account_delete_title,
        listOf(Res.string.account_delete_text, Res.string.account_delete_local),
        onDismiss = { if (!busy) onDismiss() },
    ) {
        Button(
            onDelete,
            Modifier.wide(),
            enabled = !busy,
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
        ) { Text(stringResource(Res.string.account_delete), style = MaterialTheme.typography.titleMedium) }
        WideTextButton(Res.string.account_cancel, busy, onDismiss)
    }
}

/** Two readers of one phone: neither's data goes to the other's account before the one who signed in says so. */
@Composable
internal fun OtherAccountDialog(
    busy: Boolean,
    onChoose: (replaces: Boolean) -> Unit,
    onLeave: () -> Unit,
) {
    // Closing it answers nothing, and the sync waits for the answer: «إلغاء الدخول» is the way out.
    ChoiceDialog(Res.string.account_other_title, listOf(Res.string.account_other_text), onDismiss = {}) {
        WideButton(stringResource(Res.string.account_other_add), { onChoose(false) }, !busy)
        WideTonalButton(stringResource(Res.string.account_other_replace), { onChoose(true) }, !busy)
        WideTextButton(Res.string.account_other_leave, busy, onLeave)
    }
}

/** A dialog whose answers are whole sentences: one under the other, the safe one first. */
@Composable
private fun ChoiceDialog(
    title: StringResource,
    texts: List<StringResource>,
    onDismiss: () -> Unit,
    answers: @Composable ColumnScope.() -> Unit,
) {
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                texts.forEach { Text(stringResource(it), style = MaterialTheme.typography.bodyLarge) }
            }
        },
        confirmButton = { Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = answers) },
    )
}

/** The last answer, which says instead that one is being carried out. */
@Composable
private fun WideTextButton(
    text: StringResource,
    busy: Boolean,
    onClick: () -> Unit,
) {
    TextButton(onClick, Modifier.wide(), enabled = !busy) {
        Text(
            stringResource(if (busy) Res.string.account_busy else text),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
