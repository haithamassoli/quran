package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.app_letters
import com.haithamassoli.aywabayan.ui.resources.tour_account
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * The picture of the welcome: the star and cross of tiled walls and mushaf covers, from the top of the screen down to
 * the words, around a large star of the same shape with the «آي» of the app icon. Decorative, and without semantics.
 *
 * Once, as the tour opens, the star turns an eighth into its place, where it looks as it did before the turn, while
 * the pattern fades in around it; nothing moves after that.
 *
 * @param scroll how many pages the pager is past the welcome, which the pattern leaves with.
 * @param wordsHeight the height of the words at the foot of the page, in pixels: the pattern ends above them.
 * @param reduced the system asks for less motion: all is in place at once.
 */
@Composable
internal fun WelcomePattern(
    scroll: () -> Float,
    wordsHeight: () -> Int,
    reduced: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = patternColors()
    val letters = painterResource(Res.drawable.app_letters)
    val arrival = remember { Animatable(if (reduced) 1f else 0f) }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(reduced) { if (reduced) arrival.snapTo(1f) else arrival.animateTo(1f, spec) }
    Spacer(
        modifier
            .clipToBounds()
            // In the RTL layout the next page comes in from the left, so this one leaves to the right.
            .graphicsLayer {
                translationX = scroll().coerceIn(0f, 1f) * size.width
                alpha = if (scroll() < 1f) 1f else 0f
            }.drawWithCache {
                val height = size.height - wordsHeight() - WORDS_GAP.toPx()
                if (size.width < 1f || height < 1f) return@drawWithCache onDrawBehind {}
                val tile =
                    minOf(
                        size.width / TILES_ACROSS,
                        height / TILES_DOWN,
                    ).coerceIn(MIN_TILE.toPx(), MAX_TILE.toPx())
                val center = Offset(size.width / 2, height * CENTER_SHARE)
                val star = tile * STAR_TILES
                val hasStar = height >= STAR_ROOM.toPx()
                // A bitmap, so a swipe moves one picture and not a hundred shapes.
                val pattern = drawPattern(Size(size.width, height), center, tile, hasStar, colors)
                onDrawBehind {
                    drawImage(pattern, alpha = arrival.value.coerceIn(0f, 1f))
                    if (hasStar) {
                        rotate((arrival.value - 1f) * EIGHTH_TURN, center) { drawStar(center, star, colors) }
                        val side = star * LETTERS_SHARE
                        translate(center.x - side / 2, center.y - side / 2) {
                            with(letters) { draw(Size(side, side)) }
                        }
                    }
                }
            },
    )
}

private class PatternColors(
    val page: Color,
    /** The crosses, between the stars. */
    val cross: Color,
    /** Every other star, the rest being in the colour of the page. */
    val tint: Color,
    val line: Color,
    /** The small stars inside: of the stars in the page's colour, and of the tinted ones. */
    val accent: Color,
    val gilt: Color,
    /** The large star, and the line inside its edge. */
    val star: Color,
    val ring: Color,
)

/** By night the accent is too bright for shapes this large: its container takes its place, and it draws the ring. */
@Composable
private fun patternColors(): PatternColors {
    val scheme = MaterialTheme.colorScheme
    return if (AyWaBayanThemeTokens.colors.isDark) {
        PatternColors(
            page = scheme.background,
            cross = scheme.surfaceContainerHigh,
            tint = scheme.surfaceContainerHighest,
            line = scheme.outlineVariant,
            accent = lerp(scheme.background, scheme.primary, NIGHT_ACCENT),
            gilt = lerp(scheme.background, scheme.secondary, GILT),
            star = scheme.primaryContainer,
            ring = scheme.primary,
        )
    } else {
        PatternColors(
            page = scheme.background,
            cross = scheme.primaryContainer,
            tint = lerp(scheme.background, scheme.secondaryContainer, TINT),
            line = lerp(scheme.background, scheme.secondary, GILT_LINE),
            accent = scheme.primary,
            gilt = lerp(scheme.background, scheme.secondary, GILT),
            star = scheme.primary,
            ring = IconGold,
        )
    }
}

/**
 * The tiles on a grid through [center], where the large star lies, fading into the page at the top, for the status
 * bar, and at the foot, for the words. [tile] is the radius of a star: neighbours touch at their points, and the
 * space four of them leave is the cross.
 */
