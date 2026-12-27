package com.haithamassoli.aywabayan.ui.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.thmanyah_sans_bold
import com.haithamassoli.aywabayan.ui.resources.thmanyah_sans_medium
import com.haithamassoli.aywabayan.ui.resources.thmanyah_sans_regular
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.FontResource

/**
 * Thmanyah Sans, the face of everything the app writes that is not Quran text; that has the pack's fonts
 * ([com.haithamassoli.aywabayan.ui.pack.rememberQuranFont]).
 *
 * [AyWaBayanTheme] sets it on every typography style. Only a style built from nothing, such as one for a
 * `TextMeasurer`, has to name it. Three weights, the ones the styles ask for: the family has no 600, so a semi-bold
 * text takes the bold file. The files are the publisher's own, since the licence of the font allows no change to them.
 *
 * Kept for the life of the process. On Android every call of `Font` opens its file and builds the typeface again, on the
 * main thread, and the theme calls at each change of its colours: twice in a start with colours the reader chose.
 */
@Composable
internal fun rememberAppFont(): FontFamily {
    loaded?.let { return it }
    val regular = appFont(Res.font.thmanyah_sans_regular, FontWeight.Normal)
    val medium = appFont(Res.font.thmanyah_sans_medium, FontWeight.Medium)
    val bold = appFont(Res.font.thmanyah_sans_bold, FontWeight.Bold)
    return FontFamily(regular, medium, bold).also { loaded = it }
}

private var loaded: FontFamily? = null

// No variation settings: the default ones ask for a weight axis, which these static files do not have.
@Composable
private fun appFont(
    resource: FontResource,
    weight: FontWeight,
) = Font(resource, weight, variationSettings = FontVariation.Settings())

/**
 * [this] style with the long final letters Thmanyah Sans draws for headings. The largest styles of the theme (display,
 * headline and the large title) have them already; a smaller text that heads a section asks for them here. A row of a
 * list does not: there the strokes run into one another from line to line.
 */
internal fun TextStyle.asHeading(): TextStyle = copy(fontFeatureSettings = HEADING_FEATURES)

/** A large style without those letters, for a text that is a value and no heading: a time, a size, an initial. */
internal fun TextStyle.asPlain(): TextStyle = copy(fontFeatureSettings = null)

/**
 * The font's stylistic alternates: the web app sets the same on `h1` to `h6`. Without the quotes CSS puts around the
 * name: Android reads both, iOS silently drops a quoted one.
 */
internal const val HEADING_FEATURES = "salt 1"

/**
 * [this] style for a word of the Quran in the study texts' spelling, which is not the one the mushaf's fonts are made
 * for: in the system's face rather than the interface's, and without the headings' letters.
 */
internal fun TextStyle.asQuranWord(): TextStyle = copy(fontFamily = FontFamily.Default, fontFeatureSettings = null)
