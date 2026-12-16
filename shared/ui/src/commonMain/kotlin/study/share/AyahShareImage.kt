package com.haithamassoli.aywabayan.ui.study.share

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.study.AyahTexts
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.data.pack.DataPackFiles
import com.haithamassoli.aywabayan.data.pack.Ornament
import com.haithamassoli.aywabayan.data.pack.PackFont
import com.haithamassoli.aywabayan.data.settings.ShareImageTheme
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyahColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.DarkAyahColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.LightAyahColors
import com.haithamassoli.aywabayan.ui.pack.decodeOrnament
import com.haithamassoli.aywabayan.ui.pack.rememberPackFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.app_logo
import com.haithamassoli.aywabayan.ui.resources.share_image_by_app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/**
 * What the shared image shows, as the mushaf prints it: the surah's framed title, the basmala before a surah's first
 * ayah, the ayahs in the Hafs font, each ending in its numbered medallion, and, if the reader keeps it, the app's
 * icon and name at the foot.
 */
internal class AyahShareImage(
    val ayahs: List<AyahTexts>,
    val titleCodePoint: Int?,
    val basmala: String?,
    val theme: ShareImageTheme,
    val showAppName: Boolean,
)

/**
 * The image as it will be shared, scaled down to fit the page's width and [maxHeight], centred in a frame that
 * tall, and recorded into [layer] at full size for [GraphicsLayer.toImageBitmap].
 *
 * The image is laid out [ImageWidth] wide at [EXPORT_DENSITY] whatever the device, so every phone shares the same
 * 1080-pixel-wide picture and the reader's font size setting does not change it. What is on screen is that picture
 * scaled, not a second layout of it: the preview cannot differ from what is sent.
 *
 * @param onReady told whether the fonts and the frame are loaded: an image drawn before would be shared with the
 *   system font and without its title.
 */
@Composable
internal fun AyahShareImagePreview(
    content: AyahShareImage,
    layer: GraphicsLayer,
    maxHeight: Dp,
    onReady: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hafs = rememberPackFont(PackFont.HAFS)
    val titles = rememberPackFont(PackFont.QURAN_TITLES)
    val frame = rememberChapterFrame(night = content.theme == ShareImageTheme.DARK)
    val ready = hafs != null && titles != null && frame != null
    SideEffect { onReady(ready) }
    val corner = with(LocalDensity.current) { PreviewCorner.toPx() }
    val shadow = with(LocalDensity.current) { PreviewShadow.toPx() }
    Box(
        modifier
            .clearAndSetSemantics { }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints.fixedWidth(IMAGE_PIXELS))
                val frame = maxHeight.roundToPx()
                val scale = minOf(constraints.maxWidth.toFloat() / IMAGE_PIXELS, frame.toFloat() / placeable.height)
                val x = ((constraints.maxWidth - IMAGE_PIXELS * scale) / 2).roundToInt()
                val y = ((frame - placeable.height * scale) / 2).roundToInt()
                // A frame of fixed height, the picture centred in it: the controls under it stay where they are while
                // the reader adds ayahs, instead of sliding away under the finger.
                layout(constraints.maxWidth, frame) {
                    // Absolute placement: the RTL layout would otherwise mirror the scaled picture off the page.
                    placeable.placeWithLayer(x, y) {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                        // Rounded and lifted on screen only: the corners are drawn by this layer, not recorded.
                        this.shape = RoundedCornerShape(corner / scale)
                        clip = true
                        shadowElevation = shadow / scale
                    }
                }
            },
    ) {
        CompositionLocalProvider(
            LocalDensity provides Density(EXPORT_DENSITY, fontScale = 1f),
            LocalLayoutDirection provides LayoutDirection.Rtl,
        ) {
            ShareImageLayout(
                content = content,
                hafs = hafs,
                titles = titles,
                frame = frame,
                modifier =
                    Modifier.drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    },
            )
        }
    }
}

