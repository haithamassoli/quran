package com.haithamassoli.aywabayan.ui.wird

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.ui.hifz.HifzScaffold
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.wird_title
import org.jetbrains.compose.resources.stringResource

/** «وردي». */
@Composable
internal fun WirdScreen(back: () -> Unit) {
    HifzScaffold(stringResource(Res.string.wird_title), back) {}
}
