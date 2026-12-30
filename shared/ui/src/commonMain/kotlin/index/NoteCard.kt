package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.study.AnnotationColor
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.annotations.AnnotationStatus
import com.haithamassoli.aywabayan.ui.annotations.label
import com.haithamassoli.aywabayan.ui.bookmarks.formatDate
import com.haithamassoli.aywabayan.ui.designsystem.LargestFirst
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.BookmarkSwatch
import com.haithamassoli.aywabayan.ui.designsystem.theme.asPlain
import com.haithamassoli.aywabayan.ui.designsystem.theme.highlight
import com.haithamassoli.aywabayan.ui.designsystem.theme.legibleOn
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_edit
import com.haithamassoli.aywabayan.ui.resources.ic_highlighter
import com.haithamassoli.aywabayan.ui.resources.ic_note_outline
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.notes_on_ayah
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_page_short
import com.haithamassoli.aywabayan.ui.resources.saved_edit_note
import com.haithamassoli.aywabayan.ui.study.rememberPassage
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A note of «الملاحظات»: its ayah on a coloured strip at the right edge, where the eye runs down the list to find it,
 * and beside that what the note is on ([book], or the ayah itself), the passage and the reader's words. The strip and
 * the icon say the kind of note: on an ayah, on a tafsir, or on a passage in the colour of its highlight. [day] is
 * `null` where a heading above the card says it.
 */
@Composable
internal fun NoteCard(
    note: SavedEntry,
    book: String?,
    day: LocalDate?,
    passages: PassageNotes,
    open: () -> Unit,
    edit: (SavedEntry.Mark) -> Unit,
    modifier: Modifier = Modifier,
) {
    val kind = note.kind()
    val passage = (note as? SavedEntry.Passage)?.annotation
    val status = passage?.let { passages.status(it) } ?: AnnotationStatus.Found
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RowShape)
                .background(AyWaBayanThemeTokens.colors.secondaryGroupedBackground)
                // Drawn behind the row rather than on the strip itself, which is only as high as its text. The app is
                // always laid out right to left, so the row starts at its right edge.
                .drawBehind {
                    val strip = Size(StripWidth.toPx(), size.height)
                    drawRect(kind.swatch.selection, Offset(size.width - strip.width, 0f), strip)
                }.clickable(onClick = open),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AyahStrip(note, kind.swatch)
        Box(Modifier.weight(1f)) {
            // The note of a passage is changed beside its passage, which the card opens. Only when the tafsir no longer
            // has that passage is there a button for it here, to delete it.
            val lost = passage.takeIf { status == AnnotationStatus.Changed }
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 13.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NoteSubject(book, kind, day)
                StatusBadge(status)
                passage?.let {
                    Text(
                        text = rememberPassage(it.passage.quote),
                        fontSize = 14.sp,
                        lineHeight = 23.sp,
                        color = AyWaBayanThemeTokens.colors.secondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = note.note.orEmpty(),
                    fontSize = 16.sp,
                    lineHeight = 26.sp,
                    color = AyWaBayanThemeTokens.colors.text,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = if (note is SavedEntry.Mark || lost != null) 34.dp else 0.dp),
                )
            }
            // Over the corner, not in the row of the note: 48 dp there would set a note of one line apart from the rest.
            val corner = Modifier.align(Alignment.BottomEnd)
            if (lost != null) DeleteAnnotation({ passages.remove(lost) }, corner)
            if (note is SavedEntry.Mark) {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { edit(note) }, modifier = corner) {
                    Icon(
                        painterResource(Res.drawable.ic_edit),
                        stringResource(Res.string.saved_edit_note),
                        Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** How a card shows what its note is on: the [icon], the [swatch] of the strip, and the [color] of a highlight. */
private class NoteKind(
    val icon: DrawableResource,
    val swatch: BookmarkSwatch,
    val color: AnnotationColor? = null,
)

@Composable
private fun SavedEntry.kind(): NoteKind {
    val colors = AyWaBayanThemeTokens.colors
    val color = color
    return when {
        color != null -> NoteKind(Res.drawable.ic_highlighter, colors.highlight(color), color)
        source != null -> NoteKind(Res.drawable.ic_reader_tafsir, BookmarkSwatch(colors.tint, colors.tintHighlight))
        else -> NoteKind(Res.drawable.ic_note_outline, colors.note)
    }
}

@Composable
private fun AyahStrip(
    note: SavedEntry,
    swatch: BookmarkSwatch,
) {
    val text = AyWaBayanThemeTokens.colors.text
    val page = note.page.toArabicIndicDigits()
    val described = note.key.arabicReference() + "، " + stringResource(Res.string.reader_page_number, page)
    Column(
        modifier =
            Modifier
                .width(StripWidth)
                .padding(horizontal = 4.dp, vertical = 12.dp)
                .clearAndSetSemantics { contentDescription = described },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val style = MaterialTheme.typography.bodyMedium.asPlain()
        val bold = style.copy(fontWeight = FontWeight.Bold)
        StripText(note.key.surahInfo.nameArabic, bold, 13.sp, text)
        StripText(note.key.ayah.toArabicIndicDigits(), bold, 27.sp, swatch.icon.legibleOn(swatch.selection))
        StripText(stringResource(Res.string.reader_page_short, page), style, 12.sp, text)
    }
}

/**
 * A line of the strip, smaller where large text would not fit its width. `BasicText` does not read the theme
 * (docs/internals/rtl.md, rule 7).
 */
@Composable
private fun StripText(
    text: String,
    style: TextStyle,
    size: TextUnit,
    color: Color,
) {
    BasicText(
        text = text,
        style =
            style.copy(
                color = color,
                fontSize = size,
                lineHeight = TextUnit.Unspecified,
                textAlign = TextAlign.Center,
                textDirection = TextDirection.Content,
            ),
        maxLines = 1,
        autoSize = LargestFirst(smallest = 8.sp, largest = size),
    )
}

/** The tafsir a note is on, or that it is on the ayah itself, and the day where the card has to say it. */
@Composable
private fun NoteSubject(
    book: String?,
    kind: NoteKind,
    day: LocalDate?,
) {
    val colors = AyWaBayanThemeTokens.colors
    val onAyah = kind.icon == Res.drawable.ic_note_outline
    // The day on a line of its own where large text leaves the book no room beside it.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // The colour of the strip, in words for who does not see it.
            val described = kind.color?.let { stringResource(it.label) }
            Icon(painterResource(kind.icon), described, Modifier.size(16.dp), tint = kind.swatch.icon)
            Text(
                // Nothing for a book the app does not know, or not yet.
                text = if (onAyah) stringResource(Res.string.notes_on_ayah) else book.orEmpty(),
                fontSize = 13.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                color = if (onAyah) kind.swatch.icon else colors.tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        day?.let { Text(formatDate(it), fontSize = 12.sp, color = colors.secondaryText, maxLines = 1) }
    }
}

private val StripWidth = 78.dp
