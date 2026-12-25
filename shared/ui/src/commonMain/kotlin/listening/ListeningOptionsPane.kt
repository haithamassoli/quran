package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.study_close
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The same choices in the controls' pane of a two-pane window, in place of the controls: a sheet rising from the
 * bottom of the whole window would cross the fold, and the ayah stays in view beside it. Back closes it as it closes a
 * sheet, and a screen reader announces it as a pane of its own.
 */
@Composable
internal fun ListeningOptionsPane(
    sheet: ListeningSheet,
    state: ListeningState,
    controller: ListeningController,
    dismiss: () -> Unit,
    openDownloads: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val picker = rememberSurahPicking()
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        onBackCompleted = { if (picker.reciter == null) dismiss() else picker.back() },
    )
    val title = stringResource(sheet.title)
    Surface(
        modifier.semantics { paneTitle = title },
        shape = RoundedCornerShape(PaneCorner),
        color = AyWaBayanThemeTokens.colors.groupedBackground,
    ) {
        OptionsContent(
            sheet,
            state,
            controller,
            picker,
            dismiss,
            openDownloads,
            Modifier.padding(top = 12.dp, bottom = 16.dp),
            close = {
                // The room a button keeps around its icon would set the ✕ further in than the rows below it end.
                IconButton(dismiss, shapes = IconButtonDefaults.shapes(), modifier = Modifier.offset(x = 8.dp)) {
                    Icon(painterResource(Res.drawable.ic_study_close), stringResource(Res.string.study_close))
                }
            },
        )
    }
}

/** As round as the corners of a bottom sheet. */
private val PaneCorner = 28.dp
