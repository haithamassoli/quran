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
import io.github.haithamassoli44.quran.ui.components.isArabicUi
import io.github.haithamassoli44.quran.ui.resources.Res
import io.github.haithamassoli44.quran.ui.resources.ic_study_library
import io.github.haithamassoli44.quran.ui.resources.ic_study_share
import io.github.haithamassoli44.quran.ui.resources.ic_study_star
import io.github.haithamassoli44.quran.ui.resources.ic_study_star_outline
import io.github.haithamassoli44.quran.ui.resources.study_library
import io.github.haithamassoli44.quran.ui.resources.study_library_subtitle
import io.github.haithamassoli44.quran.ui.resources.study_share
import io.github.haithamassoli44.quran.ui.resources.study_star
import io.github.haithamassoli44.quran.ui.resources.study_unstar
import io.github.haithamassoli44.quran.ui.theme.QuranThemeTokens
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The body of [AyahActionsSheet]: header with star and share, then the library card.
 *
 * The star is the only mark of an ayah in this release (it fills the «مميزة بنجمة» tab and draws a star on the
 * page); coloured bookmarks (الفواصل) will get their own card and store, not this one.
 */
@Composable
internal fun AyahActionsContent(
    state: AyahActionsUiState,
    onToggleStar: () -> Unit,
    onShare: (String) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    AyahActionsHeader(state, isArabicUi(), onToggleStar, onShare)
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        GroupedCard { LibraryRows(state.tafsirPreview, onOpenLibrary) }
    }
}

@Composable
private fun AyahActionsHeader(
    state: AyahActionsUiState,
    arabic: Boolean,
    onToggleStar: () -> Unit,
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
            IconButton(onClick = onToggleStar) {
                Icon(
                    painter =
                        painterResource(
                            if (state.isStarred) Res.drawable.ic_study_star else Res.drawable.ic_study_star_outline,
                        ),
                    contentDescription =
                        stringResource(
                            if (state.isStarred) Res.string.study_unstar else Res.string.study_star,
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
