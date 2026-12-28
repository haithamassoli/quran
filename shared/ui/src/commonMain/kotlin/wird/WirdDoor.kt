package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.core.wird.WirdStand
import com.haithamassoli.aywabayan.core.wird.WirdState
import com.haithamassoli.aywabayan.ui.designsystem.LargestFirst
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.designsystem.components.LabelledOnLongPress
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.hifz.counted
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.wird_done_thanks
import com.haithamassoli.aywabayan.ui.resources.wird_done_today
import com.haithamassoli.aywabayan.ui.resources.wird_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The way to «وردي» from the reader's bars, with how far today is. */
internal class WirdDoor(
    val stand: State<WirdStand?>,
    val open: () -> Unit,
)

@Composable
internal fun rememberWirdDoor(open: () -> Unit): WirdDoor {
    val counter = koinInject<WirdCounter>()
    val stand = counter.main.collectAsStateWithLifecycle()
    return remember(stand, open) { WirdDoor(stand, open) }
}

/** A small ring around what was read today. Nothing for who has no wird: the bars are for the page. */
@Composable
internal fun WirdChip(door: WirdDoor) {
    val stand = door.stand.value ?: return
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(Res.string.wird_title)
    val amount = counted(stand.value, formsOf(stand.pages))
    LabelledOnLongPress(name) {
        IconButton(
            onClick = door.open,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.semantics { contentDescription = "$name، $amount" },
        ) {
            SmallRing(stand.share, 34.dp, 4.dp) {
                if (stand.state == WirdState.DONE) {
                    Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(18.dp), tint = scheme.primary)
                } else {
                    val style = MaterialTheme.typography.labelMediumEmphasized
                    Text(
                        stand.value.toArabicIndicDigits(),
                        Modifier.widthIn(max = 22.dp),
                        color = AyWaBayanThemeTokens.colors.text,
                        style = style,
                        maxLines = 1,
                        // The ring does not grow with the text of the system.
                        autoSize = LargestFirst(smallest = 8.sp, largest = style.fontSize),
                    )
                }
            }
        }
    }
}

/** Says once, over the page, that the day's portion is done. */
@Composable
internal fun WirdDoneNotice() {
    val counter = koinInject<WirdCounter>()
    val notices = LocalNotices.current
    val done = stringResource(Res.string.wird_done_today)
    val thanks = stringResource(Res.string.wird_done_thanks)
    LaunchedEffect(counter, notices, done, thanks) { counter.finished.collect { notices?.celebrate(done, thanks) } }
}