private fun CacheDrawScope.drawPattern(
    area: Size,
    center: Offset,
    tile: Float,
    hasStar: Boolean,
    colors: PatternColors,
): ImageBitmap {
    val plain = Path()
    val tinted = Path()
    val inPlain = Path()
    val inTinted = Path()
    val columns = ceil(area.width / 2 / (tile * 2)).toInt()
    val rows = ceil(area.height / (tile * 2)).toInt()
    for (row in -rows..rows) {
        for (column in -columns..columns) {
            val at = center + Offset(column * tile * 2, row * tile * 2)
            val even = (row + column) % 2 == 0
            (if (even) plain else tinted).addStar(at, tile)
            // The large star half covers these four: their small stars would look out from behind it.
            val behindStar = hasStar && abs(row) == 1 && abs(column) == 1
            if (!behindStar) (if (even) inPlain else inTinted).addStar(at, tile / 2)
        }
    }
    val bitmap = ImageBitmap(ceil(area.width).toInt(), ceil(area.height).toInt())
    val line = Stroke(1.dp.toPx())
    // The whole bitmap, not [area]: a part of a pixel left over at the foot would keep the pattern from fading there.
    val whole = Size(bitmap.width.toFloat(), bitmap.height.toFloat())
    CanvasDrawScope().draw(this, layoutDirection, Canvas(bitmap), whole) {
        drawRect(colors.cross)
        drawPath(plain, colors.page)
        drawPath(tinted, colors.tint)
        drawPath(plain, colors.line, style = line)
        drawPath(tinted, colors.line, style = line)
        drawPath(inPlain, colors.accent)
        drawPath(inTinted, colors.gilt)
        drawRect(
            Brush.verticalGradient(
                0f to colors.page.copy(alpha = TOP_FADE),
                CLEAR_FROM to colors.page.copy(alpha = 0f),
                CLEAR_TO to colors.page.copy(alpha = 0f),
                1f to colors.page,
            ),
        )
    }
    return bitmap
}

private fun DrawScope.drawStar(
    center: Offset,
    radius: Float,
    colors: PatternColors,
) {
    drawPath(Path().apply { addStar(center, radius * STAR_MARGIN) }, colors.page)
    drawPath(Path().apply { addStar(center, radius) }, colors.star)
    drawPath(Path().apply { addStar(center, radius * STAR_RING) }, colors.ring, style = Stroke(1.25.dp.toPx()))
}

/** The eight-pointed star of two crossed squares, its points [radius] from the [center]. */
private fun Path.addStar(
    center: Offset,
    radius: Float,
) {
    val inner = radius * (cos(PI / 4) / cos(PI / 8)).toFloat()
    repeat(STAR_CORNERS) { corner ->
        val angle = corner * PI / 8
        val reach = if (corner % 2 == 0) radius else inner
        val x = center.x + reach * cos(angle).toFloat()
        val y = center.y + reach * sin(angle).toFloat()
        if (corner == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** The gold of the app icon's dots. */
private val IconGold = Color(0xFFE2C27A)

/** How far each colour of the pattern stands out from the page, from 0 to 1. */
private const val NIGHT_ACCENT = 0.42f
private const val GILT = 0.55f
private const val GILT_LINE = 0.75f
private const val TINT = 0.55f

/** How much of the page covers the pattern at the very top, and the part of the height where none does. */
private const val TOP_FADE = 0.92f
private const val CLEAR_FROM = 0.2f
private const val CLEAR_TO = 0.66f

private val WORDS_GAP = 12.dp

/** The size of the tiles, in radii of a star: a phone's width holds six stars. Kept in hand on a tablet. */
private const val TILES_ACROSS = 12
private const val TILES_DOWN = 17
private val MIN_TILE = 20.dp
private val MAX_TILE = 44.dp
private const val STAR_CORNERS = 16

/** The large star takes the place of three by three; a phone on its side has room for the pattern alone. */
private const val STAR_TILES = 3
private val STAR_ROOM = 260.dp

/** The edge in the page's colour around the large star, and the line inside it, in radii of the star. */
private const val STAR_MARGIN = 1.05f
private const val STAR_RING = 0.88f
private const val CENTER_SHARE = 0.48f
private const val LETTERS_SHARE = 1.27f
private const val EIGHTH_TURN = 45f

/**
 * The words of the welcome, at the foot of the page under [WelcomePattern], and the way in for who has an account.
 *
 * @param onWords told their height in pixels, which the pattern ends above.
 */
@Composable
internal fun WelcomePage(
    shown: Boolean,
    onWords: (Int) -> Unit,
    onSignIn: (() -> Unit)?,
) {
    // The keyboard's focus stays off the link while another page shows, as it does off the setup's controls.
    StepColumn(arrangement = Arrangement.Bottom, focusable = shown) {
        Column(
            Modifier.fillMaxWidth().onSizeChanged { onWords(it.height) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            StepWords(TourStep.WELCOME)
            if (onSignIn != null) AccountLink(onSignIn)
        }
    }
}

/** «لديك حساب؟», under the words of the welcome: quiet, for the few who have one. */
@Composable
private fun AccountLink(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp),
    ) {
        Text(
            stringResource(Res.string.tour_account),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
