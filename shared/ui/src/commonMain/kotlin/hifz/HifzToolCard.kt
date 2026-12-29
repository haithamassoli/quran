package com.haithamassoli.aywabayan.ui.hifz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.hifz.HifzRecord
import com.haithamassoli.aywabayan.core.hifz.on
import com.haithamassoli.aywabayan.data.hifz.HifzRepository
import com.haithamassoli.aywabayan.ui.designsystem.components.Chevron
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.hifz_finished_title
import com.haithamassoli.aywabayan.ui.resources.hifz_next_run
import com.haithamassoli.aywabayan.ui.resources.hifz_summary
import com.haithamassoli.aywabayan.ui.resources.hifz_title
import com.haithamassoli.aywabayan.ui.resources.ic_hifz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The way to «حفظي» from the memorization's tools: a ring of today's portion and what is next in it, or an invitation
 * to begin.
 *
 * @param compact a short row in the tools sheet, with a small ring; the panel of two panes has room for the card.
 */
@Composable
internal fun HifzToolCard(
    enabled: Boolean = true,
    compact: Boolean = false,
    open: () -> Unit,
) {
    val record = rememberPortion()
    val items = record?.sessionItems().orEmpty()
    val next = items.firstOrNull { !it.done }
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = open,
        enabled = enabled,
        shape = RoundedCornerShape(if (compact) 18.dp else 24.dp),
        color = scheme.primary,
        contentColor = scheme.onPrimary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 8.dp else 14.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val size = if (compact) 44.dp else 60.dp
            if (items.isEmpty()) {
                Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                    Icon(painterResource(Res.drawable.ic_hifz), null, Modifier.size(size / 2))
                }
            } else {
                PortionRing(
                    items.count { it.done },
                    items.size,
                    record?.plan?.quiet == true,
                    size = size,
                    color = scheme.onPrimary,
                    track = scheme.onPrimary.copy(alpha = TRACK_ALPHA),
                )
            }
            Column(Modifier.weight(1f)) {
                val typography = MaterialTheme.typography
                Text(
                    stringResource(Res.string.hifz_title),
                    style = if (compact) typography.titleSmallEmphasized else typography.titleMediumEmphasized,
                )
                Text(
                    when {
                        next != null -> stringResource(Res.string.hifz_next_run, placeOf(next).string())
                        items.isNotEmpty() -> stringResource(Res.string.hifz_finished_title)
                        else -> stringResource(Res.string.hifz_summary)
                    },
                    style = if (compact) typography.bodySmall else typography.bodyMedium,
                )
            }
            Chevron()
        }
    }
}

/** The record with today's portion, `null` until it is read. */
@Composable
private fun rememberPortion(): HifzRecord? {
    val hifz = koinInject<HifzRepository>()
    val logger = koinInject<Logger>()
    val today = rememberLocalDay()
    val record by produceState<HifzRecord?>(null, hifz, today) {
        hifz.record
            .map { it.on(today) }
            .flowOn(Dispatchers.Default)
            .catch { e -> logger.w(e) { "Could not read the portion for the tools" } }
            .collect { value = it }
    }
    return record
}

private const val TRACK_ALPHA = 0.28f
