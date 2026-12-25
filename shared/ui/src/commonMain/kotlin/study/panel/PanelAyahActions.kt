package com.haithamassoli.aywabayan.ui.study.panel

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkSlot
import com.haithamassoli.aywabayan.ui.bookmarks.fullTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.largeText
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.bookmark
import com.haithamassoli.aywabayan.ui.designsystem.theme.legibleOn
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark_outline
import com.haithamassoli.aywabayan.ui.resources.ic_more_horiz
import com.haithamassoli.aywabayan.ui.resources.study_quick_bookmark_place
import com.haithamassoli.aywabayan.ui.resources.study_quick_bookmark_remove
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_mode_ayah_actions
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the word study panel offers for the ayah it shows: one bookmark to place or lift in a tap, and the way into
 * the ayah's actions (the sheet a long press on its number opens).
 *
 * @param bookmark the bookmark the button places, `null` while the bookmarks load or when there are none.
 * @param bookmarked whether [bookmark] marks this ayah itself (not one of its tafsirs).
 * @param canToggle the bookmarks of this ayah have loaded: after a step to the next ayah [bookmark] still shows the
 *   last ayah's state for a moment, and a tap then would decide from it.
 */
internal class PanelAyahActions(
    val bookmark: BookmarkSlot?,
    val bookmarked: Boolean,
    val canToggle: Boolean,
    val onToggleBookmark: () -> Unit,
    val onOpen: () -> Unit,
)

/**
 * The ayah's buttons in the panel's header, in الكلمة and الآية: the bookmark toggle and «خيارات الآية».
 *
 * A reader studying a word could reach none of the ayah's own actions before: they had to close the panel and find
 * the ayah's small number on the page. The bookmark stands on its own because it is the action used most, and it keeps
 * the panel open (unlike the ayah sheet, the reader is in the middle of studying). The other button names itself in
 * words, as an icon alone would not say what it opens; only with large text is it ⋯, which leaves the title its room.
 *
 * The toggle shows the bookmark's own colour in both states, so the reader knows which bookmark a tap moves:
 * outlined while it is elsewhere, filled on its tonal swatch once it marks this ayah. Its shape morphs between the
 * two (Material 3 Expressive toggle shapes).
 */
@Composable
internal fun PanelAyahButtons(actions: PanelAyahActions) {
    actions.bookmark?.let { BookmarkToggle(it, actions.bookmarked, actions.canToggle, actions.onToggleBookmark) }
    val label = stringResource(Res.string.study_tafsir_mode_ayah_actions)
    if (largeText) {
        IconButton(onClick = actions.onOpen, shapes = IconButtonDefaults.shapes()) {
            Icon(painterResource(Res.drawable.ic_more_horiz), label, tint = AyWaBayanThemeTokens.colors.tint)
        }
        return
    }
    TextButton(
        onClick = actions.onOpen,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.textButtonColors(contentColor = AyWaBayanThemeTokens.colors.tint),
    ) {
        Text(
            label,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun BookmarkToggle(
    bookmark: BookmarkSlot,
    bookmarked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    val swatch = colors.bookmark(bookmark.color)
    val name = bookmark.fullTitle()
    FilledTonalIconToggleButton(
        checked = bookmarked,
        onCheckedChange = { onToggle() },
        enabled = enabled,
        shapes = IconButtonDefaults.toggleableShapes(),
        colors =
            IconButtonDefaults.filledTonalIconToggleButtonColors(
                containerColor = colors.controlFill,
                contentColor = swatch.icon.legibleOn(colors.controlFill),
                checkedContainerColor = swatch.selection,
                checkedContentColor = swatch.icon.legibleOn(swatch.selection),
            ),
    ) {
        Icon(
            painter = painterResource(if (bookmarked) Res.drawable.ic_bookmark else Res.drawable.ic_bookmark_outline),
            contentDescription =
                stringResource(
                    if (bookmarked) Res.string.study_quick_bookmark_remove else Res.string.study_quick_bookmark_place,
                    name,
                ),
        )
    }
}
