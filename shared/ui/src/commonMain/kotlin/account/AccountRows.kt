package com.haithamassoli.aywabayan.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingId
import com.haithamassoli.aywabayan.data.account.AccountProvider
import com.haithamassoli.aywabayan.data.account.AccountState
import com.haithamassoli.aywabayan.data.account.SyncStatus
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.account_deleted
import com.haithamassoli.aywabayan.ui.resources.account_error
import com.haithamassoli.aywabayan.ui.resources.account_no_connection
import com.haithamassoli.aywabayan.ui.resources.account_taken
import com.haithamassoli.aywabayan.ui.resources.account_unsent
import com.haithamassoli.aywabayan.ui.settings.Setting
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

/**
 * «الحساب والمزامنة»: what an account is for and the two ways into one, or who is signed in, how the sync stands and
 * the ways out. Nothing here stands between the reader and the mushaf: the rows only tell of a sync that goes on by
 * itself, and every state says that the data on the device is safe.
 *
 * @param onLeave back to the mushaf, offered once the first sync ended.
 */
@Composable
internal fun AccountRows(
    onLeave: () -> Unit,
    viewModel: AccountViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val task by viewModel.task.collectAsStateWithLifecycle()
    val merged by viewModel.merged.collectAsStateWithLifecycle()
    val question by viewModel.question.collectAsStateWithLifecycle()
    val system = rememberProviderSignIn()
    val signIn: (AccountProvider) -> Unit = { viewModel.signIn(it, system) }
    AccountNotices(viewModel.notices)
    when (val account = state) {
        // The device answers in a frame or two, and a build without a server does not list the section.
        AccountState.Loading, AccountState.Unavailable -> {
            Unit
        }

        AccountState.SignedOut -> {
            WelcomeCard(system.providers, task, signIn)
            SyncedData()
        }

        is AccountState.SignedIn -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PersonCard(account.user)
                Setting(SettingId.SYNC_NOW) {
                    SyncCard(account, merged, viewModel::sync, onLeave) {
                        SignInButtons(system.providers, task, signIn)
                    }
                }
            }
            val ended = account.sync == SyncStatus.SESSION_ENDED
            account.providers?.takeUnless { ended }?.let { WaysIn(system.providers, it, task, signIn) }
            WaysOut(
                // Only the session proves whose account it is: one that ended is entered again first, above.
                deletes = !ended,
                onSignOut = { viewModel.ask(AccountQuestion.SIGN_OUT) },
                onDelete = { viewModel.ask(AccountQuestion.DELETE) },
            )
            if (account.sync == SyncStatus.OTHER_ACCOUNT) {
                OtherAccountDialog(task != null, viewModel::takeOver) { viewModel.signOut(erase = false) }
            }
        }
    }
    when (question) {
        AccountQuestion.SIGN_OUT -> SignOutDialog(task != null, viewModel::signOut, viewModel::dismiss)
        AccountQuestion.DELETE -> DeleteDialog(task != null, viewModel::delete, viewModel::dismiss)
        null -> Unit
    }
}

@Composable
private fun WaysOut(
    deletes: Boolean,
    onSignOut: () -> Unit,
    onDelete: () -> Unit,
) {
    AccountCategory()
    Setting(SettingId.SIGN_OUT) { SignOutRow(alone = !deletes, onSignOut) }
    if (deletes) Setting(SettingId.DELETE_ACCOUNT) { DeleteRow(onDelete) }
}

@Composable
private fun AccountNotices(from: Flow<AccountNotice>) {
    val notices = LocalNotices.current
    LaunchedEffect(from, notices) {
        from.collect { notices?.say(getString(it.text)) }
    }
}

private val AccountNotice.text: StringResource
    get() =
        when (this) {
            AccountNotice.OFFLINE -> Res.string.account_no_connection
            AccountNotice.FAILED -> Res.string.account_error
            AccountNotice.TAKEN -> Res.string.account_taken
            AccountNotice.UNSENT -> Res.string.account_unsent
            AccountNotice.DELETED -> Res.string.account_deleted
        }
