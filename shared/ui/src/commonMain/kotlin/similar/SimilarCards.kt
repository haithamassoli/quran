package com.haithamassoli.aywabayan.ui.similar

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.search.ExcerptWord
import com.haithamassoli.aywabayan.core.search.SimilarExcerpt
import com.haithamassoli.aywabayan.core.search.SimilarNote
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.CardDivider
import com.haithamassoli.aywabayan.ui.designsystem.components.GroupedCard
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.reader.ExcerptedCard
import com.haithamassoli.aywabayan.ui.reader.recitationPlace
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_study_chevron
import com.haithamassoli.aywabayan.ui.resources.similar_all_places
import com.haithamassoli.aywabayan.ui.resources.similar_compare
import com.haithamassoli.aywabayan.ui.resources.similar_reason
import com.haithamassoli.aywabayan.ui.resources.similar_rule
import com.haithamassoli.aywabayan.ui.resources.similar_source
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A card of the table: its places, then what the scholars say of them. A phrase the Quran repeats has up to 43 places;
 * the first few show until the reader asks for the rest.
 *
 * @param here the ayah the card was opened for, first among the places. The others open their comparison with it.
 */
@Composable
internal fun SimilarCardView(
    shown: ExcerptedCard,
    here: AyahKey,
    onCompare: (AyahKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    var all by rememberSaveable { mutableStateOf(false) }
    val excerpts = shown.excerpts
    GroupedCard(modifier) {
        Column(Modifier.animateContentSize(MaterialTheme.motionScheme.defaultEffectsSpec())) {
            for (excerpt in if (all) excerpts else excerpts.take(FIRST_PLACES)) {
                val ayah = excerpt.place.ayah
                ExcerptRow(excerpt, onClick = { onCompare(ayah) }.takeIf { ayah != here })
            }
            if (!all && excerpts.size > FIRST_PLACES) {
                TextButton(
                    onClick = { all = true },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp),
                ) { Text(stringResource(Res.string.similar_all_places, excerpts.size.toArabicIndicDigits())) }
            }
            if (shown.card.notes.isNotEmpty()) {
                CardDivider()
                SimilarNotes(shown.card.notes)
            }
        }
    }
}

/** A place by its name, and its words. */
@Composable
internal fun ExcerptRow(
    excerpt: SimilarExcerpt,
    onClick: (() -> Unit)? = null,
) {
    val compare = stringResource(Res.string.similar_compare)
    val opens = if (onClick == null) Modifier else Modifier.clickable(onClickLabel = compare, onClick = onClick)
    Column(Modifier.fillMaxWidth().then(opens).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(
            recitationPlace(excerpt.place.ayah),
            color = AyWaBayanThemeTokens.colors.tint,
            style = MaterialTheme.typography.labelLarge,
        )
        ExcerptText(excerpt)
    }
}

/**
 * The words of a place in the mushaf's script: those that tell it apart tinted and underlined, for a reader who does
 * not see the tint, those around the place muted.
 */
@Composable
private fun ExcerptText(excerpt: SimilarExcerpt) {
    val colors = AyWaBayanThemeTokens.colors
    val text = remember(excerpt, colors) { excerpt.styled(colors) }
    Text(text, fontFamily = rememberQuranFont(), fontSize = 23.sp, lineHeight = 42.sp)
}

private fun SimilarExcerpt.styled(colors: AyahColors): AnnotatedString {
    val muted = SpanStyle(color = colors.secondaryText)
    val different =
        SpanStyle(color = colors.tint, background = colors.tintHighlight, textDecoration = TextDecoration.Underline)
    // The mushaf's font has no ellipsis. A no-break space keeps it with its word.
    val cut = muted.copy(fontFamily = FontFamily.Default)

    fun styleOf(word: ExcerptWord?) =
        when {
            word == null || !word.inside -> muted
            word.different -> different
            else -> SpanStyle()
        }
    return buildAnnotatedString {
        if (cutBefore) withStyle(cut) { append("…\u00A0") }
        words.forEachIndexed { index, word ->
            withStyle(styleOf(word)) { append(word.text) }
            val next = words.getOrNull(index + 1) ?: return@forEachIndexed
            // Between two words that differ the tint goes on: they are one phrase.
            withStyle(if (word.different && next.different) different else SpanStyle()) { append(' ') }
        }
        if (cutAfter) withStyle(cut) { append("\u00A0…") }
    }
}

/** What the scholars say of a card's places: «الضابط» in sight, «التوجيه» with its reference folded under it. */
@Composable
internal fun SimilarNotes(
    notes: List<SimilarNote>,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        for (note in notes) {
            if (note.rule.isNotEmpty()) SimilarRule(note.rule)
            if (note.reason.isNotEmpty()) FoldedReason(note)
        }
    }
}

@Composable
internal fun SimilarRule(
    rule: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            stringResource(Res.string.similar_rule),
            Modifier.semantics { heading() },
            color = AyWaBayanThemeTokens.colors.tint,
            style = MaterialTheme.typography.titleSmall,
        )
        Text(rule, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun FoldedReason(note: SimilarNote) =
    Column {
        var open by rememberSaveable { mutableStateOf(false) }
        val toggle = { open = !open }
        val act = {
            toggle()
            true
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = toggle)
                .semantics { if (open) collapse(action = act) else expand(action = act) }
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(Res.string.similar_reason), style = MaterialTheme.typography.titleSmall)
            Icon(
                painterResource(Res.drawable.ic_study_chevron),
                null,
                Modifier.size(16.dp).rotate(if (open) UP else DOWN),
                tint = AyWaBayanThemeTokens.colors.secondaryText,
            )
        }
        if (!open) return@Column
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(note.reason, style = MaterialTheme.typography.bodyLarge)
            if (note.reference.isNotEmpty()) {
                Text(
                    note.reference,
                    color = AyWaBayanThemeTokens.colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

/** Where the table comes from, under whatever shows some of it. */
@Composable
internal fun SimilarSource(modifier: Modifier = Modifier) {
    Text(
        stringResource(Res.string.similar_source),
        modifier,
        color = AyWaBayanThemeTokens.colors.secondaryText,
        style = MaterialTheme.typography.bodySmall,
    )
}

/** A card shows this many places at first. */
private const val FIRST_PLACES = 4
private const val DOWN = 90f
private const val UP = -90f
