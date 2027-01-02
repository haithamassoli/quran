package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.haithamassoli.aywabayan.core.SurahInfo
import com.haithamassoli.aywabayan.core.practice.Reciter
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.AnimatedKind
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.rememberReducedMotion
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_delete_recitation_detail
import com.haithamassoli.aywabayan.ui.resources.downloads_downloading
import com.haithamassoli.aywabayan.ui.resources.downloads_waiting
import com.haithamassoli.aywabayan.ui.resources.ic_check
import com.haithamassoli.aywabayan.ui.resources.ic_download_recitation
import com.haithamassoli.aywabayan.ui.resources.ic_study_close
import com.haithamassoli.aywabayan.ui.resources.listening_download_complete
import com.haithamassoli.aywabayan.ui.resources.listening_surah_cancel
import com.haithamassoli.aywabayan.ui.resources.listening_surah_download
import com.haithamassoli.aywabayan.ui.resources.listening_surah_failed
import com.haithamassoli.aywabayan.ui.resources.listening_surah_remove
import com.haithamassoli.aywabayan.ui.resources.listening_surah_remove_confirm
import com.haithamassoli.aywabayan.ui.resources.saved_cancel
import com.haithamassoli.aywabayan.ui.resources.study_tafsir_manager_delete_confirm
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// One surah's download in the surah list: a single button at the end of its row, whose picture says how far it is
// and which does the one thing left to do: download, stop or delete.

/** What the download says under the surah's name; null when the row has something else to say. */
@Composable
internal fun SurahDownload.note(): String? =
    when (this) {
        is SurahDownload.Missing -> {
            if (failed) stringResource(Res.string.listening_surah_failed) else null
        }

        SurahDownload.Waiting -> {
            stringResource(Res.string.downloads_waiting)
        }

        is SurahDownload.Running -> {
            stringResource(Res.string.downloads_downloading, (progress * PERCENT).toInt().toArabicIndicDigits())
        }

        SurahDownload.Saved -> {
            null
        }
    }

/** What pressing the button does, in words. */
@Composable
private fun SurahDownload.action(surah: SurahInfo): String =
    stringResource(
        when (this) {
            is SurahDownload.Missing -> Res.string.listening_surah_download
            SurahDownload.Waiting, is SurahDownload.Running -> Res.string.listening_surah_cancel
            SurahDownload.Saved -> Res.string.listening_surah_remove
        },
        surah.nameArabic,
    )

/** One button through all its pictures, so a screen reader's focus stays on it from the download to the tick. */
@Composable
internal fun SurahDownloadButton(
    surah: SurahInfo,
    download: SurahDownload,
    onClick: () -> Unit,
) {
    val action = download.action(surah)
    val saved = if (download == SurahDownload.Saved) stringResource(Res.string.listening_download_complete) else null
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier =
            Modifier.semantics {
                contentDescription = action
                saved?.let { stateDescription = it }
            },
    ) {
        SurahDownloadIcon(download)
    }
}

/** The picture alone, for a row that is itself the button: it then says what a press does. */
@Composable
internal fun SurahDownloadMark(
    surah: SurahInfo,
    download: SurahDownload,
) {
    val action = download.action(surah)
    SurahDownloadIcon(download, Modifier.semantics { contentDescription = action })
}

@Composable
private fun SurahDownloadIcon(
    download: SurahDownload,
    modifier: Modifier = Modifier,
) {
    val still = rememberReducedMotion()
    val fade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val scale = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    AnimatedKind(
        download,
        // The ring grows; it does not enter again at each percent, nor when its turn comes.
        kind = { if (it is SurahDownload.Running) SurahDownload.Waiting::class else it::class },
        transitionSpec = {
            if (still) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                fadeIn(fade) + scaleIn(scale, SMALL) togetherWith fadeOut(fade) + scaleOut(scale, SMALL)
            }
        },
        contentAlignment = Alignment.Center,
        modifier,
    ) { shown ->
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            when (shown) {
                is SurahDownload.Missing -> {
                    Icon(
                        painterResource(Res.drawable.ic_download_recitation),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SurahDownload.Waiting, is SurahDownload.Running -> {
                    Ring((shown as? SurahDownload.Running)?.progress ?: 0f)
                }

                SurahDownload.Saved -> {
                    Icon(
                        painterResource(Res.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).size(24.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

/** How much of the surah has arrived, around the ✕ that stops it. */
@Composable
private fun Ring(progress: Float) {
    val shown by animateFloatAsState(progress, MaterialTheme.motionScheme.defaultEffectsSpec())
    Box(contentAlignment = Alignment.Center) {
        CircularWavyProgressIndicator(
            progress = { shown },
            modifier = Modifier.size(40.dp),
            color = MaterialTheme.colorScheme.primary,
            // Seen on the chosen row's filled colour too.
            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = TRACK),
        )
        Icon(
            painterResource(Res.drawable.ic_study_close),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** The question before a downloaded surah is deleted. */
@Composable
internal fun SurahRemovalDialog(
    surah: SurahInfo,
    reciter: Reciter,
    dismiss: () -> Unit,
    remove: () -> Unit,
) {
    AppDialog(
        onDismissRequest = dismiss,
        title = {
            Text(stringResource(Res.string.listening_surah_remove_confirm, surah.nameArabic, reciter.name))
        },
        text = { Text(stringResource(Res.string.downloads_delete_recitation_detail)) },
        dismissButton = {
            TextButton(onClick = dismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.saved_cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    dismiss()
                    remove()
                },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(
                    stringResource(Res.string.study_tafsir_manager_delete_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
    )
}

private const val PERCENT = 100

/** How strong the rest of the ring is beside the part that has arrived. */
private const val TRACK = 0.22f

/** Where a new picture grows from, and an old one shrinks to. */
private const val SMALL = 0.6f
