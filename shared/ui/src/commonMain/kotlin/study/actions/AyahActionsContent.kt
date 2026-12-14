package com.haithamassoli.aywabayan.ui.study.actions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import com.haithamassoli.aywabayan.ui.designsystem.components.BackButton
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.CardRow
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.fadesInOn
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.bookmark_new
import com.haithamassoli.aywabayan.ui.resources.bookmark_other
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_study_library
import com.haithamassoli.aywabayan.ui.resources.ic_study_share
import com.haithamassoli.aywabayan.ui.resources.listening_from_here
import com.haithamassoli.aywabayan.ui.resources.study_library
import com.haithamassoli.aywabayan.ui.resources.study_library_subtitle
import com.haithamassoli.aywabayan.ui.resources.study_share
import com.haithamassoli.aywabayan.ui.saved.SavedActions
import com.haithamassoli.aywabayan.ui.study.AyahActionsSheet
import com.haithamassoli.aywabayan.ui.study.SheetHeader
import com.haithamassoli.aywabayan.ui.study.rememberStudyText
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The body of [AyahActionsSheet]: header with share, the bookmark card, then the library card.
 *
 * As in the Ayah app, the bookmark card offers the bookmark placed last («الفاصل الأصفر») and «فاصل آخر…», which
 * turns the sheet into the list of every bookmark, with a back arrow in the header. Tapping a bookmark places it
 * on the ayah (or takes it off when it marks this ayah already) through [onToggleBookmark]. The list ends with
 * «فاصل جديد…», which names and colours a new bookmark in [BookmarkDialog] and places it through [onCreateBookmark].
 */
@Composable
internal fun AyahActionsContent(
    state: AyahActionsUiState,
    onToggleBookmark: (id: Long) -> Unit,
    onCreateBookmark: (name: String, color: BookmarkColor) -> Unit,
    onShare: (String) -> Unit,
    onListen: (() -> Unit)?,
    onOpenLibrary: () -> Unit,
) {
    var allBookmarks by rememberSaveable(state.ayah) { mutableStateOf(false) }
    var creating by rememberSaveable(state.ayah) { mutableStateOf(false) }
    AyahActionsHeader(
        state = state,
        onBack = if (allBookmarks) ({ allBookmarks = false }) else null,
        onShare = onShare,
    )
    Column(
        modifier =
            Modifier
                .fadesInOn(allBookmarks)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp)
                .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val bookmarks = state.bookmarks
        when {
            allBookmarks && bookmarks != null -> {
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

            else -> {
                if (bookmarks != null) {
                    GroupedCard { QuickBookmarkRows(bookmarks, onToggleBookmark, onOther = { allBookmarks = true }) }
                }
                if (onListen != null) {
                    GroupedCard {
                        CardRow(
                            icon = painterResource(Res.drawable.ic_headphones),
                            title = stringResource(Res.string.listening_from_here),
                            onClick = onListen,
                        )
                    }
                }
                SavedActions(state.ayah)
                GroupedCard { LibraryRows(state.tafsirPreview, onOpenLibrary) }
            }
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

@Composable
private fun AyahActionsHeader(
    state: AyahActionsUiState,
    onBack: (() -> Unit)?,
    onShare: (String) -> Unit,
) {
    val tint = AyWaBayanThemeTokens.colors.tint
    SheetHeader(
        title = {
            if (onBack != null) BackButton(onClick = onBack, tint = tint)
            Text(
                text = state.ayah.arabicReference(),
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = AyWaBayanThemeTokens.colors.text,
            )
        },
        actions = {
            val text = state.ayahText
            IconButton(
                onClick = { if (text != null) onShare(ayahShareText(text, state.ayah)) },
                enabled = text != null,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_study_share),
                    contentDescription = stringResource(Res.string.study_share),
                    tint = tint,
                )
            }
        },
    )
}

/** «المكتبة» and, below it, the first lines of المختصر as a teaser for the tafsir screen. */
@Composable
private fun LibraryRows(
    preview: TafsirEntry?,
    onOpenLibrary: () -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    CardRow(
        icon = painterResource(Res.drawable.ic_study_library),
        title = stringResource(Res.string.study_library),
        subtitle = stringResource(Res.string.study_library_subtitle),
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
