package com.haithamassoli.aywabayan.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.data.account.AccountProvider
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.secondaryInk
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.account_data_hifz
import com.haithamassoli.aywabayan.ui.resources.account_data_marks
import com.haithamassoli.aywabayan.ui.resources.account_data_notes
import com.haithamassoli.aywabayan.ui.resources.account_data_place
import com.haithamassoli.aywabayan.ui.resources.account_delete
import com.haithamassoli.aywabayan.ui.resources.account_delete_summary
import com.haithamassoli.aywabayan.ui.resources.account_link
import com.haithamassoli.aywabayan.ui.resources.account_linked
import com.haithamassoli.aywabayan.ui.resources.account_privacy
import com.haithamassoli.aywabayan.ui.resources.account_section
import com.haithamassoli.aywabayan.ui.resources.account_sign_out
import com.haithamassoli.aywabayan.ui.resources.account_stays
import com.haithamassoli.aywabayan.ui.resources.account_synced_data
import com.haithamassoli.aywabayan.ui.resources.account_ways
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark_outline
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_delete
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_note_outline
import com.haithamassoli.aywabayan.ui.resources.ic_sign_out
import com.haithamassoli.aywabayan.ui.settings.AppLinks
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What goes with the account and what stays on the device, before the reader decides. */
@Composable
internal fun SyncedData() {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SettingsCategory(stringResource(Res.string.account_synced_data))
        DataRow(0, Res.drawable.ic_bookmark_outline, Res.string.account_data_marks, Res.string.account_data_place)
        DataRow(1, Res.drawable.ic_note_outline, Res.string.account_data_notes)
        DataRow(2, Res.drawable.ic_menu_book, Res.string.account_data_hifz)
        Stays()
    }
}

@Composable
private fun Stays() {
    val link = TextLinkStyles(SpanStyle(MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    val stays = stringResource(Res.string.account_stays)
    val privacy = stringResource(Res.string.account_privacy)
    Text(
        buildAnnotatedString {
            append("$stays ")
            withLink(LinkAnnotation.Url(AppLinks.PRIVACY, link)) { append(privacy) }
        },
        Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
        color = secondaryInk(),
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun DataRow(
    index: Int,
    icon: DrawableResource,
    title: StringResource,
    summary: StringResource? = null,
) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, count = 3),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary) },
        supportingContent = summary?.let { { Text(stringResource(it)) } },
    ) { Text(stringResource(title)) }
}

/** The providers the account can be entered with; one that is not linked yet can be. */
@Composable
internal fun WaysIn(
    providers: List<AccountProvider>,
    linked: Set<AccountProvider>,
    task: AccountTask?,
    onLink: (AccountProvider) -> Unit,
) {
    SettingsCategory(stringResource(Res.string.account_ways))
    providers.forEachIndexed { index, provider ->
        val shapes = ListItemDefaults.segmentedShapes(index, providers.size)
        val logo: @Composable () -> Unit = { ProviderLogo(provider, MaterialTheme.colorScheme.onSurface) }
        if (provider in linked) {
            SegmentedListItem(
                shapes = shapes,
                colors = settingsItemColors(),
                verticalAlignment = Alignment.CenterVertically,
                leadingContent = logo,
                trailingContent = { Linked() },
            ) { Text(provider.brand) }
        } else {
            SegmentedListItem(
                onClick = { onLink(provider) },
                shapes = shapes,
                enabled = task == null,
                colors = settingsItemColors(),
                verticalAlignment = Alignment.CenterVertically,
                leadingContent = logo,
                trailingContent = {
                    Text(stringResource(Res.string.account_link), style = MaterialTheme.typography.titleSmallEmphasized)
                },
            ) { Text(provider.brand) }
        }
    }
}

@Composable
private fun Linked() {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(18.dp))
        Text(stringResource(Res.string.account_linked), style = MaterialTheme.typography.titleSmall)
    }
}

/** A brand is written as its owner writes it. */
private val AccountProvider.brand: String
    get() =
        when (this) {
            AccountProvider.APPLE -> "Apple"
            AccountProvider.GOOGLE -> "Google"
        }

@Composable
internal fun AccountCategory() = SettingsCategory(stringResource(Res.string.account_section))

@Composable
internal fun SignOutRow(
    alone: Boolean,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(0, if (alone) 1 else 2),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = {
            Icon(
                painterResource(Res.drawable.ic_sign_out),
                null,
                Modifier.mirroredInRtl(),
                tint = MaterialTheme.colorScheme.primary,
            )
        },
    ) { Text(stringResource(Res.string.account_sign_out)) }
}

@Composable
internal fun DeleteRow(onClick: () -> Unit) {
    val red = MaterialTheme.colorScheme.error
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(1, 2),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { Icon(painterResource(Res.drawable.ic_delete), null, tint = red) },
        supportingContent = { Text(stringResource(Res.string.account_delete_summary)) },
    ) { Text(stringResource(Res.string.account_delete), color = red) }
}
