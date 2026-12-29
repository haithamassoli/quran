package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.settings.PracticeReport
import com.haithamassoli.aywabayan.ui.designsystem.CountForms
import com.haithamassoli.aywabayan.ui.designsystem.components.ButtonLabel
import com.haithamassoli.aywabayan.ui.designsystem.components.CardShape
import com.haithamassoli.aywabayan.ui.designsystem.components.largeText
import com.haithamassoli.aywabayan.ui.designsystem.countString
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.listening.ayahCount
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.report_ayahs_across
import com.haithamassoli.aywabayan.ui.resources.report_ayahs_from_to
import com.haithamassoli.aywabayan.ui.resources.report_clean
import com.haithamassoli.aywabayan.ui.resources.report_duration
import com.haithamassoli.aywabayan.ui.resources.report_hints_few
import com.haithamassoli.aywabayan.ui.resources.report_hints_many
import com.haithamassoli.aywabayan.ui.resources.report_hints_one
import com.haithamassoli.aywabayan.ui.resources.report_hints_two
import com.haithamassoli.aywabayan.ui.resources.report_none_left
import com.haithamassoli.aywabayan.ui.resources.report_notes_few
import com.haithamassoli.aywabayan.ui.resources.report_notes_one
import com.haithamassoli.aywabayan.ui.resources.report_notes_two
import com.haithamassoli.aywabayan.ui.resources.report_pending
import com.haithamassoli.aywabayan.ui.resources.report_save
import com.haithamassoli.aywabayan.ui.resources.report_saved
import com.haithamassoli.aywabayan.ui.resources.report_seconds
import com.haithamassoli.aywabayan.ui.resources.report_slips_few
import com.haithamassoli.aywabayan.ui.resources.report_slips_many
import com.haithamassoli.aywabayan.ui.resources.report_slips_one
import com.haithamassoli.aywabayan.ui.resources.report_slips_two
import com.haithamassoli.aywabayan.ui.resources.report_unheard
import com.haithamassoli.aywabayan.ui.resources.report_unheard_hint
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The answer to «how did it go?», large, over the figures that used to be a table of equal rows: how many places to go
 * back to, what was recited and for how long. «حفظ النتيجة» is here because this is what it keeps; the voice has a button
 * of its own beside the player.
 *
 * @param save keeps the result, `null` once it is kept.
 */
@Composable
internal fun TakeHero(
    outcome: TakeOutcome,
    count: Int,
    report: PracticeReport,
    ayahs: ClosedRange<AyahKey>?,
    save: (() -> Unit)?,
) {
    val look = outcome.look()
    val container by animateColorAsState(look.container, MaterialTheme.motionScheme.defaultEffectsSpec())
    Surface(Modifier.fillMaxWidth(), CardShape, container, look.content) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (largeText) {
                Cookie(outcome, count, look)
                Words(outcome, count, report, ayahs)
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cookie(outcome, count, look)
                    Words(outcome, count, report, ayahs, Modifier.weight(1f))
                }
            }
            // Of a take that was not recognized there is no result to keep.
            if (outcome != TakeOutcome.UNHEARD) SaveResult(save)
        }
    }
}

/** What was heard, how it went and the figures; for a screen reader one heading, with the number of the cookie in it. */
@Composable
private fun Words(
    outcome: TakeOutcome,
    count: Int,
    report: PracticeReport,
    ayahs: ClosedRange<AyahKey>?,
    modifier: Modifier = Modifier,
) {
    val place = ayahs?.place()
    val headline = outcome.headline(count)
    val figures =
        if (outcome == TakeOutcome.UNHEARD) stringResource(Res.string.report_unheard_hint) else report.figures()
    // One and two are in the word itself: «ملاحظة», «ملاحظتان».
    val counted = if (outcome.counts && count > 2) "${count.toArabicIndicDigits()} $headline" else headline
    Column(
        modifier.clearAndSetSemantics {
            heading()
            // The count changes as notes are dismissed further down, out of a screen reader's sight.
            liveRegion = LiveRegionMode.Polite
            contentDescription = listOfNotNull(place, counted, figures).joinToString("، ")
        },
    ) {
        place?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
        Text(headline, style = MaterialTheme.typography.headlineSmallEmphasized)
        Text(figures, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SaveResult(save: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = { save?.invoke() },
        enabled = save != null,
        shapes = ButtonDefaults.shapes(),
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = scheme.surfaceContainerLowest,
                contentColor = scheme.onSurface,
                disabledContainerColor = scheme.surfaceContainerLowest,
                disabledContentColor = scheme.onSurfaceVariant,
            ),
    ) {
        ButtonLabel(
            if (save == null) Res.drawable.ic_check else Res.drawable.ic_bookmark,
            stringResource(if (save == null) Res.string.report_saved else Res.string.report_save),
        )
    }
}

/**
 * The cookie of nine lobes that the listening screen gives a surah. Each note dismissed or brought back turns it by one
 * lobe, after which it looks as it did. A screen reader has its number with the words ([Words]).
 */
@Composable
private fun Cookie(
    outcome: TakeOutcome,
    count: Int,
    look: HeroLook,
) {
    val turn by animateFloatAsState(
        if (outcome.counts) count * LOBE else 0f,
        if (rememberReducedMotion()) snap() else MaterialTheme.motionScheme.slowSpatialSpec(),
    )
    val color by animateColorAsState(look.cookie, MaterialTheme.motionScheme.defaultEffectsSpec())
    val shape = MaterialShapes.Cookie9Sided.toShape()
    Box(Modifier.size(CookieSize).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().graphicsLayer { rotationZ = turn }.background(color, shape))
        if (outcome.counts) {
            val style = MaterialTheme.typography.displayMediumEmphasized
            // The cookie does not grow with the text of the system, so its number shrinks to stay inside it.
            Text(
                count.toArabicIndicDigits(),
                Modifier.padding(horizontal = 16.dp),
                color = look.onCookie,
                style = style,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = MostNumber),
            )
        } else {
            Icon(
                painterResource(if (outcome.good) Res.drawable.ic_check else Res.drawable.ic_recite),
                null,
                Modifier.size(40.dp),
                tint = look.onCookie,
            )
        }
    }
}

