package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzPath
import com.haithamassoli.aywabayan.ui.designsystem.components.IconTile
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundRow
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_path_begin
import com.haithamassoli.aywabayan.ui.resources.hifz_path_begin_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_path_continue
import com.haithamassoli.aywabayan.ui.resources.hifz_path_continue_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_path_maintain
import com.haithamassoli.aywabayan.ui.resources.hifz_path_maintain_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_path_restore
import com.haithamassoli.aywabayan.ui.resources.hifz_path_restore_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_start_hint
import com.haithamassoli.aywabayan.ui.resources.hifz_start_title
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_refresh
import com.haithamassoli.aywabayan.ui.resources.ic_star
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** «أين أنت من الحفظ؟»: the one question everything else follows from. */
@Composable
internal fun StartScreen(
    onBack: () -> Unit,
    choose: (HifzPath) -> Unit,
) {
    HifzScaffold(stringResource(Res.string.hifz_title), onBack) {
        Text(
            stringResource(Res.string.hifz_start_title),
            Modifier.padding(top = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineMediumEmphasized,
        )
        Text(
            stringResource(Res.string.hifz_start_hint),
            Modifier.padding(bottom = 8.dp),
            color = AyWaBayanThemeTokens.colors.secondaryText,
            style = MaterialTheme.typography.bodyLarge,
        )
        for (start in Starts) {
            RoundRow(
                stringResource(start.title),
                stringResource(start.line),
                onClick = { choose(start.path) },
                leading = { IconTile(start.icon) },
            )
        }
    }
}

private class Start(
    val path: HifzPath,
    val title: StringResource,
    val line: StringResource,
    val icon: DrawableResource,
)

private val Starts =
    listOf(
        Start(HifzPath.BEGIN, Res.string.hifz_path_begin, Res.string.hifz_path_begin_hint, Res.drawable.ic_star),
        Start(
            HifzPath.CONTINUE,
            Res.string.hifz_path_continue,
            Res.string.hifz_path_continue_hint,
            Res.drawable.ic_add,
        ),
        Start(
            HifzPath.RESTORE,
            Res.string.hifz_path_restore,
            Res.string.hifz_path_restore_hint,
            Res.drawable.ic_refresh,
        ),
        Start(
            HifzPath.MAINTAIN,
            Res.string.hifz_path_maintain,
            Res.string.hifz_path_maintain_hint,
            Res.drawable.ic_menu_book,
        ),
    )
