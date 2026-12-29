package com.haithamassoli.aywabayan.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.designsystem.components.Chevron
import com.haithamassoli.aywabayan.ui.designsystem.components.RoundCard
import com.haithamassoli.aywabayan.ui.designsystem.components.arabicReference
import com.haithamassoli.aywabayan.ui.designsystem.components.withoutQuranMarks
import com.haithamassoli.aywabayan.ui.pack.rememberQuranFont
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_menu_book
import com.haithamassoli.aywabayan.ui.resources.reader_page_number
import com.haithamassoli.aywabayan.ui.resources.search_place_ayah
import com.haithamassoli.aywabayan.ui.resources.search_place_hizb
import com.haithamassoli.aywabayan.ui.resources.search_place_line
import com.haithamassoli.aywabayan.ui.resources.search_place_page
import com.haithamassoli.aywabayan.ui.resources.search_place_start
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The place a query names in full: one row, which the search key opens too, over the words it starts with. */
@Composable
internal fun FoundPlace(
    place: SearchHit,
    side: Dp,
    open: (SearchHit) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        // The longest ayah is higher than a phone.
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(resultInsets(side))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        RoundCard(onClick = { open(place) }, color = scheme.primaryContainer) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(48.dp).background(scheme.primary.copy(alpha = TILE_ALPHA), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) { Icon(painterResource(Res.drawable.ic_menu_book), null, Modifier.size(24.dp), scheme.primary) }
                Column(Modifier.weight(1f)) {
                    Text(place.name(), style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(place.way(), style = MaterialTheme.typography.bodyMedium)
                }
                Chevron()
            }
            place.opening()?.let {
                Text(
                    it.withoutQuranMarks(),
                    Modifier.padding(top = 8.dp),
                    fontFamily = rememberQuranFont(),
                    fontSize = 18.sp,
                    lineHeight = 36.sp,
                )
            }
        }
    }
}

/** «البقرة: ٢٥٥», «الصفحة ٥٠», «الحزب ٥». */
@Composable
private fun SearchHit.name(): String =
    when (this) {
        is SearchHit.Ayah -> ayah.key.arabicReference()

        is SearchHit.Page -> stringResource(Res.string.reader_page_number, page.toArabicIndicDigits())

        is SearchHit.Surah -> surah.nameArabic

        is SearchHit.Juz -> juz.title

        // A quarter's own title says which of the hizb it is.
        is SearchHit.Quarter -> stringResource(Res.string.search_place_hizb, quarter.hizb.toArabicIndicDigits())
    }

/** «انتقل إلى الآية · الصفحة ٤٢». */
@Composable
private fun SearchHit.way(): String {
    val label =
        when (this) {
            is SearchHit.Ayah -> Res.string.search_place_ayah
            is SearchHit.Page -> Res.string.search_place_page
            is SearchHit.Surah, is SearchHit.Juz, is SearchHit.Quarter -> Res.string.search_place_start
        }
    val at =
        if (this is SearchHit.Page) {
            surahNames.joinToString("، ")
        } else {
            stringResource(Res.string.reader_page_number, page.toArabicIndicDigits())
        }
    return stringResource(Res.string.search_place_line, stringResource(label), at)
}

private fun SearchHit.opening(): String? =
    when (this) {
        is SearchHit.Ayah -> ayah.text
        is SearchHit.Juz -> text
        is SearchHit.Quarter -> quarter.startText
        is SearchHit.Page, is SearchHit.Surah -> null
    }

private const val TILE_ALPHA = 0.14f
