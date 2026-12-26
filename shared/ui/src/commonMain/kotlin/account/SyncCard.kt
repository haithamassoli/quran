package com.haithamassoli.aywabayan.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.data.account.AccountState
import com.haithamassoli.aywabayan.data.account.SyncStatus
import com.haithamassoli.aywabayan.ui.bookmarks.formatPlacedAt
import com.haithamassoli.aywabayan.ui.designsystem.theme.secondaryInk
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.account_ended
import com.haithamassoli.aywabayan.ui.resources.account_ended_text
import com.haithamassoli.aywabayan.ui.resources.account_failed
import com.haithamassoli.aywabayan.ui.resources.account_failed_text
import com.haithamassoli.aywabayan.ui.resources.account_merged
import com.haithamassoli.aywabayan.ui.resources.account_merged_text
import com.haithamassoli.aywabayan.ui.resources.account_merging
import com.haithamassoli.aywabayan.ui.resources.account_merging_leave
import com.haithamassoli.aywabayan.ui.resources.account_merging_text
import com.haithamassoli.aywabayan.ui.resources.account_offline
import com.haithamassoli.aywabayan.ui.resources.account_offline_text
import com.haithamassoli.aywabayan.ui.resources.account_outdated
import com.haithamassoli.aywabayan.ui.resources.account_outdated_text
import com.haithamassoli.aywabayan.ui.resources.account_sync_now
import com.haithamassoli.aywabayan.ui.resources.account_synced
import com.haithamassoli.aywabayan.ui.resources.account_synced_at
import com.haithamassoli.aywabayan.ui.resources.account_syncing
import com.haithamassoli.aywabayan.ui.resources.account_to_mushaf
import com.haithamassoli.aywabayan.ui.resources.account_update
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_am
import com.haithamassoli.aywabayan.ui.resources.bookmark_time_pm
import com.haithamassoli.aywabayan.ui.resources.ic_cloud_done
import com.haithamassoli.aywabayan.ui.resources.ic_cloud_off
import com.haithamassoli.aywabayan.ui.resources.ic_sync
import com.haithamassoli.aywabayan.ui.resources.ic_warning
import com.haithamassoli.aywabayan.ui.settings.AppLinks
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

/** How the sync stands, and what the reader can do about it: nothing, most of the time. */
@Composable
internal fun SyncCard(
    account: AccountState.SignedIn,
    merged: Boolean,
    onSync: () -> Unit,
    onLeave: () -> Unit,
    signInButtons: @Composable () -> Unit,
) {
    when (account.sync) {
        // The dialog over it asks what to do first.
        SyncStatus.MERGING, SyncStatus.OTHER_ACCOUNT -> {
            MergingCard()
        }

        SyncStatus.SYNCED -> {
            if (merged) MergedCard(onLeave) else SyncedCard(account, onSync)
        }

        SyncStatus.SYNCING -> {
            SyncedCard(account, onSync = null)
        }

        SyncStatus.OFFLINE -> {
            StatusCard(
                Res.drawable.ic_cloud_off,
                stringResource(Res.string.account_offline),
                stringResource(Res.string.account_offline_text),
            )
        }

        SyncStatus.FAILED -> {
            StatusCard(
                Res.drawable.ic_cloud_off,
                stringResource(Res.string.account_failed),
                stringResource(Res.string.account_failed_text),
            ) { WideTonalButton(stringResource(Res.string.account_sync_now), onSync) }
        }

        SyncStatus.SESSION_ENDED -> {
            StatusCard(
                Res.drawable.ic_warning,
                stringResource(Res.string.account_ended),
                stringResource(Res.string.account_ended_text),
                warns = true,
                action = signInButtons,
            )
        }

        SyncStatus.OUTDATED -> {
            OutdatedCard()
        }
    }
}

/** This device and the account hold the same, or are about to where [onSync] is `null`. */
@Composable
private fun SyncedCard(
    account: AccountState.SignedIn,
    onSync: (() -> Unit)?,
) {
    StatusCard(
        if (onSync == null) Res.drawable.ic_sync else Res.drawable.ic_cloud_done,
        stringResource(if (onSync == null) Res.string.account_syncing else Res.string.account_synced),
        syncedAt(account),
    ) { WideTonalButton(stringResource(Res.string.account_sync_now), onSync ?: {}, enabled = onSync != null) }
}

@Composable
private fun MergedCard(onLeave: () -> Unit) {
    StatusCard(
        Res.drawable.ic_cloud_done,
        stringResource(Res.string.account_merged),
        stringResource(Res.string.account_merged_text),
    ) { WideButton(stringResource(Res.string.account_to_mushaf), onLeave) }
}

@Composable
private fun OutdatedCard() {
    val browser = LocalUriHandler.current
    val store = if (Reminders.isIos) AppLinks.APP_STORE else AppLinks.GOOGLE_PLAY
    StatusCard(
        Res.drawable.ic_warning,
        stringResource(Res.string.account_outdated),
        stringResource(Res.string.account_outdated_text),
        warns = true,
    ) { WideTonalButton(stringResource(Res.string.account_update), { browser.openUri(store) }) }
}

@Composable
private fun MergingCard() {
    AccountCard {
        Badge(Res.drawable.ic_sync, 72.dp)
        val title = stringResource(Res.string.account_merging)
        Headed(title, stringResource(Res.string.account_merging_text))
        LinearWavyProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = title })
        Text(
            stringResource(Res.string.account_merging_leave),
            color = secondaryInk(),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun syncedAt(account: AccountState.SignedIn): String? {
    val at = account.syncedAt ?: return null
    val time =
        formatPlacedAt(
            Instant.fromEpochMilliseconds(at),
            Clock.System.now(),
            TimeZone.currentSystemDefault(),
            stringResource(Res.string.bookmark_time_am),
            stringResource(Res.string.bookmark_time_pm),
        )
    return stringResource(Res.string.account_synced_at, time)
}

@Composable
private fun StatusCard(
    icon: DrawableResource,
    title: String,
    text: String?,
    warns: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    AccountCard {
        Row(
            // A sync ends while the reader looks at its card, or stops: a screen reader says so.
            Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Badge(icon, 48.dp, warns)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                if (text != null) Text(text, color = secondaryInk(), style = MaterialTheme.typography.bodyMedium)
            }
        }
        action?.invoke()
    }
}
