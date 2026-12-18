package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_headphones
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.ic_visibility_off
import com.haithamassoli.aywabayan.ui.resources.tour_welcome
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_body
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_listen
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_memorize
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_read
import com.haithamassoli.aywabayan.ui.resources.tour_welcome_study
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The book on a slowly turning cookie, with the four things the app is for around it. Decorative: the body under
 * it says the same words, so screen readers skip it. The turn stops when the system asks for less motion.
 */
@Composable
internal fun WelcomeArt(reduced: Boolean) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, ART_SIZE.dp)
        Box(Modifier.size(side), contentAlignment = Alignment.Center) {
            val turn =
                if (reduced) {
                    0f
                } else {
                    val transition = rememberInfiniteTransition()
                    val angle by transition.animateFloat(
                        0f,
                        FULL_TURN,
                        infiniteRepeatable(tween(TURN_MILLIS, easing = LinearEasing), RepeatMode.Restart),
                    )
                    angle
                }
            Box(
                Modifier
                    .size(side - 40.dp)
                    .graphicsLayer { rotationZ = turn }
                    .background(colors.primaryContainer, MaterialShapes.Cookie12Sided.toShape()),
            )
            Box(
                Modifier.size(side * BOOK_SHARE).background(colors.primary, MaterialShapes.Cookie6Sided.toShape()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(Res.drawable.ic_menu_book), null, Modifier.size(56.dp), tint = colors.onPrimary)
            }
            // In the RTL layout Start is the right edge: «اقرأ» comes first, at the top right.
            WelcomeLabel(
                Res.string.tour_welcome_read,
                Modifier.align(Alignment.TopStart).padding(top = 18.dp, start = 6.dp),
                outlined = true,
            )
            WelcomeLabel(
                Res.string.tour_welcome_study,
                Modifier.align(Alignment.TopEnd).padding(top = 46.dp),
                container = colors.secondaryContainer,
                content = colors.onSecondaryContainer,
                shape = RoundedCornerShape(12.dp),
            )
            WelcomeLabel(
                Res.string.tour_welcome_memorize,
                Modifier.align(Alignment.BottomStart).padding(bottom = 40.dp),
                container = colors.primary,
                content = colors.onPrimary,
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 12.dp, bottomEnd = 12.dp),
            )
            WelcomeLabel(
                Res.string.tour_welcome_listen,
                Modifier.align(Alignment.BottomEnd).padding(bottom = 14.dp, end = 22.dp),
                outlined = true,
            )
        }
    }
}

@Composable
private fun WelcomeLabel(
    text: StringResource,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = CircleShape,
) {
    val border = if (outlined) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) else Modifier
    Text(
        stringResource(text),
        modifier
            .background(container, shape)
            .then(border)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = content,
    )
}

private const val ART_SIZE = 300
private const val BOOK_SHARE = 0.44f
private const val FULL_TURN = 360f
private const val TURN_MILLIS = 30_000
