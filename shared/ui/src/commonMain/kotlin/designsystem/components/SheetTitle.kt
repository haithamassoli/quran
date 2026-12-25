package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.study_close
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// How every sheet of the app is closed: one ✕ at the end of its title, whatever the sheet, and a handle that says it
// can be pulled down. What a sheet changes is changed as it is chosen, or at the latest as it closes, whichever way
// (the method and the minutes of the prayers), so there is no «تم» beside it; only a draft (a note, a new bookmark) has
// «حفظ» and «إلغاء» instead.

/** The ✕ at the end of a sheet's title. */
@Composable
internal fun SheetCloseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), modifier = modifier) {
        Icon(painterResource(Res.drawable.ic_study_close), stringResource(Res.string.study_close))
    }
}

/**
 * The first line of a sheet: [title], what a sheet has beside it ([action]), and ✕. For a sheet whose body has its own
 * margins; the study sheets have a header of another colour (`SheetHeader`) with the same ✕.
 *
 * @param start before the title: the arrow back from an inner page.
 */
@Composable
internal fun SheetTitle(
    title: String,
    close: () -> Unit,
    modifier: Modifier = Modifier,
    start: @Composable () -> Unit = {},
    action: @Composable () -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        start()
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        action()
        // The room a button keeps around its icon would set the ✕ further in than the rows below it end.
        SheetCloseButton(close, Modifier.offset(x = CloseOutset))
    }
}

private val CloseOutset = 8.dp

/**
 * A sheet's drag handle, or none on a phone on its side, where every line of height counts. The sheet still follows a
 * swipe down there. Smaller than Material's, whose 48 dp are an empty line over the title of each sheet.
 */
internal val sheetDragHandle: (@Composable () -> Unit)?
    @Composable get() =
        if (LocalWindowShape.current.sideways) null else ({ SheetHandle(Modifier.padding(top = 10.dp, bottom = 6.dp)) })

/** The room over a sheet's title where it has no handle ([sheetDragHandle]). */
internal val sheetTopRoom: Dp
    @Composable get() = if (LocalWindowShape.current.sideways) 12.dp else 0.dp

/** The line of [sheetDragHandle], for a header that draws it over its own colour. */
@Composable
internal fun SheetHandle(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width = 32.dp, height = 4.dp)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA), CircleShape),
    )
}

private const val HANDLE_ALPHA = 0.4f
