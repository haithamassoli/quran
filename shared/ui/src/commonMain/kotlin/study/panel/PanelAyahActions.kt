package com.haithamassoli.aywabayan.ui.study.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkSlot
import com.haithamassoli.aywabayan.ui.bookmarks.fullTitle
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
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
 * The caption of الكلمة and الآية: the reference of [ayah] at the start, then the bookmark toggle and «خيارات الآية».
 *
 * A reader studying a word could reach none of the ayah's own actions before: they had to close the panel and find
 * the ayah's small number on the page. The bookmark sits beside the reference because it is the action used most,
 * and it keeps the panel open (unlike the ayah sheet, the reader is in the middle of studying). The button names
 * itself in words, as an icon alone would not say what it opens.
 *
 * The toggle shows the bookmark's own colour in both states, so the reader knows which bookmark a tap moves:
 * outlined while it is elsewhere, filled on its tonal swatch once it marks this ayah. Its shape morphs between the
 * two (Material 3 Expressive toggle shapes).
 */
@Composable
internal fun PanelAyahBar(
    ayah: AyahKey,
    actions: PanelAyahActions,
    modifier: Modifier = Modifier,
) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 20.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = ayah.arabicReference(),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions.bookmark?.let { BookmarkToggle(it, actions.bookmarked, actions.canToggle, actions.onToggleBookmark) }
        FilledTonalButton(
            onClick = actions.onOpen,
            shapes = ButtonDefaults.shapes(),
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.tintHighlight,
                    contentColor = colors.tint,
                ),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            Icon(painterResource(Res.drawable.ic_more_horiz), contentDescription = null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(Res.string.study_tafsir_mode_ayah_actions),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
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
