package com.haithamassoli.aywabayan.ui.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.data.account.AccountProvider
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.account_with_apple
import com.haithamassoli.aywabayan.ui.resources.account_with_google
import com.haithamassoli.aywabayan.ui.resources.logo_apple
import com.haithamassoli.aywabayan.ui.resources.logo_google
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The two ways in, the same size, as Apple's rules ask of its button beside another's. */
@Composable
internal fun SignInButtons(
    providers: List<AccountProvider>,
    task: AccountTask?,
    onSignIn: (AccountProvider) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        providers.forEach { provider ->
            SignInButton(provider, waiting = task == AccountTask.SignIn(provider), enabled = task == null) {
                onSignIn(provider)
            }
        }
    }
}

@Composable
private fun SignInButton(
    provider: AccountProvider,
    waiting: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val look = lookOf(provider, AyWaBayanThemeTokens.colors.isDark)
    Button(
        // Not disabled while the other works: the grey of a disabled button is neither provider's colour.
        onClick = { if (enabled) onClick() },
        modifier = Modifier.fillMaxWidth().heightIn(min = AccountButtonHeight),
        shape = RoundedCornerShape(AccountButtonHeight / 2),
        colors = ButtonDefaults.buttonColors(containerColor = look.container, contentColor = look.content),
        border = BorderStroke(1.dp, look.border),
    ) {
        if (waiting) {
            CircularWavyProgressIndicator(Modifier.size(20.dp), color = look.content, trackColor = Color.Transparent)
        } else {
            ProviderLogo(provider, look.content)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(
                when (provider) {
                    AccountProvider.APPLE -> Res.string.account_with_apple
                    AccountProvider.GOOGLE -> Res.string.account_with_google
                },
            ),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
internal fun ProviderLogo(
    provider: AccountProvider,
    ink: Color,
) {
    when (provider) {
        AccountProvider.APPLE -> {
            Image(
                painterResource(Res.drawable.logo_apple),
                null,
                Modifier.size(20.dp),
                colorFilter = ColorFilter.tint(ink),
            )
        }

        AccountProvider.GOOGLE -> {
            Image(painterResource(Res.drawable.logo_google), null, Modifier.size(20.dp))
        }
    }
}

private class SignInLook(
    val container: Color,
    val content: Color,
    val border: Color,
)

/** The colours each provider's own rules give its button, in a light and in a dark app. */
private fun lookOf(
    provider: AccountProvider,
    dark: Boolean,
): SignInLook =
    when (provider) {
        AccountProvider.APPLE -> if (dark) AppleOnDark else AppleOnLight
        AccountProvider.GOOGLE -> if (dark) GoogleOnDark else GoogleOnLight
    }

private val AppleOnLight = SignInLook(container = Color.Black, content = Color.White, border = Color.Black)
private val AppleOnDark = SignInLook(container = Color.White, content = Color.Black, border = Color.White)
private val GoogleOnLight =
    SignInLook(container = Color.White, content = Color(0xFF1F1F1F), border = Color(0xFF747775))
private val GoogleOnDark =
    SignInLook(container = Color(0xFF131314), content = Color(0xFFE3E3E3), border = Color(0xFF8E918F))

internal val AccountButtonHeight = 52.dp
