package com.haithamassoli.aywabayan.ui.study.actions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.haithamassoli.aywabayan.core.study.TafsirEntry
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkColor
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkActionRow
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkDialog
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkRow
import com.haithamassoli.aywabayan.ui.bookmarks.BookmarkSlot
import com.haithamassoli.aywabayan.ui.bookmarks.fullTitle
import com.haithamassoli.aywabayan.ui.bookmarks.lastUsed
import com.haithamassoli.aywabayan.ui.bookmarks.title
import com.haithamassoli.aywabayan.ui.bookmarks.unusedColor
import com.haithamassoli.aywabayan.ui.designsystem.components.ActionTile
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.CardRow
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetColumns
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.components.sheetBodyPadding
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.action_back
import com.haithamassoli.aywabayan.ui.resources.bookmark_new
import com.haithamassoli.aywabayan.ui.resources.bookmark_other
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_copy
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_similar
import com.haithamassoli.aywabayan.ui.resources.ic_study_library
import com.haithamassoli.aywabayan.ui.resources.ic_study_share
import com.haithamassoli.aywabayan.ui.resources.listening_from_here
import com.haithamassoli.aywabayan.ui.resources.listening_listen
import com.haithamassoli.aywabayan.ui.resources.practice_similar
import com.haithamassoli.aywabayan.ui.resources.study_ayah_tafsir
import com.haithamassoli.aywabayan.ui.resources.study_back_to_word
import com.haithamassoli.aywabayan.ui.resources.study_copy_ayah
import com.haithamassoli.aywabayan.ui.resources.study_share
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_copy
import com.haithamassoli.aywabayan.ui.resources.tafsir_mark_heading
import com.haithamassoli.aywabayan.ui.saved.SavedActions
import com.haithamassoli.aywabayan.ui.study.AyahActionsSheet
import com.haithamassoli.aywabayan.ui.study.SheetHeader
import com.haithamassoli.aywabayan.ui.study.SheetHeaderTitle
import com.haithamassoli.aywabayan.ui.study.rememberStudyText
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The body of [AyahActionsSheet]: header with share (which opens the share page), the bookmark card, a row of tiles
 * («استمع»، «المفضلة»، «ملاحظة»), then the «تفسير الآية» card.
 *
 * As in the Ayah app, the bookmark card offers the bookmark placed last («الفاصل الأصفر») and «فاصل آخر…», which
 * turns the sheet into the list of every bookmark, with a back arrow in the header. Tapping a bookmark places it
 * on the ayah (or takes it off when it marks this ayah already) through [onToggleBookmark]. The list ends with
 * «فاصل جديد…», which names and colours a new bookmark in [BookmarkDialog] and places it through [onCreateBookmark].
 *
 * @param onSimilar «المتشابهات»; null for an ayah without any. It comes last: the first time, the table is read only as
 *   the sheet opens, and the row must not push the others away.
 * @param onBack back to the word study panel, when the actions were opened from it; the list of every bookmark
 *   goes back to these actions first.
 */
