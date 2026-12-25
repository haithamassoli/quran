package com.haithamassoli.aywabayan.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotation
import com.haithamassoli.aywabayan.data.annotations.TafsirAnnotationRepository
import com.haithamassoli.aywabayan.ui.annotations.AnnotationStatus
import com.haithamassoli.aywabayan.ui.designsystem.LocalNotices
import com.haithamassoli.aywabayan.ui.designsystem.attemptOrNull
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.annotations_changed
import com.haithamassoli.aywabayan.ui.resources.annotations_delete
import com.haithamassoli.aywabayan.ui.resources.annotations_not_installed
import com.haithamassoli.aywabayan.ui.resources.annotations_unreadable
import com.haithamassoli.aywabayan.ui.resources.ic_delete
import com.haithamassoli.aywabayan.ui.resources.ic_info
import com.haithamassoli.aywabayan.ui.resources.saved_error
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// What «التظليلات» and «الملاحظات» both say of an annotation whose passage the tafsir can no longer show, and the way
// to delete it: the tafsir, where every other annotation is changed, has no place left for it.

/** Why the passage of a row cannot be shown, or nothing when it can. */
@Composable
internal fun StatusBadge(status: AnnotationStatus) {
    when (status) {
        AnnotationStatus.Changed -> Badge(Res.string.annotations_changed)
        AnnotationStatus.NotInstalled -> Badge(Res.string.annotations_not_installed)
        AnnotationStatus.Unreadable -> Badge(Res.string.annotations_unreadable)
        else -> Unit
    }
}

@Composable
internal fun DeleteAnnotation(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), modifier = modifier) {
        Icon(
            painterResource(Res.drawable.ic_delete),
            stringResource(Res.string.annotations_delete),
            tint = AyWaBayanThemeTokens.colors.redText,
        )
    }
}

/** Deletes an annotation, and says so when it could not. */
@Composable
internal fun rememberAnnotationRemover(repository: TafsirAnnotationRepository): (TafsirAnnotation) -> Unit {
    val scope = rememberCoroutineScope()
    val notices = LocalNotices.current
    val failed = stringResource(Res.string.saved_error)
    return remember(repository, scope, notices, failed) {
        { annotation ->
            scope.launch { attemptOrNull({ repository.remove(annotation.id) }) { notices?.say(failed) } }
        }
    }
}

@Composable
private fun Badge(text: StringResource) {
    val colors = AyWaBayanThemeTokens.colors
    Row(
        Modifier
            .background(
                colors.tertiaryBackground,
                RoundedCornerShape(8.dp),
            ).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(Res.drawable.ic_info), null, Modifier.size(12.dp), tint = colors.secondaryText)
        Text(stringResource(text), fontSize = 12.sp, color = colors.secondaryText)
    }
}
