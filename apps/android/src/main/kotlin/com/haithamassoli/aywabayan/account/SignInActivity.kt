package com.haithamassoli.aywabayan.account

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.haithamassoli.aywabayan.MainActivity
import com.haithamassoli.aywabayan.ui.account.SignInReturns
import org.koin.core.context.GlobalContext

/**
 * Takes the address the browser returns to after a sign-in and goes back to the app, over the tab of the browser. Any
 * app can open such an address: only the secret kept by the sign-in that began here makes it worth something. It shows
 * nothing itself.
 */
class SignInActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.dataString?.let { GlobalContext.get().get<SignInReturns>().returned(it) }
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }
}
