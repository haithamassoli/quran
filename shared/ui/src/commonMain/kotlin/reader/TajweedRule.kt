package com.haithamassoli.aywabayan.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.components.AppDialog
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.downloads.TajweedActions
import com.haithamassoli.aywabayan.ui.downloads.TajweedDownload
import com.haithamassoli.aywabayan.ui.downloads.TajweedRow
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_palette
import com.haithamassoli.aywabayan.ui.resources.settings_dialog_close
import com.haithamassoli.aywabayan.ui.resources.tajweed_connected
import com.haithamassoli.aywabayan.ui.resources.tajweed_ghunnah
import com.haithamassoli.aywabayan.ui.resources.tajweed_heavy
import com.haithamassoli.aywabayan.ui.resources.tajweed_key
import com.haithamassoli.aywabayan.ui.resources.tajweed_necessary
import com.haithamassoli.aywabayan.ui.resources.tajweed_normal
import com.haithamassoli.aywabayan.ui.resources.tajweed_permitted
import com.haithamassoli.aywabayan.ui.resources.tajweed_qalqalah
import com.haithamassoli.aywabayan.ui.resources.tajweed_silent
import com.haithamassoli.aywabayan.ui.resources.tajweed_source
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

// QCF 4 assigns rules to fixed CPAL slots. The key and the glyph layers always use the same colours.
// Each row names its ARGB pair and QCF palette indices. Splitting the table into numeric constants obscures the mapping.
@Suppress("MagicNumber")
internal enum class TajweedRule(
    val label: StringResource,
    private val light: Color,
    private val dark: Color,
    val slots: List<Int>,
) {
    NORMAL(Res.string.tajweed_normal, Color(0xFF997000), Color(0xFFFFD266), listOf(5)),
    PERMITTED(Res.string.tajweed_permitted, Color(0xFFD45A00), Color(0xFFFF984B), listOf(4)),
    CONNECTED(Res.string.tajweed_connected, Color(0xFFE00026), Color(0xFFFF80A4), listOf(9)),
    NECESSARY(Res.string.tajweed_necessary, Color(0xFF8C0033), Color(0xFFFF5050), listOf(3)),
    GHUNNAH(Res.string.tajweed_ghunnah, Color(0xFF008339), Color(0xFF4AD783), listOf(6)),
    QALQALAH(Res.string.tajweed_qalqalah, Color(0xFF0085AE), Color(0xFF40DFFF), listOf(8)),
    HEAVY(Res.string.tajweed_heavy, Color(0xFF4145CC), Color(0xFF91A3FF), listOf(7)),
    SILENT(Res.string.tajweed_silent, Color(0xFF797979), Color(0xFF9D9D9D), listOf(1, 2, 15)),
    ;

    fun color(night: Boolean) = if (night) dark else light
}

/**
 * What takes the page's ink: the plain letters (0), the outlines (14), and parts of four words the fonts keep in a black
 * of their own (13, «وَٱلنَّسْلَ» on page 32), which a dark page would hide.
 */
private val InkSlots = listOf(0, 13, 14)

/** Only touch the verified font's default palette, in memory. CPAL stores each colour as BGRA. */
internal fun ByteArray.applyTajweedPalette(
    offset: Int,
    night: Boolean,
    ink: Color,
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
    TajweedRule.entries.forEach { rule -> rule.slots.forEach { paint(it, rule.color(night)) } }
}

@Composable
internal fun TajweedKeyButton(
    onOpen: () -> Unit,
    popups: ReaderPopups,
) {
    var open by remember { mutableStateOf(false) }
    popups.Track(open)
    val title = stringResource(Res.string.tajweed_key)
    val colors = AyWaBayanThemeTokens.colors
    IconButton(onClick = {
        onOpen()
        open = true
    }) {
        Icon(painterResource(Res.drawable.ic_palette), title, tint = colors.tint)
    }
    if (open) {
        AppDialog(
            onDismissRequest = { open = false },
            title = { Text(title, style = MaterialTheme.typography.headlineSmallEmphasized) },
            containerColor = colors.quranBackground,
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TajweedRule.entries.forEach { rule ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Spacer(Modifier.size(18.dp).background(rule.color(colors.isDark), CircleShape))
                            Text(
                                stringResource(rule.label),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.text,
                            )
                        }
                    }
                    val download = koinInject<TajweedDownload>()
                    val status by download.status.collectAsStateWithLifecycle()
                    TajweedRow(
                        status,
                        TajweedActions(download::download, download::cancel),
                        // The dialog has the colour of the page, on which a settings row would not show in every theme.
                        colors = settingsItemColors(colors.quranSecondaryBackground),
                    )
                    Text(
                        stringResource(Res.string.tajweed_source),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.text,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(Res.string.settings_dialog_close)) }
            },
        )
    }
}
