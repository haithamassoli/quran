package com.haithamassoli.aywabayan.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.data.account.AccountProvider
import com.haithamassoli.aywabayan.data.account.AccountUser
import com.haithamassoli.aywabayan.ui.designsystem.components.tonalColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.account_hero_text
import com.haithamassoli.aywabayan.ui.resources.account_hero_title
import com.haithamassoli.aywabayan.ui.resources.account_optional
import com.haithamassoli.aywabayan.ui.resources.account_yours
import com.haithamassoli.aywabayan.ui.resources.ic_cloud
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What an account is for, before the reader has one. */
@Composable
internal fun WelcomeCard(
    providers: List<AccountProvider>,
    task: AccountTask?,
    onSignIn: (AccountProvider) -> Unit,
) {
    AccountCard {
        Badge(Res.drawable.ic_cloud, 72.dp)
        Headed(stringResource(Res.string.account_hero_title), stringResource(Res.string.account_hero_text))
        SignInButtons(providers, task, onSignIn)
        Text(
            stringResource(Res.string.account_optional),
            Modifier.fillMaxWidth(),
            color = secondaryInk(),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun PersonCard(user: AccountUser) {
    // Apple gives no name to someone who took it back, or signed in once before.
    val title = user.name.ifBlank { user.email }.ifBlank { stringResource(Res.string.account_yours) }
    AccountCard {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val scheme = MaterialTheme.colorScheme
            Box(
                Modifier
                    .size(56.dp)
                    .background(scheme.primaryContainer, RoundedCornerShape(20.dp))
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    title.trim().take(1).uppercase(),
                    color = scheme.onPrimaryContainer,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                if (user.email.isNotBlank() && user.email != title) {
                    Text(user.email, color = secondaryInk(), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
internal fun Headed(
    title: String,
    text: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            Modifier.semantics { heading() },
            // Two lines of a like length, rather than one word alone on the second.
            style = MaterialTheme.typography.headlineSmallEmphasized.copy(lineBreak = LineBreak.Heading),
        )
        Text(text, color = secondaryInk(), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun Badge(
    icon: DrawableResource,
    size: Dp,
    warns: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(size)
            .background(
                if (warns) scheme.tertiaryContainer else scheme.primaryContainer,
                RoundedCornerShape(size * BADGE_ROUNDING),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            null,
            Modifier.size(size / 2),
            tint = if (warns) scheme.onTertiaryContainer else scheme.onPrimaryContainer,
        )
    }
}

@Composable
internal fun AccountCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = AyWaBayanThemeTokens.colors.secondaryGroupedBackground,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp), content = content)
    }
}

@Composable
internal fun WideButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Button(onClick, Modifier.wide(), enabled) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

@Composable
internal fun WideTonalButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    FilledTonalButton(onClick, Modifier.wide(), enabled, colors = tonalColors()) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

internal fun Modifier.wide() = fillMaxWidth().heightIn(min = AccountButtonHeight)

/** As the summaries of the settings rows. */
@Composable
internal fun secondaryInk(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.76f)

/** The tiles of the design: a square with corners a good third of its side. */
private const val BADGE_ROUNDING = 0.36f
