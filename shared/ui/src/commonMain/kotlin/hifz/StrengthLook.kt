package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.hifz.HifzStrength
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.isDark
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_remove
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.ic_warning
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * How firm something is, as a colour and a mark: the colours alone would tell a reader who cannot tell them apart
 * nothing. The first three are those of the annotations, tuned for every theme.
 */
internal class StrengthLook(
    val fill: Color,
    val ink: Color,
    val mark: DrawableResource?,
) {
    /** The strong tone of the bar and the map, where nothing is written over it. */
    val tone: Color get() = ink
}

@Composable
internal fun HifzStrength?.look(): StrengthLook {
    val colors = AyWaBayanThemeTokens.colors
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        HifzStrength.STRONG -> {
            colors.highlightReflection.let { StrengthLook(it.selection, it.icon, Res.drawable.ic_check) }
        }

        HifzStrength.FAIR -> {
            colors.highlightBenefit.let { StrengthLook(it.selection, it.icon, Res.drawable.ic_remove) }
        }

        HifzStrength.WEAK -> {
            colors.highlightReview.let { StrengthLook(it.selection, it.icon, Res.drawable.ic_warning) }
        }

        HifzStrength.LOST -> {
            StrengthLook(scheme.surfaceVariant, colors.secondaryText, Res.drawable.ic_study_close)
        }

        HifzStrength.UNTESTED -> {
            StrengthLook(scheme.surfaceVariant, colors.tertiaryText, null)
        }

        null -> {
            // The dark cards are too close to the ground for a grid of small cells.
            StrengthLook(
                if (colors.isDark) colors.tertiaryBackground else colors.secondaryGroupedBackground,
                colors.secondaryText,
                null,
            )
        }
    }
}

/** The mark of [look] on a round ground of its own, beside words in large type. */
@Composable
internal fun StrengthMark(look: StrengthLook) {
    val mark = look.mark ?: return
    Box(Modifier.size(40.dp).background(look.ink, CircleShape), contentAlignment = Alignment.Center) {
        Icon(painterResource(mark), null, Modifier.size(22.dp), tint = look.fill)
    }
}

/** What was recited long ago fades, whatever its strength was then. */
internal fun fading(age: Int): Float = AgeAlphas[age.coerceIn(AgeAlphas.indices)]

private val AgeAlphas = listOf(1f, 0.65f, 0.35f)
