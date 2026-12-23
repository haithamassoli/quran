package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import com.haithamassoli.aywabayan.core.practice.CheckGroup
import com.haithamassoli.aywabayan.core.practice.Madd
import com.haithamassoli.aywabayan.core.practice.MaddRule
import com.haithamassoli.aywabayan.core.practice.Slip
import com.haithamassoli.aywabayan.core.practice.vowelId
import com.haithamassoli.aywabayan.core.text.toArabicIndicDigits
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.madd_counts
import com.haithamassoli.aywabayan.ui.resources.madd_two
import com.haithamassoli.aywabayan.ui.resources.madd_under_two
import com.haithamassoli.aywabayan.ui.resources.madd_wants_arid
import com.haithamassoli.aywabayan.ui.resources.madd_wants_lazim
import com.haithamassoli.aywabayan.ui.resources.madd_wants_muttasil
import com.haithamassoli.aywabayan.ui.resources.madd_wants_muttasil_stopped
import com.haithamassoli.aywabayan.ui.resources.note_left_out
import com.haithamassoli.aywabayan.ui.resources.note_madd
import com.haithamassoli.aywabayan.ui.resources.note_slip
import com.haithamassoli.aywabayan.ui.resources.tip_ain
import com.haithamassoli.aywabayan.ui.resources.tip_arid
import com.haithamassoli.aywabayan.ui.resources.tip_dad
import com.haithamassoli.aywabayan.ui.resources.tip_dal
import com.haithamassoli.aywabayan.ui.resources.tip_dhal
import com.haithamassoli.aywabayan.ui.resources.tip_ghain
import com.haithamassoli.aywabayan.ui.resources.tip_ghunna
import com.haithamassoli.aywabayan.ui.resources.tip_ha
import com.haithamassoli.aywabayan.ui.resources.tip_hah
import com.haithamassoli.aywabayan.ui.resources.tip_hamza
import com.haithamassoli.aywabayan.ui.resources.tip_kaf
import com.haithamassoli.aywabayan.ui.resources.tip_khah
import com.haithamassoli.aywabayan.ui.resources.tip_lazim
import com.haithamassoli.aywabayan.ui.resources.tip_letter
import com.haithamassoli.aywabayan.ui.resources.tip_long_vowel
import com.haithamassoli.aywabayan.ui.resources.tip_madd
import com.haithamassoli.aywabayan.ui.resources.tip_muttasil
import com.haithamassoli.aywabayan.ui.resources.tip_muttasil_stopped
import com.haithamassoli.aywabayan.ui.resources.tip_qaf
import com.haithamassoli.aywabayan.ui.resources.tip_qalqalah
import com.haithamassoli.aywabayan.ui.resources.tip_sad
import com.haithamassoli.aywabayan.ui.resources.tip_shadda
import com.haithamassoli.aywabayan.ui.resources.tip_shin
import com.haithamassoli.aywabayan.ui.resources.tip_short_vowel
import com.haithamassoli.aywabayan.ui.resources.tip_sin
import com.haithamassoli.aywabayan.ui.resources.tip_ta
import com.haithamassoli.aywabayan.ui.resources.tip_tafkheem
import com.haithamassoli.aywabayan.ui.resources.tip_tah
import com.haithamassoli.aywabayan.ui.resources.tip_tha
import com.haithamassoli.aywabayan.ui.resources.tip_vowel_length
import com.haithamassoli.aywabayan.ui.resources.tip_zah
import com.haithamassoli.aywabayan.ui.resources.tip_zay
import com.haithamassoli.aywabayan.ui.resources.vowel_alif
import com.haithamassoli.aywabayan.ui.resources.vowel_damma
import com.haithamassoli.aywabayan.ui.resources.vowel_fatha
import com.haithamassoli.aywabayan.ui.resources.vowel_kasra
import com.haithamassoli.aywabayan.ui.resources.vowel_waw
import com.haithamassoli.aywabayan.ui.resources.vowel_ya
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * What a note on the pronunciation tells the reader besides its kind: the sound heard for the one expected or the
 * length of a madd, and one line on how to make it.
 */

