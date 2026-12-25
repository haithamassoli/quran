package com.haithamassoli.aywabayan.ui.annotations

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.designsystem.LocalWindowShape
import com.haithamassoli.aywabayan.ui.designsystem.components.ModalSheet
import com.haithamassoli.aywabayan.ui.designsystem.components.SheetCloseButton
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.rememberCopier
import com.haithamassoli.aywabayan.ui.designsystem.rememberTextSharer
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.designsystem.theme.highlight
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.annotation_copy
import com.haithamassoli.aywabayan.ui.resources.annotation_delete
import com.haithamassoli.aywabayan.ui.resources.annotation_note
import com.haithamassoli.aywabayan.ui.resources.annotation_note_deleted
import com.haithamassoli.aywabayan.ui.resources.annotation_note_field
import com.haithamassoli.aywabayan.ui.resources.annotation_quote
import com.haithamassoli.aywabayan.ui.resources.annotation_quote_copied
import com.haithamassoli.aywabayan.ui.resources.annotation_quote_subtitle
import com.haithamassoli.aywabayan.ui.resources.annotation_share
import com.haithamassoli.aywabayan.ui.resources.annotation_source
import com.haithamassoli.aywabayan.ui.resources.annotation_undo
import com.haithamassoli.aywabayan.ui.resources.ic_copy
import com.haithamassoli.aywabayan.ui.resources.ic_delete
import com.haithamassoli.aywabayan.ui.resources.ic_study_share
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import com.haithamassoli.aywabayan.ui.resources.saved_save
import com.haithamassoli.aywabayan.ui.study.rememberPassage
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The sheet [annotator] has open over the text, if any: the note of a passage, or its quotation. */
@Composable
internal fun AnnotationSheets(annotator: TafsirAnnotator) {
    val sheet = annotator.sheet ?: return
    val entry = annotator.entries[sheet.target.entry] ?: return
    val target = sheet.target
    val quote = entry.segments.quote(target.first, target.count)
    val source = stringResource(Res.string.annotation_source, entry.title, target.entry.ayah.arabicReference())
    when (sheet) {
        is AnnotationSheet.Note -> NoteSheet(annotator, target, quote, source)
        is AnnotationSheet.Quote -> QuoteSheet(annotator, annotationQuoteText(quote, entry.title, target.entry.ayah))
    }
}

/**
 * The reader's own note on a passage: the passage in its colour above a field, «حفظ» and «إلغاء», and «حذف» for a
 * note there is already. A deletion says so in a snackbar that can bring the note back.
 */
@Composable
private fun NoteSheet(
    annotator: TafsirAnnotator,
    target: AnnotationSelection,
    quote: String,
    source: String,
) {
    val colors = AyWaBayanThemeTokens.colors
    val draft = key(target) { rememberTextFieldState(target.note.orEmpty()) }
    val notices = LocalNotices.current
    val deleted = stringResource(Res.string.annotation_note_deleted)
    val undo = stringResource(Res.string.annotation_undo)
    AnnotationSheet(
        title = stringResource(Res.string.annotation_note),
        subtitle = source,
        close = { annotator.sheet = null },
    ) {
        Text(
            text = rememberPassage(quote),
            fontSize = 17.sp,
            lineHeight = 30.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            color = colors.text,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(target.color?.let { colors.highlight(it).selection } ?: colors.quranSelection, Corner12)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
        )
        OutlinedTextField(
            state = draft,
            label = { Text(stringResource(Res.string.annotation_note_field)) },
            shape = Corner12,
            modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (target.note != null) {
                TextButton(
                    onClick = {
                        val restore = annotator.deleteNote(target)
                        notices?.say(deleted, undo, restore)
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.redText),
                ) {
                    Icon(painterResource(Res.drawable.ic_delete), null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(Res.string.annotation_delete))
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { annotator.sheet = null }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.saved_cancel), color = colors.tint)
            }
            Button(
                onClick = { annotator.saveNote(target, draft.text.toString()) },
                shapes = ButtonDefaults.shapes(),
                enabled = draft.text.isNotBlank() || target.note != null,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(Res.string.saved_save))
            }
        }
    }
}

/** The passage with its attribution, as it is copied or shared ([annotationQuoteText]). */
@Composable
private fun QuoteSheet(
    annotator: TafsirAnnotator,
    text: String,
) {
    val colors = AyWaBayanThemeTokens.colors
    val copy = rememberCopier()
    val share = rememberTextSharer()
    val copied = stringResource(Res.string.annotation_quote_copied)
    AnnotationSheet(
        title = stringResource(Res.string.annotation_quote),
        subtitle = stringResource(Res.string.annotation_quote_subtitle),
        close = { annotator.sheet = null },
        closeButton = true,
    ) {
        Text(
            text = rememberPassage(text),
            fontSize = 17.sp,
            lineHeight = 30.sp,
            color = colors.text,
            modifier =
                Modifier
                    .fillMaxWidth()
                    // Lower on a phone on its side, so the buttons under it stay in view.
                    .heightIn(max = if (LocalWindowShape.current.sideways) 140.dp else 280.dp)
                    .background(colors.secondaryGroupedBackground, Corner16)
                    .border(1.dp, colors.separator, Corner16)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton(
                onClick = {
                    copy(text, copied)
                    annotator.sheet = null
                },
                shapes = ButtonDefaults.shapes(),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = colors.tintHighlight,
                        contentColor = colors.tint,
                    ),
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) {
                Icon(painterResource(Res.drawable.ic_copy), null, Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(Res.string.annotation_copy))
            }
            Button(
                onClick = {
                    share(text)
                    annotator.sheet = null
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) {
                Icon(painterResource(Res.drawable.ic_study_share), null, Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(Res.string.annotation_share))
            }
        }
    }
}

/**
 * A modal sheet of the annotations: the grouped background, a handle, [title] and [subtitle] over [content]. It
 * scrolls when it is taller than the room, a phone on its side with the keyboard up, so its buttons stay within
 * reach; there it has no handle, which would take from the height.
 *
 * @param closeButton whether it ends its title with ✕: not over a draft, which has «إلغاء» beside «حفظ». The title
 *   then stays over what scrolls; over a draft it scrolls too, for the keyboard leaves the text little room.
 */
@Composable
private fun AnnotationSheet(
    title: String,
    subtitle: String,
    close: () -> Unit,
    closeButton: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AyWaBayanThemeTokens.colors
    ModalSheet(
        onDismiss = close,
        containerColor = colors.groupedBackground,
        contentColor = colors.text,
    ) {
        val top = if (LocalWindowShape.current.sideways) 16.dp else 0.dp
        val heading = @Composable { modifier: Modifier ->
            Row(modifier) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.text,
                        style = LocalTextStyle.current.asHeading(),
                    )
                    Text(subtitle, fontSize = 14.sp, color = colors.secondaryText)
                }
                if (closeButton) SheetCloseButton(close)
            }
        }
        if (closeButton) heading(Modifier.padding(start = 20.dp, top = top, end = 20.dp))
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = if (closeButton) 16.dp else top, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!closeButton) heading(Modifier)
            content()
        }
    }
}

private val Corner12 = RoundedCornerShape(12.dp)
private val Corner16 = RoundedCornerShape(16.dp)
