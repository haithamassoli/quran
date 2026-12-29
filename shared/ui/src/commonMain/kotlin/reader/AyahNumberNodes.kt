package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.IntRect
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.Surahs
import com.haithamassoli.aywabayan.core.mushaf.MushafPage
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.reader.rendering.PageGeometry
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.reader_ayah_actions
import com.haithamassoli.aywabayan.ui.resources.reader_study_words
import com.haithamassoli.aywabayan.ui.resources.study_surah_caption
import com.haithamassoli.aywabayan.ui.resources.surah_info
import org.jetbrains.compose.resources.stringResource

/**
 * What TalkBack and VoiceOver find on a drawn mushaf page, which is one picture to them: a node on each ayah number,
 * named by the ayah («البقرة: ٦٢»), in the order of the Quran. Its action «خيارات الآية» opens the ayah's actions, as
 * a tap on the number does, and its action «دراسة الكلمات» the study of the ayah's first word, as a long press on a
 * word does.
 *
 * The surahs the page names have a node too, before the numbers: the names in its header and the banners. A banner is
 * met where its surah begins, before the first number after it.
 *
 * The nodes only describe: they take no touch, so the page's own gestures ([MushafPageView]) stay as they are. Never
 * shown in the memorization, whose hidden words they would read out.
 *
 * @param practicing the memorization is on: no node at all.
 * @param onActions opens the actions of an ayah; `null` for no node on the numbers, where a tap on one does not open
 *   them either: beside the text the surahs keep theirs.
 * @param onSurah opens the card of a surah the page names; `null` for none on [surahs].
 * @param modifier the size of the page's content, in which the image area stands at [PageGeometry.imageLeft] and
 *   [PageGeometry.imageTop].
 */
@Composable
internal fun AyahNumberNodes(
    page: MushafPage?,
    geometry: PageGeometry,
    practicing: Boolean,
    onActions: ((AyahKey) -> Unit)?,
    onStudy: (AyahKey) -> Unit,
    surahs: SurahNames?,
    onSurah: SurahPresses?,
    modifier: Modifier = Modifier,
) {
    if (page == null || practicing) return
    val places = remember(page, geometry) { page.ayahNumberPlaces(geometry) }
    // The frames count from the page's left edge, so the nodes are placed from it too: the RTL layout's TopStart
    // would start them at the right edge and push every node past the page, out of the screen reader's reach.
    Box(modifier.semantics { isTraversalGroup = true }, contentAlignment = AbsoluteAlignment.TopLeft) {
        if (onActions != null) NumberNodes(places, onActions, onStudy)
        if (surahs != null && onSurah != null) SurahNameNodes(surahs, places, onSurah)
    }
}

@Composable
private fun NumberNodes(
    places: List<AyahNumberPlace>,
    onActions: (AyahKey) -> Unit,
    onStudy: (AyahKey) -> Unit,
) {
    val actions = stringResource(Res.string.reader_ayah_actions)
    val study = stringResource(Res.string.reader_study_words)
    val density = LocalDensity.current
    places.forEachIndexed { index, (ayah, frame) ->
        val size = with(density) { Modifier.size(frame.width.toDp(), frame.height.toDp()) }
        val name = ayah.arabicReference()
        Box(
            Modifier
                .absoluteOffset { frame.topLeft }
                .then(size)
                .semantics {
                    contentDescription = name
                    role = Role.Button
                    // The order of the Quran, not of the places: two numbers on one line would otherwise follow
                    // the layout direction.
                    traversalIndex = index.toFloat()
                    onClick(label = actions) {
                        onActions(ayah)
                        true
                    }
                    customActions =
                        listOf(
                            CustomAccessibilityAction(study) {
                                onStudy(ayah)
                                true
                            },
                        )
                },
        )
    }
}

@Composable
private fun SurahNameNodes(
    surahs: SurahNames,
    numbers: List<AyahNumberPlace>,
    onSurah: SurahPresses,
) {
    val card = stringResource(Res.string.surah_info)
    val density = LocalDensity.current
    surahs.places.forEach { (surah, frame, banner) ->
        val name = Surahs.get(surah)?.nameArabic ?: return@forEach
        val label = stringResource(Res.string.study_surah_caption, name)
        val before = if (banner) numbers.count { it.ayah.surah < surah } else 0
        Box(
            Modifier
                .absoluteOffset { frame.topLeft }
                .then(with(density) { Modifier.size(frame.width.toDp(), frame.height.toDp()) })
                .semantics {
                    contentDescription = label
                    role = Role.Button
                    // Between the numbers, which count from 0.
                    traversalIndex = before - if (banner) BEFORE_NUMBER else HEADER_FIRST
                    onClick(label = card) {
                        onSurah.longPress(surahs.pageNumber, surah)
                        true
                    }
                },
        )
    }
}

private const val BEFORE_NUMBER = 0.5f
private const val HEADER_FIRST = 0.75f

/** Where the number of [ayah] stands, in the page's content: the image area's place added to its [frame]. */
internal data class AyahNumberPlace(
    val ayah: AyahKey,
    val frame: IntRect,
)

/** The numbers of this page in the order of the Quran, with their frames in the page's content. */
internal fun MushafPage.ayahNumberPlaces(geometry: PageGeometry): List<AyahNumberPlace> =
    markers
        .sortedBy { it.ayah }
        .map { AyahNumberPlace(it.ayah, geometry.markerRect(it).translate(geometry.imageLeft, geometry.imageTop)) }
