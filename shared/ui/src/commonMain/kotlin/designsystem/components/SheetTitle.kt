package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape

// How every sheet of the app is closed: pulled down, by the handle over its title or by any other part, or with a tap
// beside it or Back. What a sheet changes is changed as it is chosen, or at the latest as it closes, whichever way (the
// method and the minutes of the prayers), so it has no «تم» and no ✕; only a draft (a note, a new bookmark) has «حفظ» and
// «إلغاء».

/**
 * The first line of a sheet: [title] and what a sheet has beside it ([action]). For a sheet whose body has its own
 * margins; the study sheets have a header of another colour (`SheetHeader`).
 *
 * @param start before the title: the arrow back from an inner page.
 */
@Composable
internal fun SheetTitle(
    title: String,
    modifier: Modifier = Modifier,
    start: @Composable () -> Unit = {},
    action: @Composable () -> Unit = {},
) {
    // As high as a button, so that the title stays where it is when an inner page puts its arrow beside it.
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        start()
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        action()
    }
}

/**
 * A sheet's drag handle. Smaller than Material's, whose 48 dp are an empty line over the title of each sheet, and
 * smaller again on a phone on its side, where every line of height counts.
 */
@Composable
internal fun SheetDragHandle() {
    val sideways = LocalWindowShape.current.sideways
    SheetHandle(
        if (sideways) Modifier.padding(top = 6.dp, bottom = 2.dp) else Modifier.padding(top = 10.dp, bottom = 6.dp),
    )
}

/** The line of [SheetDragHandle], for a header that draws it over its own colour. */
@Composable
internal fun SheetHandle(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width = 32.dp, height = 4.dp)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA), CircleShape),
    )
}

private const val HANDLE_ALPHA = 0.4f