@Composable
private fun ShareImageLayout(
    content: AyahShareImage,
    hafs: FontFamily?,
    titles: FontFamily?,
    frame: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val colors = if (content.theme == ShareImageTheme.DARK) DarkAyahColors else LightAyahColors
    Column(
        modifier
            .width(ImageWidth)
            .background(colors.quranBackground)
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = if (content.showAppName) 20.dp else 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SurahTitle(content.titleCodePoint, titles, frame, colors)
        val quran =
            TextStyle(
                fontFamily = hafs,
                color = colors.quranText,
                textAlign = TextAlign.Center,
                textDirection = TextDirection.Rtl,
                fontSize = 21.sp,
                lineHeight = 2.em,
            )
        if (content.basmala != null && content.ayahs
                .firstOrNull()
                ?.key
                ?.ayah == 1
        ) {
            Text(content.basmala, Modifier.fillMaxWidth().padding(top = 12.dp), style = quran)
        }
        Text(
            remember(content.ayahs) { ayahsWithMarkers(content.ayahs) },
            Modifier.fillMaxWidth().padding(top = 12.dp),
            style = quran,
        )
        if (content.showAppName) AppSignature(colors)
    }
}

/** The surah's name in the pack's calligraphic title font, centred in the mushaf's chapter frame. */
@Composable
private fun SurahTitle(
    codePoint: Int?,
    titles: FontFamily?,
    frame: ImageBitmap?,
    colors: AyahColors,
) {
    if (frame == null) return
    Box(
        Modifier.fillMaxWidth().aspectRatio(frame.width.toFloat() / frame.height),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            frame,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.matchParentSize(),
        )
        if (codePoint != null && titles != null) {
            Text(
                codePointString(codePoint),
                style =
                    TextStyle(
                        fontFamily = titles,
                        color = colors.quranText,
                        fontSize = 20.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                    ),
            )
        }
    }
}

/** The app's icon over «بواسطة تطبيق آي وبيان», as quiet as the page header. */
@Composable
private fun AppSignature(colors: AyahColors) {
    Column(Modifier.padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(Res.drawable.app_logo), contentDescription = null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(Res.string.share_image_by_app),
            style =
                TextStyle(
                    color = colors.quranHeaderText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    textDirection = TextDirection.Rtl,
                ),
        )
    }
}

/**
 * The ayahs one after another, each closed by its number: Hafs draws a run of Arabic-Indic digits as the mushaf's
 * medallion. A no-break space keeps the medallion on the line of the ayah it closes.
 */
private fun ayahsWithMarkers(ayahs: List<AyahTexts>): AnnotatedString =
    AnnotatedString(ayahs.joinToString(" ") { "${it.uthmani} ${it.key.ayah.toArabicIndicDigits()}" })

/** The chapter frame of the day or night mushaf, decoded on its own: the page cache keeps one theme's ornaments. */
@Composable
private fun rememberChapterFrame(night: Boolean): ImageBitmap? {
    val files = koinInject<DataPackFiles>()
    val logger = koinInject<Logger>()
    val frame by produceState<ImageBitmap?>(null, files, night) {
        // The other theme's frame must not stay on a picture of this theme meanwhile, nor be shared with it.
        value = null
        value =
            attemptOrNull({
                withContext(
                    Dispatchers.Default,
                ) { files.ornament(Ornament.CHAPTER_HEADER, night)?.let(::decodeOrnament) }
            }) { e -> logger.e(e) { "Could not load the chapter frame" } }
    }
    return frame
}

/** The title glyphs are presentation forms (U+FB51 to U+FC57), one UTF-16 unit each. */
private fun codePointString(codePoint: Int): String = codePoint.toChar().toString()

/** The image's width in dp of [EXPORT_DENSITY]: 1080 pixels, the width most phones show a picture at. */
internal val ImageWidth = 360.dp
internal const val EXPORT_DENSITY = 3f
private val IMAGE_PIXELS = (ImageWidth.value * EXPORT_DENSITY).roundToInt()
private val PreviewCorner = 20.dp
private val PreviewShadow = 2.dp
