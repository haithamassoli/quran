package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.practice.Reciters
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.SettingsCategory
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.surahPalette
import com.haithamassoli.aywabayan.ui.listening.SurahArtwork
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_next_ayah
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_previous_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_ayah
import com.haithamassoli.aywabayan.ui.resources.listening_of
import com.haithamassoli.aywabayan.ui.resources.widgets_player
import com.haithamassoli.aywabayan.ui.resources.widgets_player_bar
import com.haithamassoli.aywabayan.ui.resources.widgets_player_bar_hint
import com.haithamassoli.aywabayan.ui.resources.widgets_player_cover
import com.haithamassoli.aywabayan.ui.resources.widgets_player_cover_hint
import com.haithamassoli.aywabayan.ui.resources.widgets_player_stage
import com.haithamassoli.aywabayan.ui.resources.widgets_player_stage_hint
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * «أدوات الاستماع», in the middle of a recitation that is only an example: this page plays nothing, and before the first
 * one the widgets themselves have no surah to show. Their colours are those of the surah's cover, in every theme.
 */
@Composable
internal fun PlayerWidgets(adder: WidgetAdder) {
    if (!HomeWidget.LISTENING_COVER.offered) return
    SettingsCategory(stringResource(Res.string.widgets_player))
    val ground = surahPalette(Sample.surah).base
    Samples {
        // Small as it is, it leaves room for its name beside it.
        Row(
            Modifier.widthIn(max = WideWidth).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WidgetPicture(ground, Modifier.weight(1f).height(SmallHeight)) { CoverPicture() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SampleName(Res.string.widgets_player_cover, Res.string.widgets_player_cover_hint)
                AddButton(Res.string.widgets_player_cover, HomeWidget.LISTENING_COVER, adder)
            }
        }
        WideSample(
            HomeWidget.LISTENING_BAR,
            Res.string.widgets_player_bar,
            adder,
            188.dp,
            ground,
            Res.string.widgets_player_bar_hint,
        ) { BarPicture() }
        WideSample(
            HomeWidget.LISTENING_STAGE,
            Res.string.widgets_player_stage,
            adder,
            348.dp,
            ground,
            Res.string.widgets_player_stage_hint,
        ) { StagePicture() }
    }
}

/** The recitation the pictures are in the middle of. */
private val Sample = AyahKey(18, 44)
private val SampleReciter = Reciters.all.first().name

@Composable
private fun CoverPicture() {
    Box(Modifier.fillMaxSize()) {
        SurahArtwork(Sample.surah, Modifier.fillMaxSize())
        Spacer(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(SCRIM_FROM to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f)),
            ),
        )
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Titles(sampleAyah(), 16.sp, 11.sp, Modifier.weight(1f))
            PlayerButton(Res.drawable.ic_pause, 24.dp, WidgetTile, Modifier.size(48.dp), main = true)
        }
    }
}

@Composable
private fun BarPicture() {
    if (Reminders.isIos) IosBarPicture() else AndroidBarPicture()
}

/** iOS keeps the cover as high as the widget, with all the rest beside it. */
@Composable
private fun IosBarPicture() {
    Row(
        Modifier.fillMaxSize().background(Glass).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SurahArtwork(Sample.surah, Modifier.fillMaxHeight().aspectRatio(1f).clip(WidgetTile))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Titles(sampleTitle(), 17.sp, 12.sp)
            WidgetLine(Progress, Modifier.fillMaxWidth().height(14.dp))
            Buttons(44.dp)
        }
    }
}

@Composable
private fun AndroidBarPicture() {
    Column(Modifier.fillMaxSize().background(Glass).padding(12.dp)) {
        Row(
            Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SurahArtwork(Sample.surah, Modifier.fillMaxHeight().aspectRatio(1f).clip(WidgetTile))
            Titles(sampleTitle(), 18.sp, 13.sp, Modifier.weight(1f))
        }
        WidgetLine(Progress, Modifier.padding(top = 10.dp).fillMaxWidth().height(14.dp))
        Buttons(48.dp, Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun StagePicture() {
    Column(
        Modifier.fillMaxSize().background(Glass).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SurahArtwork(Sample.surah, Modifier.weight(1f).aspectRatio(1f).clip(WidgetTile))
        val name = Sample.surahInfo.nameArabic
        val count = stringResource(Res.string.listening_of, Sample.surahInfo.ayahCount.toArabicIndicDigits())
        val line = Modifier.padding(top = 10.dp).fillMaxWidth().height(14.dp)
        // iOS centres the names and counts the ayahs under the line, Android beside the names.
        if (Reminders.isIos) {
            Titles(name, 20.sp, 15.sp, Modifier.padding(top = 10.dp), centered = true)
            WidgetLine(Progress, line)
            Row(Modifier.padding(top = 4.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                WidgetText(sampleAyah(), SoftWhite, 11.sp, bold = false)
                WidgetText(count, SoftWhite, 11.sp, bold = false)
            }
        } else {
            Row(
                Modifier.padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Titles(name, 22.sp, 14.sp, Modifier.weight(1f))
                Column {
                    WidgetText(sampleAyah(), Color.White, 16.sp)
                    WidgetText(count, SoftWhite, 13.sp, bold = false)
                }
            }
            WidgetLine(Progress, line)
        }
        Buttons(56.dp, Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun sampleAyah() = stringResource(Res.string.listening_ayah, Sample.ayah.toArabicIndicDigits())

@Composable
private fun sampleTitle() = "${Sample.surahInfo.nameArabic} · ${sampleAyah()}"

private val Progress = Sample.ayah.toFloat() / Sample.surahInfo.ayahCount

/** The colours of the cover behind the player, as the widgets blur them, under the shade that keeps white readable. */
private val Glass =
    surahPalette(Sample.surah).let { cover ->
        Brush.linearGradient(listOf(cover.mid, cover.base).map { Color.Black.copy(alpha = 0.38f).compositeOver(it) })
    }

@Composable
private fun Titles(
    title: String,
    size: TextUnit,
    reciterSize: TextUnit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
) {
    Column(modifier) {
        WidgetText(title, Color.White, size, Modifier.fillMaxWidth(), centered = centered)
        WidgetText(SampleReciter, SoftWhite, reciterSize, Modifier.fillMaxWidth(), bold = false, centered = centered)
    }
}

@Composable
private fun Buttons(
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val side = Modifier.weight(1f).fillMaxHeight()
        PlayerButton(Res.drawable.ic_previous_ayah, 26.dp, CircleShape, side)
        PlayerButton(
            Res.drawable.ic_pause,
            28.dp,
            WidgetTile,
            Modifier.weight(MAIN_BUTTON).fillMaxHeight(),
            main = true,
        )
        PlayerButton(Res.drawable.ic_next_ayah, 26.dp, CircleShape, side)
    }
}

/** Not a button here: the widget's own plays the recitation, this one belongs to its picture. */
@Composable
private fun PlayerButton(
    icon: DrawableResource,
    size: Dp,
    shape: Shape,
    modifier: Modifier = Modifier,
    main: Boolean = false,
) {
    Box(
        modifier.background(if (main) Color.White else Color.White.copy(alpha = 0.2f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            null,
            Modifier.size(size).mirroredInRtl(),
            tint = if (main) Ink else Color.White,
        )
    }
}

private val SoftWhite = Color.White.copy(alpha = 0.8f)
private val Ink = Color(0xFF1C1D1F)

/** How much wider than the two beside it the main button is. */
private const val MAIN_BUTTON = 1.5f
private const val SCRIM_FROM = 0.45f
