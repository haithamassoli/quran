package com.haithamassoli.aywabayan.ui.account

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleStartEffect
import com.haithamassoli.aywabayan.data.account.AccountRepository
import org.koin.compose.koinInject

/** Syncs when the app comes to the front, and sends what is left when it goes to the back. */
@Composable
internal fun AccountEffect(accounts: AccountRepository = koinInject()) {
    LifecycleStartEffect(accounts) {
        accounts.opened()
        onStopOrDispose { accounts.left() }
    }
}
