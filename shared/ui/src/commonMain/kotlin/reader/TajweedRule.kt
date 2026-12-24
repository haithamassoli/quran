package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.haithamassoli.aywabayan.data.settings.TajweedFocus
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.tajweed_all
import com.haithamassoli.aywabayan.ui.resources.tajweed_connected
import com.haithamassoli.aywabayan.ui.resources.tajweed_connected_detail
import com.haithamassoli.aywabayan.ui.resources.tajweed_ghunnah
import com.haithamassoli.aywabayan.ui.resources.tajweed_heavy
import com.haithamassoli.aywabayan.ui.resources.tajweed_heavy_detail
import com.haithamassoli.aywabayan.ui.resources.tajweed_madds
import com.haithamassoli.aywabayan.ui.resources.tajweed_necessary
import com.haithamassoli.aywabayan.ui.resources.tajweed_necessary_detail
import com.haithamassoli.aywabayan.ui.resources.tajweed_normal
import com.haithamassoli.aywabayan.ui.resources.tajweed_normal_detail
import com.haithamassoli.aywabayan.ui.resources.tajweed_permitted
import com.haithamassoli.aywabayan.ui.resources.tajweed_permitted_detail
import com.haithamassoli.aywabayan.ui.resources.tajweed_qalqalah
import com.haithamassoli.aywabayan.ui.resources.tajweed_silent
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// QCF 4 assigns rules to fixed CPAL slots. The key and the glyph layers always use the same colours.
// Each row names its ARGB pair and QCF palette indices. Splitting the table into numeric constants obscures the mapping.
@Suppress("MagicNumber")
internal enum class TajweedRule(
    val focus: TajweedFocus,
    val label: StringResource,
    private val light: Color,
    private val dark: Color,
    val slots: List<Int>,
    val detail: StringResource? = null,
    val madd: Boolean = false,
) {
    NORMAL(
        TajweedFocus.NORMAL,
        Res.string.tajweed_normal,
        Color(0xFF997000),
        Color(0xFFFFD266),
        listOf(5),
        Res.string.tajweed_normal_detail,
        madd = true,
    ),
    PERMITTED(
        TajweedFocus.PERMITTED,
        Res.string.tajweed_permitted,
        Color(0xFFD45A00),
        Color(0xFFFF984B),
        listOf(4),
        Res.string.tajweed_permitted_detail,
        madd = true,
    ),
    CONNECTED(
        TajweedFocus.CONNECTED,
        Res.string.tajweed_connected,
        Color(0xFFE00026),
        Color(0xFFFF80A4),
        listOf(9),
        Res.string.tajweed_connected_detail,
        madd = true,
    ),
    NECESSARY(
        TajweedFocus.NECESSARY,
        Res.string.tajweed_necessary,
        Color(0xFF8C0033),
        Color(0xFFFF5050),
        listOf(3),
        Res.string.tajweed_necessary_detail,
        madd = true,
    ),
    GHUNNAH(TajweedFocus.GHUNNAH, Res.string.tajweed_ghunnah, Color(0xFF008339), Color(0xFF4AD783), listOf(6)),
    QALQALAH(TajweedFocus.QALQALAH, Res.string.tajweed_qalqalah, Color(0xFF0085AE), Color(0xFF40DFFF), listOf(8)),

    // A letter has one colour in the fonts: a heavy one that also bounces, the qaf of «خَلَقْنَا», is QALQALAH's alone.
    HEAVY(
        TajweedFocus.HEAVY,
        Res.string.tajweed_heavy,
        Color(0xFF4145CC),
        Color(0xFF91A3FF),
        listOf(7),
        Res.string.tajweed_heavy_detail,
    ),
    SILENT(TajweedFocus.SILENT, Res.string.tajweed_silent, Color(0xFF797979), Color(0xFF9D9D9D), listOf(1, 2, 15)),
    ;

    fun color(night: Boolean) = if (night) dark else light
}

/**
 * What takes the page's ink: the plain letters (0), the outlines (14), and parts of four words the fonts keep in a black
 * of their own (13, «وَٱلنَّسْلَ» on page 32), which a dark page would hide.
 */
private val InkSlots = listOf(0, 13, 14)

/**
 * Only touch the verified font's default palette, in memory. CPAL stores each colour as BGRA. The rules out of [focus]
 * take the ink.
 */
internal fun ByteArray.applyTajweedPalette(
    offset: Int,
    night: Boolean,
    ink: Color,
    focus: TajweedFocus = TajweedFocus.ALL,
) {
    fun paint(
        slot: Int,
        color: Color,
    ) {
        val argb = color.toArgb()
        for (channel in 0 until Int.SIZE_BYTES) {
            this[offset + slot * Int.SIZE_BYTES + channel] = (argb ushr (channel * Byte.SIZE_BITS)).toByte()
        }
    }
    InkSlots.forEach { paint(it, ink) }
    TajweedRule.entries.forEach { rule ->
        val color = if (rule in focus.rules) rule.color(night) else ink
        rule.slots.forEach { paint(it, color) }
    }
}

/** The rules that keep their colour. */
internal val TajweedFocus.rules: List<TajweedRule>
    get() =
        when (this) {
            TajweedFocus.ALL -> TajweedRule.entries
            TajweedFocus.MADDS -> TajweedRule.entries.filter { it.madd }
            else -> TajweedRule.entries.filter { it.focus == this }
        }

@Composable
internal fun TajweedFocus.name(): String =
    stringResource(
        when (this) {
            TajweedFocus.ALL -> Res.string.tajweed_all
            TajweedFocus.MADDS -> Res.string.tajweed_madds
            else -> rules.single().label
        },
    )

/** What a line under the name adds: the counts of a madd, or what the colour leaves out. */
internal val TajweedFocus.detail: StringResource? get() = rules.singleOrNull()?.detail
