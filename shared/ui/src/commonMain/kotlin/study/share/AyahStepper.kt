package com.haithamassoli.aywabayan.ui.study.share

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.RepeatingStep
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.share_next_ayah
import com.haithamassoli.aywabayan.ui.resources.share_previous_ayah
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * One end of the range: its ayah number between a step back and a step on. Holding a step keeps stepping, so a
 * long range does not take a tap an ayah.
 */
@Composable
internal fun AyahStepper(
    label: StringResource,
    value: Int,
    ayahCount: Int,
    index: Int,
    change: (Int) -> Unit,
) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = index, count = 2),
        colors = settingsItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RepeatingStep(
                    Res.drawable.ic_remove,
                    stringResource(Res.string.share_previous_ayah),
                    enabled =
                        value > 1,
                ) {
                    change(value - 1)
                }
                Text(
                    value.toArabicIndicDigits(),
                    modifier = Modifier.widthIn(min = 48.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                RepeatingStep(
                    Res.drawable.ic_add,
                    stringResource(Res.string.share_next_ayah),
                    enabled =
                        value < ayahCount,
                ) {
                    change(value + 1)
                }
            }
        },
    ) {
        Text(stringResource(label))
    }
}
