package com.haithamassoli.aywabayan.ui.tour

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.mirroredInRtl
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_add
import com.haithamassoli.aywabayan.ui.resources.ic_bookmark
import com.haithamassoli.aywabayan.ui.resources.ic_pause
import com.haithamassoli.aywabayan.ui.resources.ic_reader_tafsir
import com.haithamassoli.aywabayan.ui.resources.ic_recite
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.ic_touch
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.reader_reading
import com.haithamassoli.aywabayan.ui.resources.tour_listen_alafasy
import com.haithamassoli.aywabayan.ui.resources.tour_listen_husary
import com.haithamassoli.aywabayan.ui.resources.tour_listen_minshawi
import com.haithamassoli.aywabayan.ui.resources.tour_listen_position
import com.haithamassoli.aywabayan.ui.resources.tour_listen_privacy
import com.haithamassoli.aywabayan.ui.resources.tour_listen_recite
import com.haithamassoli.aywabayan.ui.resources.tour_memorize_next
import com.haithamassoli.aywabayan.ui.resources.tour_read_place
import com.haithamassoli.aywabayan.ui.resources.tour_read_surah
import com.haithamassoli.aywabayan.ui.resources.tour_study_tafsir
import com.haithamassoli.aywabayan.ui.resources.tour_study_word
import com.haithamassoli.aywabayan.ui.resources.tour_study_word_body
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The listening page: the reciters, a recitation playing, and a review that marked a skipped word. */
@Composable
internal fun ListenScene(
    verses: Map<Int, String>,
    reduced: Boolean,
) {
    Column(
        Modifier.widthIn(max = SCENE_WIDTH).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PracticeCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ReciterChips()
                Playing(reduced)
            }
        }
        ReciteCard(verses[PLAYED_AYAH])
    }
}

/** Three of the reciters, the first one chosen. */
@Composable
private fun ReciterChips() {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(Res.string.tour_listen_husary, Res.string.tour_listen_minshawi, Res.string.tour_listen_alafasy)
            .forEachIndexed { index, name ->
                val chosen = index == 0
                val chip =
                    if (chosen) {
                        Modifier.background(colors.primary, CircleShape)
                    } else {
                        Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                    }
                Text(
                    stringResource(name),
                    Modifier.weight(1f).then(chip).padding(vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (chosen) colors.onPrimary else colors.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
    }
}

/** The pause button and a still wavy line: a recitation playing, with nothing moving on its own. */
@Composable
private fun Playing(reduced: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(52.dp).background(colors.primary, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(Res.drawable.ic_pause), null, Modifier.size(24.dp), tint = colors.onPrimary)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LinearWavyProgressIndicator(
                progress = { PLAYED_SHARE },
                modifier = Modifier.fillMaxWidth(),
                color = colors.primary,
                trackColor = colors.surfaceDim,
                amplitude = { if (reduced) 0f else 1f },
                waveSpeed = 0.dp,
            )
            Text(
                stringResource(
                    Res.string.tour_listen_position,
                    PLAYED_AYAH.toArabicIndicDigits(),
                    FATIHA_LENGTH.toArabicIndicDigits(),
                    1.toArabicIndicDigits(),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/** The recitation check, heard on the device, with the word the reader skipped marked. */
@Composable
private fun ReciteCard(ayah: String?) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(40.dp).background(colors.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(Res.drawable.ic_recite), null, Modifier.size(20.dp), tint = colors.primary)
            }
            Column {
                Text(
                    stringResource(Res.string.tour_listen_recite),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                Text(
                    stringResource(Res.string.tour_listen_privacy),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        MissedWord(ayah)
    }
}

/** «مالك يوم الدين» with its middle word in red over a dashed line, as a review marks a skipped word. */
@Composable
private fun MissedWord(ayah: String?) {
    val red = AyWaBayanThemeTokens.colors.redText
    val words = ayah?.split(' ').orEmpty()
    if (words.size != MISSED_AYAH_WORDS) {
        SampleLines(1, Modifier.fillMaxWidth().height(36.dp))
        return
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        words.forEachIndexed { index, word ->
            val missed = index == 1
            Text(
                word,
                if (missed) {
                    Modifier.drawBehind {
                        val y = size.height - 4.dp.toPx()
                        val dash = 5.dp.toPx()
                        drawLine(
                            red,
                            Offset(0f, y),
                            Offset(size.width, y),
                            2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash / 2)),
                        )
                    }
                } else {
                    Modifier
                },
                style = quranStyle(19.sp),
                color = if (missed) red else AyWaBayanThemeTokens.colors.quranText,
            )
        }
    }
}

private const val PLAYED_AYAH = 4
private const val PLAYED_SHARE = 0.5f
private const val FATIHA_LENGTH = 7
private const val MISSED_AYAH_WORDS = 3