/** Its number is what matters: it stands in the cookie. */
private val TakeOutcome.counts get() = this == TakeOutcome.NOTES || this == TakeOutcome.SLIPS

private val TakeOutcome.good get() = this == TakeOutcome.CLEAN || this == TakeOutcome.NONE_LEFT

private class HeroLook(
    val container: Color,
    val content: Color,
    val cookie: Color,
    val onCookie: Color,
)

@Composable
private fun TakeOutcome.look(): HeroLook {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        TakeOutcome.NOTES, TakeOutcome.SLIPS -> {
            HeroLook(scheme.tertiaryContainer, scheme.onTertiaryContainer, scheme.tertiary, scheme.onTertiary)
        }

        TakeOutcome.NONE_LEFT, TakeOutcome.CLEAN -> {
            HeroLook(scheme.primaryContainer, scheme.onPrimaryContainer, scheme.primary, scheme.onPrimary)
        }

        TakeOutcome.UNHEARD, TakeOutcome.PENDING -> {
            HeroLook(
                scheme.surfaceContainerLowest,
                scheme.onSurface,
                scheme.secondaryContainer,
                scheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun TakeOutcome.headline(count: Int): String =
    when (this) {
        TakeOutcome.NOTES -> countString(count, NoteForms)
        TakeOutcome.SLIPS -> countString(count, SlipForms)
        TakeOutcome.NONE_LEFT -> stringResource(Res.string.report_none_left)
        TakeOutcome.UNHEARD -> stringResource(Res.string.report_unheard)
        TakeOutcome.PENDING -> stringResource(Res.string.report_pending)
        TakeOutcome.CLEAN -> stringResource(Res.string.report_clean)
    }

/** «الفاتحة ٢–٧», or «الإخلاص ٤ – الفلق ٢» for a take that went on into the next surah. */
@Composable
private fun ClosedRange<AyahKey>.place(): String =
    when {
        start == endInclusive -> {
            recitationPlace(start)
        }

        start.surah == endInclusive.surah -> {
            stringResource(
                Res.string.report_ayahs_from_to,
                recitationPlace(start),
                endInclusive.ayah.toArabicIndicDigits(),
            )
        }

        else -> {
            stringResource(Res.string.report_ayahs_across, recitationPlace(start), recitationPlace(endInclusive))
        }
    }

/** «٦ آيات · ٤١ ث», and the words the reader uncovered when there were any. */
@Composable
private fun PracticeReport.figures(): String {
    val minutes = seconds / MINUTE
    val rest = (seconds % MINUTE).toArabicIndicDigits()
    return listOfNotNull(
        ayahCount(ayahs),
        if (minutes == 0) {
            stringResource(Res.string.report_seconds, rest)
        } else {
            stringResource(Res.string.report_duration, minutes.toArabicIndicDigits(), rest)
        },
        if (hints > 0) countString(hints, HintForms, hints.toArabicIndicDigits()) else null,
    ).joinToString(" · ")
}

/** Without the number, which is in the cookie. */
private val NoteForms =
    CountForms(
        one = Res.string.report_notes_one,
        two = Res.string.report_notes_two,
        few = Res.string.report_notes_few,
        many = Res.string.report_notes_one,
    )

private val SlipForms =
    CountForms(
        one = Res.string.report_slips_one,
        two = Res.string.report_slips_two,
        few = Res.string.report_slips_few,
        many = Res.string.report_slips_many,
        other = Res.string.report_slips_one,
    )

private val HintForms =
    CountForms(
        one = Res.string.report_hints_one,
        two = Res.string.report_hints_two,
        few = Res.string.report_hints_few,
        many = Res.string.report_hints_many,
    )

private val CookieSize = 88.dp
private val MostNumber = 45.sp

/** A ninth of a turn. */
private const val LOBE = 40f
private const val MINUTE = 60
