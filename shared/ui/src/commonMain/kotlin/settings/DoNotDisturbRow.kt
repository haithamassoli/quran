package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsSwitchRow
import com.haithamassoli.aywabayan.ui.reader.doNotDisturbHost
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.settings_do_not_disturb
import com.haithamassoli.aywabayan.ui.resources.settings_do_not_disturb_access_later
import com.haithamassoli.aywabayan.ui.resources.settings_do_not_disturb_access_open
import com.haithamassoli.aywabayan.ui.resources.settings_do_not_disturb_access_text
import com.haithamassoli.aywabayan.ui.resources.settings_do_not_disturb_access_title
import com.haithamassoli.aywabayan.ui.resources.settings_do_not_disturb_summary
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * «عدم الإزعاج أثناء القراءة», on phones that have a host for it. The switch is on only with the reader's choice and the
 * system's access both. The choice is kept as the reader leaves for the system settings, so allowing the
 * app there is all that is left to do, and access taken back later shows here as off.
 */
@Composable
internal fun DoNotDisturbRow(viewModel: SettingsViewModel = koinViewModel()) {
    val host = remember { doNotDisturbHost() } ?: return
    val chosen by viewModel.doNotDisturb.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(host.allowed()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = host.allowed() }
    var asking by rememberSaveable { mutableStateOf(false) }
    Setting(SettingId.DO_NOT_DISTURB) {
        SettingsSwitchRow(
            title = stringResource(Res.string.settings_do_not_disturb),
            summary = stringResource(Res.string.settings_do_not_disturb_summary),
            checked = chosen && allowed,
            onCheckedChange = { on ->
                when {
                    !on -> {
                        viewModel.setDoNotDisturb(false)
                        host.remove()
                    }

                    allowed -> {
                        viewModel.setDoNotDisturb(true)
                    }

                    else -> {
                        asking = true
                    }
                }
            },
        )
    }
    if (asking) {
        AccessDialog(
            onDismiss = { asking = false },
            onOpen = {
                asking = false
                viewModel.setDoNotDisturb(true)
                host.openAccess()
            },
        )
    }
}

@Composable
private fun AccessDialog(
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
) {
    AppDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onOpen) { Text(stringResource(Res.string.settings_do_not_disturb_access_open)) }
        },
        dismissButton = {
            TextButton(onDismiss) { Text(stringResource(Res.string.settings_do_not_disturb_access_later)) }
        },
        title = { Text(stringResource(Res.string.settings_do_not_disturb_access_title)) },
        text = { Text(stringResource(Res.string.settings_do_not_disturb_access_text)) },
    )
}
