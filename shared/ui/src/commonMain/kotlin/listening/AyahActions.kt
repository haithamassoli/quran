package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.CardRow
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.ic_repeat
import com.haithamassoli.aywabayan.ui.resources.ic_study_play
import com.haithamassoli.aywabayan.ui.resources.listening_from_here
import com.haithamassoli.aywabayan.ui.resources.listening_repeat_ayah
import com.haithamassoli.aywabayan.ui.resources.study_ayah_tafsir
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * What a long press on an ayah of the list offers.
 *
 * @param repeat null for an excerpt, which has nothing to repeat.
 */
@Composable
internal fun AyahActions(
    ayah: AyahKey,
    listen: () -> Unit,
    repeat: (() -> Unit)?,
    openTafsir: () -> Unit,
    dismiss: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val leaving = { act: () -> Unit ->
        {
            dismiss()
            act()
        }
    }
    ModalSheet(
        dismiss,
        containerColor = colors.groupedBackground,
        // Said outright: the default follows the container only for a colour of the scheme.
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = colors.dialogScrim,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            SheetTitle(ayah.arabicReference(), Modifier.padding(horizontal = 18.dp))
            GroupedCard {
                CardRow(
                    painterResource(Res.drawable.ic_study_play),
                    stringResource(Res.string.listening_from_here),
                    leaving(listen),
                )
                if (repeat != null) {
                    CardDivider()
                    CardRow(
                        painterResource(Res.drawable.ic_repeat),
                        stringResource(Res.string.listening_repeat_ayah),
                        leaving(repeat),
                    )
                }
                CardDivider()
                CardRow(
                    painterResource(Res.drawable.ic_reader_tafsir),
                    stringResource(Res.string.study_ayah_tafsir),
                    leaving(openTafsir),
                )
            }
        }
    }
}
