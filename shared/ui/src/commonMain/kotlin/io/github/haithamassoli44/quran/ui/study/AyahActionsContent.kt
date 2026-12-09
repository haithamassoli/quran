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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.haithamassoli44.quran.core.study.TafsirEntry
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.ic_bookmark
import io.github.haithamassoli44.quran.ui.resources.ic_bookmark_border
import io.github.haithamassoli44.quran.ui.resources.ic_study_library
import io.github.haithamassoli44.quran.ui.resources.ic_study_share
import io.github.haithamassoli44.quran.ui.resources.ic_study_star
import io.github.haithamassoli44.quran.ui.resources.ic_study_star_outline
import io.github.haithamassoli44.quran.ui.resources.study_bookmark
import io.github.haithamassoli44.quran.ui.resources.study_bookmark_add
import io.github.haithamassoli44.quran.ui.resources.study_bookmark_location
import io.github.haithamassoli44.quran.ui.resources.study_library
import io.github.haithamassoli44.quran.ui.resources.study_library_subtitle
import io.github.haithamassoli44.quran.ui.resources.study_share
import io.github.haithamassoli44.quran.ui.resources.study_star
import io.github.haithamassoli44.quran.ui.resources.study_unstar
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The body of [AyahActionsSheet]: header with share and star, then the bookmark and library cards. */
@Composable
internal fun AyahActionsContent(
    state: AyahActionsUiState,
    onToggleBookmark: () -> Unit,
    onShare: (String) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val arabic = isArabicUi()
    AyahActionsHeader(state, arabic, onToggleBookmark, onShare)
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        GroupedCard { BookmarkRow(state, arabic, onToggleBookmark) }
        GroupedCard { LibraryRows(state.tafsirPreview, onOpenLibrary) }
    }
}

@Composable
private fun AyahActionsHeader(
    state: AyahActionsUiState,
    arabic: Boolean,
    onToggleBookmark: () -> Unit,
    onShare: (String) -> Unit,
) {
    val tint = QuranThemeTokens.colors.tint
    SheetHeader(
        title = {
            Text(
                text = state.ayah.reference(arabic),
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = QuranThemeTokens.colors.text,
            )
        },
        actions = {
            // No separate "starred" store exists yet, so the star mirrors the bookmark.
            IconButton(onClick = onToggleBookmark) {
                Icon(
                    painter =
                        painterResource(
                            if (state.isBookmarked) Res.drawable.ic_study_star else Res.drawable.ic_study_star_outline,
                        ),
                    contentDescription =
                        stringResource(
                            if (state.isBookmarked) Res.string.study_unstar else Res.string.study_star,
                        ),
                    tint = tint,
                )
            }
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

@Composable
private fun BookmarkRow(
    state: AyahActionsUiState,
    arabic: Boolean,
    onToggleBookmark: () -> Unit,
) {
    val colors = QuranThemeTokens.colors
    if (state.isBookmarked) {
        CardRow(
            icon = painterResource(Res.drawable.ic_bookmark),
            iconTint = colors.bookmarkRed.icon,
            title = stringResource(Res.string.study_bookmark),
            subtitle =
                state.page?.let { page ->
                    stringResource(
                        Res.string.study_bookmark_location,
                        state.ayah.reference(arabic),
                        formatCount(page, arabic),
                    )
                },
            onClick = onToggleBookmark,
        )
    } else {
        CardRow(
            icon = painterResource(Res.drawable.ic_bookmark_border),
            title = stringResource(Res.string.study_bookmark_add),
            onClick = onToggleBookmark,
        )
    }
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
