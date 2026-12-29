package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.settings.SettingsSection
import com.haithamassoli.aywabayan.data.account.AccountRepository
import com.haithamassoli.aywabayan.data.account.AccountState
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.IconTile
import com.haithamassoli.aywabayan.ui.designsystem.components.JoinedRows
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.navigation.AppShortcuts
import com.haithamassoli.aywabayan.ui.navigation.ClosedByAppShortcut
import com.haithamassoli.aywabayan.ui.navigation.HifzRoute
import com.haithamassoli.aywabayan.ui.navigation.Route
import com.haithamassoli.aywabayan.ui.navigation.SettingsRoute
import com.haithamassoli.aywabayan.ui.navigation.WirdRoute
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.account_title
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_cloud
import com.haithamassoli.aywabayan.ui.resources.ic_hifz
import com.haithamassoli.aywabayan.ui.resources.ic_wird
import com.haithamassoli.aywabayan.ui.resources.news_account
import com.haithamassoli.aywabayan.ui.resources.news_hifz
import com.haithamassoli.aywabayan.ui.resources.news_title
import com.haithamassoli.aywabayan.ui.resources.news_tools
import com.haithamassoli.aywabayan.ui.resources.news_tools_title
import com.haithamassoli.aywabayan.ui.resources.news_wird
import com.haithamassoli.aywabayan.ui.resources.wird_title
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNot
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds

/**
 * «ما الجديد»: what came since the reader's last version, once, for one who finished the tour before it was there. A
 * new reader has met it all in the tour.
 */
internal object News {
    /** Raised, with the rows of [NewsSheet] changed, by a version whose news is worth stopping a reader for. */
    const val EDITION = 2
}

/** One line of the news: what came, and the screen it is on, or `null` where the line says where to look. */
private class NewsItem(
    val title: StringResource,
    val line: StringResource,
    val icon: DrawableResource,
    val route: Route?,
)

/**
 * Shows the news over the mushaf at a launch, when they are [due]. A launch that leads somewhere else (a shortcut, a
 * widget, an address, the listening screen left open) is not stopped: they wait for the next one. So do they after a
 * memorization left open, which [due] already counts.
 *
 * @param atMushaf no other screen is over the reader.
 * @param onClose the reader closed them or followed one: they never show again.
 */
@Composable
internal fun NewsEffect(
    due: Boolean,
    atMushaf: () -> Boolean,
    onClose: () -> Unit,
    onOpen: (Route) -> Unit,
) {
    if (!due) return
    var shown by rememberSaveable { mutableStateOf(false) }
    var decided by rememberSaveable { mutableStateOf(false) }
    // Read while composing: the effect that takes the request may consume it before one here has looked.
    var led by rememberSaveable { mutableStateOf(AppShortcuts.request.value != null) }
    val isAtMushaf by rememberUpdatedState(atMushaf)
    // Taken elsewhere with them open, from a widget, a notification or a link: they would cover where it leads.
    ClosedByAppShortcut {
        led = true
        shown = false
    }
    LaunchedEffect(Unit) {
        snapshotFlow { isAtMushaf() }.filterNot { it }.collect { shown = false }
    }
    LaunchedEffect(Unit) {
        if (decided) return@LaunchedEffect
        // The page first, so that the reader sees where they are; and iOS hands over a link just after the launch.
        delay(PageFirst)
        decided = true
        shown = !led && isAtMushaf()
    }
    if (shown) {
        val close = {
            shown = false
            onClose()
        }
        NewsSheet(
            onClose = close,
            onOpen = { route ->
                close()
                onOpen(route)
            },
        )
    }
}

@Composable
private fun NewsSheet(
    onClose: () -> Unit,
    onOpen: (Route) -> Unit,
    accounts: AccountRepository = koinInject(),
    settings: SettingsRepository = koinInject(),
) {
    val account by accounts.state.collectAsStateWithLifecycle()
    val seen by settings.newsSeen.collectAsStateWithLifecycle(null)
    val items =
        when {
            seen == null -> return

            // What the first edition told is not news a second time.
            seen != 0 -> listOf(MovedItem)

            // Not to a reader who has an account, nor in a build without a server for one.
            account == AccountState.SignedOut -> Items + AccountItem

            else -> Items
        }
    ModalSheet(
        onDismiss = onClose,
        containerColor = AyWaBayanThemeTokens.colors.groupedBackground,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = AyWaBayanThemeTokens.colors.dialogScrim,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetTitle(stringResource(Res.string.news_title), Modifier.padding(horizontal = 4.dp))
            JoinedRows(items) { item, shape ->
                RoundRow(
                    stringResource(item.title),
                    stringResource(item.line),
                    onClick = item.route?.let { route -> { onOpen(route) } },
                    shape = shape,
                    leading = { IconTile(item.icon) },
                )
            }
        }
    }
}

private val Items =
    listOf(
        NewsItem(Res.string.wird_title, Res.string.news_wird, Res.drawable.ic_wird, WirdRoute()),
        NewsItem(Res.string.hifz_title, Res.string.news_hifz, Res.drawable.ic_hifz, HifzRoute()),
    )

/** «حفظي» and «وردي» left the menu of the modes, where a reader of the first edition learnt to open them. */
private val MovedItem = NewsItem(Res.string.news_tools_title, Res.string.news_tools, Res.drawable.ic_hifz, null)
private val AccountItem =
    NewsItem(
        Res.string.account_title,
        Res.string.news_account,
        Res.drawable.ic_cloud,
        SettingsRoute(SettingsSection.ACCOUNT.name),
    )
private val PageFirst = 700.milliseconds