@Composable
internal fun AyahActionsContent(
    state: AyahActionsUiState,
    onToggleBookmark: (id: Long) -> Unit,
    onCreateBookmark: (name: String, color: BookmarkColor) -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onListen: (() -> Unit)?,
    onSimilar: (() -> Unit)?,
    onOpenLibrary: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    var allBookmarks by rememberSaveable(state.ayah) { mutableStateOf(false) }
    AyahActionsTop(
        state = state,
        inList = allBookmarks,
        closeList = { allBookmarks = false },
        onBack = onBack,
        onShare = onShare,
        onCopy = onCopy,
    )
    val bookmarks = state.bookmarks
    // Around each scroll's content: clear of the header above and of the navigation bar below.
    val inside = sheetBodyPadding()
    if (allBookmarks && bookmarks != null) {
        AllBookmarksPage(bookmarks, onToggleBookmark, onCreateBookmark, inside, Modifier.fadesInOn(allBookmarks))
    } else {
        // On a phone on its side, the bookmarks on the right, and the rest (listening, favorite, note, tafsir) on the
        // left: every action above the fold.
        SheetColumns(
            gap = 16.dp,
            modifier = Modifier.fadesInOn(allBookmarks),
            columnGap = 0.dp,
            columnPadding = inside,
            first = {
                if (bookmarks != null) {
                    GroupedCard { QuickBookmarkRows(bookmarks, onToggleBookmark, onOther = { allBookmarks = true }) }
                }
            },
            second = {
                val listen =
                    onListen?.let {
                        ActionTile(
                            icon = Res.drawable.ic_headphones,
                            label = stringResource(Res.string.listening_listen),
                            description = stringResource(Res.string.listening_from_here),
                            onClick = it,
                        )
                    }
                SavedActions(state.ayah, before = listen)
                GroupedCard { LibraryRows(state.tafsirPreview, onOpenLibrary) }
                if (onSimilar != null) {
                    GroupedCard {
                        CardRow(
                            icon = painterResource(Res.drawable.ic_similar),
                            title = stringResource(Res.string.practice_similar),
                            onClick = onSimilar,
                        )
                    }
                }
            },
        )
    }
}

/**
 * The actions of one tafsir of an ayah (or of its i'rab or occasions of revelation): the same bookmark card as the
 * ayah's sheet, placing the bookmark on the tafsir ([onToggleBookmark]), its own star and note ([SavedActions]), and
 * «نسخ النص» ([onCopy]). [title] names the tafsir in the header, after which the ayah is named. With
 * [allBookmarksFirst] (the bookmark button of the tafsir screen) the sheet opens on the list of every bookmark.
 */
@Composable
internal fun TafsirActionsContent(
    state: AyahActionsUiState,
    source: String,
    title: String,
    allBookmarksFirst: Boolean,
    onToggleBookmark: (id: Long) -> Unit,
    onCreateBookmark: (name: String, color: BookmarkColor) -> Unit,
    onCopy: () -> Unit,
) {
    var allBookmarks by rememberSaveable(state.ayah, source) { mutableStateOf(allBookmarksFirst) }
    AyahActionsHeader(
        title = stringResource(Res.string.tafsir_mark_heading, title, state.ayah.arabicReference()),
        onBack = if (allBookmarks && !allBookmarksFirst) ({ allBookmarks = false }) else null,
    ) {}
    val bookmarks = state.bookmarks
    val inside = sheetBodyPadding()
    if (allBookmarks && bookmarks != null) {
        AllBookmarksPage(bookmarks, onToggleBookmark, onCreateBookmark, inside, Modifier.fadesInOn(allBookmarks))
    } else if (!allBookmarks) {
        // As the ayah's own actions: the bookmarks on the right, the favorite, the note and the copy on the left.
        SheetColumns(
            gap = 16.dp,
            modifier = Modifier.fadesInOn(allBookmarks),
            columnGap = 0.dp,
            columnPadding = inside,
            first = {
                if (bookmarks != null) {
                    GroupedCard { QuickBookmarkRows(bookmarks, onToggleBookmark, onOther = { allBookmarks = true }) }
                }
            },
            second = {
                val copy = stringResource(Res.string.tafsir_mark_copy)
                SavedActions(
                    state.ayah,
                    source,
                    title,
                    after = ActionTile(Res.drawable.ic_copy, copy, copy) { onCopy() },
                )
            },
        )
    }
}

/** The list of every bookmark in the actions' place, scrolling [inside] the sheet, and the dialog of a new one. */
@Composable
private fun AllBookmarksPage(
    bookmarks: List<BookmarkSlot>,
    onToggleBookmark: (id: Long) -> Unit,
    onCreateBookmark: (name: String, color: BookmarkColor) -> Unit,
    inside: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(inside),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        GroupedCard { AllBookmarkRows(bookmarks, onToggleBookmark, onNew = { creating = true }) }
        if (creating) {
            BookmarkDialog(
                slot = null,
                newColor = bookmarks.unusedColor(),
                onSave = { name, color ->
                    creating = false
                    onCreateBookmark(name, color)
                },
                onDismiss = { creating = false },
            )
        }
    }
}

