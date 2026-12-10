package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.RevelationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.revelation_madinah
import com.haithamassoli.aywabayan.ui.resources.revelation_makkah
import org.jetbrains.compose.resources.stringResource

/** «مكية» / «مدنية». */
@Composable
internal fun RevelationPlace.localizedLabel(): String =
    stringResource(
        when (this) {
            RevelationPlace.MAKKAH -> Res.string.revelation_makkah
            RevelationPlace.MADINAH -> Res.string.revelation_madinah
        },
    )