/** «سُمعت ك والمطلوب ق». A vowel goes by its name: its sign alone is hard to see. */
@Composable
internal fun Slip.text(): String {
    val wanted = soundName(expected)
    return heard?.let { stringResource(Res.string.note_slip, soundName(it), wanted) }
        ?: stringResource(Res.string.note_left_out, wanted)
}

/** «سُمع المدّ نحو ٣ حركات والمطلوب ٤ أو ٥ حركات». */
@Composable
internal fun Madd.text(): String {
    val length =
        when (held) {
            Madd.UNDER_TWO -> stringResource(Res.string.madd_under_two)
            2 -> stringResource(Res.string.madd_two)
            else -> stringResource(Res.string.madd_counts, held.toArabicIndicDigits())
        }
    return stringResource(Res.string.note_madd, length, stringResource(rule.wanted))
}

private val MaddRule.wanted
    get() =
        when (this) {
            MaddRule.MUTTASIL -> Res.string.madd_wants_muttasil
            MaddRule.MUTTASIL_STOPPED -> Res.string.madd_wants_muttasil_stopped
            MaddRule.LAZIM -> Res.string.madd_wants_lazim
            MaddRule.ARID -> Res.string.madd_wants_arid
        }

/** Which madd it is and how to know it: what the counts asked for come from. */
private val MaddRule.tip
    get() =
        when (this) {
            MaddRule.MUTTASIL -> Res.string.tip_muttasil
            MaddRule.MUTTASIL_STOPPED -> Res.string.tip_muttasil_stopped
            MaddRule.LAZIM -> Res.string.tip_lazim
            MaddRule.ARID -> Res.string.tip_arid
        }

@Composable
private fun soundName(sign: String): String = VOWEL_NAMES[vowelId(sign)]?.let { stringResource(it) } ?: sign

/** How the sound of a note is made; `null` for a mistake of memory, which needs no such advice. */
internal fun tipFor(
    kind: String,
    slip: Slip?,
    madd: Madd? = null,
): StringResource? =
    when (CheckGroup.ofClass(kind)) {
        CheckGroup.LETTERS -> LETTER_TIPS[slip?.expected] ?: Res.string.tip_letter
        else -> madd?.rule?.tip ?: KIND_TIPS[kind]
    }

private val VOWEL_NAMES =
    mapOf(
        "fatha" to Res.string.vowel_fatha,
        "kasra" to Res.string.vowel_kasra,
        "damma" to Res.string.vowel_damma,
        "alif" to Res.string.vowel_alif,
        "ya" to Res.string.vowel_ya,
        "waw" to Res.string.vowel_waw,
    )

private val LETTER_TIPS =
    mapOf(
        "ق" to Res.string.tip_qaf,
        "ك" to Res.string.tip_kaf,
        "ص" to Res.string.tip_sad,
        "س" to Res.string.tip_sin,
        "ض" to Res.string.tip_dad,
        "د" to Res.string.tip_dal,
        "ط" to Res.string.tip_tah,
        "ت" to Res.string.tip_ta,
        "ح" to Res.string.tip_hah,
        "ه" to Res.string.tip_ha,
        "ع" to Res.string.tip_ain,
        "ء" to Res.string.tip_hamza,
        "غ" to Res.string.tip_ghain,
        "خ" to Res.string.tip_khah,
        "ذ" to Res.string.tip_dhal,
        "ث" to Res.string.tip_tha,
        "ظ" to Res.string.tip_zah,
        "ز" to Res.string.tip_zay,
        "ش" to Res.string.tip_shin,
    )

private val KIND_TIPS =
    mapOf(
        "short_vowel" to Res.string.tip_short_vowel,
        "long_vowel" to Res.string.tip_long_vowel,
        "vowel_length" to Res.string.tip_vowel_length,
        "missing_shadda" to Res.string.tip_shadda,
        "madd_natural" to Res.string.tip_madd,
        "tafkheem" to Res.string.tip_tafkheem,
        "ghunna" to Res.string.tip_ghunna,
        "qalqalah" to Res.string.tip_qalqalah,
    )
