package io.github.haithamassoli44.quran.ui.study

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
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkColor
import io.github.haithamassoli44.quran.ui.bookmarks.BookmarkActionRow
import io.github.haithamassoli44.quran.ui.bookmarks.BookmarkRow
import io.github.haithamassoli44.quran.ui.bookmarks.BookmarkSlot
import io.github.haithamassoli44.quran.ui.bookmarks.fullName
import io.github.haithamassoli44.quran.ui.bookmarks.label
import io.github.haithamassoli44.quran.ui.bookmarks.lastUsedColor
import io.github.haithamassoli44.quran.ui.components.BackButton
import io.github.haithamassoli44.quran.ui.components.isArabicUi
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.bookmark_other
import io.github.haithamassoli44.quran.ui.resources.ic_study_library
import io.github.haithamassoli44.quran.ui.resources.ic_study_share
import io.github.haithamassoli44.quran.ui.resources.study_library
import io.github.haithamassoli44.quran.ui.resources.study_library_subtitle
import io.github.haithamassoli44.quran.ui.resources.study_share
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The body of [AyahActionsSheet]: header with share, the bookmark card, then the library card.
 *
 * As in the Ayah app, the bookmark card offers the colour placed last («الفاصل الأصفر») and «فاصل آخر…», which
 * turns the sheet into the list of every colour, with a back arrow in the header. Tapping a colour places it on
 * the ayah (or removes it when it marks this ayah already) through [onToggleBookmark].
 */
@Composable
internal fun AyahActionsContent(
    state: AyahActionsUiState,
    onToggleBookmark: (BookmarkColor) -> Unit,
    onShare: (String) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    var allBookmarks by rememberSaveable(state.ayah) { mutableStateOf(false) }
    AyahActionsHeader(
        state = state,
        arabic = isArabicUi(),
        onBack = if (allBookmarks) ({ allBookmarks = false }) else null,
        onShare = onShare,
    )
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val bookmarks = state.bookmarks
        when {
            allBookmarks && bookmarks != null -> {
                GroupedCard {
                    bookmarks.forEach { slot ->
                        BookmarkRow(
                            slot = slot,
                            title = stringResource(slot.color.label),
                            onClick = { onToggleBookmark(slot.color) },
                        )
                    }
                }
            }

            else -> {
                if (bookmarks != null) {
                    GroupedCard { QuickBookmarkRows(bookmarks, onToggleBookmark, onOther = { allBookmarks = true }) }
                }
                GroupedCard { LibraryRows(state.tafsirPreview, onOpenLibrary) }
            }
        }
    }
}

/** The colour placed last, ready to move onto this ayah in one tap, and «فاصل آخر…» for the others. */
@Composable
private fun QuickBookmarkRows(
    bookmarks: List<BookmarkSlot>,
    onToggleBookmark: (BookmarkColor) -> Unit,
    onOther: () -> Unit,
) {
    val quick = bookmarks.first { it.color == bookmarks.lastUsedColor() }
    BookmarkRow(slot = quick, title = stringResource(quick.color.fullName), onClick = { onToggleBookmark(quick.color) })
    BookmarkActionRow(title = stringResource(Res.string.bookmark_other), onClick = onOther)
}

@Composable
private fun AyahActionsHeader(
    state: AyahActionsUiState,
    arabic: Boolean,
    onBack: (() -> Unit)?,
    onShare: (String) -> Unit,
) {
    val tint = QuranThemeTokens.colors.tint
    SheetHeader(
        title = {
            if (onBack != null) BackButton(onClick = onBack, tint = tint)
            Text(
                text = state.ayah.reference(arabic),
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = QuranThemeTokens.colors.text,
            )
        },
        actions = {
            val text = state.ayahText
            IconButton(onClick = {
                if (text !=
                    null
                ) {
                    onShare(ayahShareText(text, state.ayah))
                }
            }, enabled = text != null) {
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
    val colors = QuranThemeTokens.colors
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