/** Every bookmark, and «فاصل جديد…» after them. */
@Composable
private fun AllBookmarkRows(
    bookmarks: List<BookmarkSlot>,
    onToggle: (Long) -> Unit,
    onNew: () -> Unit,
) {
    bookmarks.forEach { slot ->
        BookmarkRow(slot = slot, title = slot.title(), onClick = { onToggle(slot.id) })
    }
    BookmarkActionRow(
        title = stringResource(Res.string.bookmark_new),
        onClick = onNew,
        icon = Res.drawable.ic_add,
    )
}

/** The bookmark placed last, ready to move onto this ayah in one tap, and «فاصل آخر…» for the others. */
@Composable
private fun QuickBookmarkRows(
    bookmarks: List<BookmarkSlot>,
    onToggleBookmark: (id: Long) -> Unit,
    onOther: () -> Unit,
) {
    val quick = bookmarks.lastUsed()
    if (quick != null) BookmarkRow(slot = quick, title = quick.fullTitle(), onClick = { onToggleBookmark(quick.id) })
    BookmarkActionRow(title = stringResource(Res.string.bookmark_other), onClick = onOther)
}

/**
 * The header of [AyahActionsContent]: the ayah, copy and share, and a back arrow out of the list of every bookmark
 * ([inList]) or, from the word study panel, back to it ([onBack]).
 */
@Composable
private fun AyahActionsTop(
    state: AyahActionsUiState,
    inList: Boolean,
    closeList: () -> Unit,
    onBack: (() -> Unit)?,
    onShare: () -> Unit,
    onCopy: () -> Unit,
) {
    // The system back gesture follows the arrow: out of the list first, then back to the word.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = inList,
        onBackCompleted = closeList,
    )
    AyahActionsHeader(
        title = state.ayah.arabicReference(),
        onBack = if (inList) closeList else onBack,
        // Out of the word study panel the arrow leaves the actions, not a list in them: it says where it leads.
        backLabel = stringResource(if (inList) Res.string.action_back else Res.string.study_back_to_word),
    ) {
        // Copies once the text is read, which is at once: the row of the pack is read with the sheet.
        if (state.ayahText != null) {
            HeaderAction(Res.drawable.ic_copy, stringResource(Res.string.study_copy_ayah), onCopy)
        }
        HeaderAction(Res.drawable.ic_study_share, stringResource(Res.string.study_share), onShare)
    }
}

@Composable
private fun AyahActionsHeader(
    title: String,
    onBack: (() -> Unit)?,
    backLabel: String = stringResource(Res.string.action_back),
    actions: @Composable RowScope.() -> Unit,
) {
    SheetHeader(
        title = {
            if (onBack != null) BackButton(onClick = onBack, tint = AyWaBayanThemeTokens.colors.tint, label = backLabel)
            SheetHeaderTitle(title, 22.sp, Modifier.weight(1f, fill = false))
        },
        actions = actions,
    )
}

/** An icon button of the sheet's header, in the tint. */
@Composable
private fun HeaderAction(
    icon: DrawableResource,
    label: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(painter = painterResource(icon), contentDescription = label, tint = AyWaBayanThemeTokens.colors.tint)
    }
}

/**
 * «تفسير الآية» and, below it, the first lines of المختصر as a teaser for the tafsir screen. The row names where it
 * leads: the word meanings its old subtitle promised are in the word study panel, not on that screen.
 */
@Composable
private fun LibraryRows(
    preview: TafsirEntry?,
    onOpenLibrary: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    CardRow(
        icon = painterResource(Res.drawable.ic_study_library),
        title = stringResource(Res.string.study_ayah_tafsir),
        onClick = onOpenLibrary,
    )
    if (preview == null) return
    CardDivider()
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenLibrary).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = preview.book.nameArabic,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.secondaryText,
        )
        Text(
            text = rememberStudyText(preview.text),
            fontSize = 16.sp,
            lineHeight = 28.sp,
            color = colors.text,
            maxLines = PREVIEW_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val PREVIEW_LINES = 3
