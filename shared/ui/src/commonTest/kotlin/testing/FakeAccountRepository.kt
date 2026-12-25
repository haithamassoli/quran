package com.haithamassoli.aywabayan.ui.testing

import com.haithamassoli.aywabayan.data.account.AccountProvider
import com.haithamassoli.aywabayan.data.account.AccountRepository
import com.haithamassoli.aywabayan.data.account.AccountResult
import com.haithamassoli.aywabayan.data.account.AccountState
import com.haithamassoli.aywabayan.data.account.SystemToken
import kotlinx.coroutines.flow.MutableStateFlow

/** Answers [result] to everything, and keeps what it was asked in [asked]. */
internal class FakeAccountRepository : AccountRepository {
    override val state = MutableStateFlow<AccountState>(AccountState.SignedOut)
    val asked = mutableListOf<String>()
    var result = AccountResult.DONE

    private fun asked(what: String) = result.also { asked += what }

    override suspend fun signIn(
        provider: AccountProvider,
        token: SystemToken,
    ) = asked("sign in ${provider.id} ${token.token}")

    override suspend fun page(provider: AccountProvider) = "https://${provider.id}"

    override suspend fun finish(address: String) = asked("finish $address")

    override suspend fun takeOver(replaces: Boolean) {
        asked("take over $replaces")
    }

    override suspend fun signOut(erase: Boolean) = asked("sign out $erase")

    override suspend fun delete() = asked("delete")

    override fun sync() = Unit

    override fun opened() = Unit

    override fun left() = Unit
}
