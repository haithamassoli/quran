package com.haithamassoli.aywabayan.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haithamassoli.aywabayan.ui.designsystem.components.MenuCheck
import com.haithamassoli.aywabayan.ui.designsystem.components.settingsItemColors
import com.haithamassoli.aywabayan.ui.designsystem.theme.AyWaBayanThemeTokens
import com.haithamassoli.aywabayan.ui.designsystem.theme.asHeading
import com.haithamassoli.aywabayan.ui.reminders.DEVICE_CITY
import com.haithamassoli.aywabayan.ui.reminders.LocationProblem
import com.haithamassoli.aywabayan.ui.reminders.LocationStatus
import com.haithamassoli.aywabayan.ui.reminders.ReminderSettings
import com.haithamassoli.aywabayan.ui.reminders.Reminders
import com.haithamassoli.aywabayan.ui.reminders.place
import com.haithamassoli.aywabayan.ui.reminders.searchCities
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.ic_my_location
import com.haithamassoli.aywabayan.ui.resources.ic_refresh
import com.haithamassoli.aywabayan.ui.resources.ic_search
import com.haithamassoli.aywabayan.ui.resources.reminders_cities
import com.haithamassoli.aywabayan.ui.resources.reminders_coordinates
import com.haithamassoli.aywabayan.ui.resources.reminders_device_hint
import com.haithamassoli.aywabayan.ui.resources.reminders_device_location
import com.haithamassoli.aywabayan.ui.resources.reminders_locating
import com.haithamassoli.aywabayan.ui.resources.reminders_location
import com.haithamassoli.aywabayan.ui.resources.reminders_location_denied
import com.haithamassoli.aywabayan.ui.resources.reminders_location_failed
import com.haithamassoli.aywabayan.ui.resources.reminders_location_off
import com.haithamassoli.aywabayan.ui.resources.reminders_no_city
import com.haithamassoli.aywabayan.ui.resources.reminders_place
import com.haithamassoli.aywabayan.ui.resources.reminders_refresh_location
import com.haithamassoli.aywabayan.ui.resources.reminders_search_city
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** A city is chosen with one tap, which closes the sheet; the device's position takes a request and stays open. */
@Composable
internal fun LocationSheet(
    settings: ReminderSettings,
    close: () -> Unit,
) {
    val query = rememberTextFieldState()
    val text = query.text.toString()
    // Before a search the chosen city leads the list, where the reader sees it is the one in use.
    val cities =
        remember(text, settings.city) {
            val found = searchCities(text)
            val chosen = found.firstOrNull { it.id == settings.city }
            if (text.isBlank() && chosen != null) listOf(chosen) + (found - chosen) else found
        }
    SettingsSheet(Res.string.reminders_location, close) {
        DeviceLocationRow(settings)
        OutlinedTextField(
            state = query,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
            placeholder = { Text(stringResource(Res.string.reminders_search_city)) },
            leadingIcon = { Icon(painterResource(Res.drawable.ic_search), null) },
            lineLimits = TextFieldLineLimits.SingleLine,
            shape = CircleShape,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        )
        Text(
            stringResource(Res.string.reminders_cities),
            Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleSmallEmphasized.asHeading(),
            color = MaterialTheme.colorScheme.primary,
        )
        if (cities.isEmpty()) {
            Text(
                stringResource(Res.string.reminders_no_city),
                Modifier.fillMaxWidth().padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        LazyColumn(
            Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            items(cities, key = { it.id }) { city ->
                val chosen = city.id == settings.city
                val index = cities.indexOf(city)
                SegmentedListItem(
                    selected = chosen,
                    onClick = {
                        Reminders.location.cancel()
                        Reminders.save(Reminders.settings.value.copy(city = city.id))
                        close()
                    },
                    shapes = ListItemDefaults.segmentedShapes(index, cities.size),
                    colors = settingsItemColors(),
                    supportingContent = { Text(city.country) },
                    trailingContent = { MenuCheck(chosen) },
                ) {
                    Text(city.name)
                }
            }
        }
    }
}

@Composable
private fun DeviceLocationRow(settings: ReminderSettings) {
    val status by Reminders.location.status.collectAsStateWithLifecycle()
    val chosen = settings.city == DEVICE_CITY
    val locating = status == LocationStatus.Locating
    val summary =
        when (val current = status) {
            LocationStatus.Locating -> {
                stringResource(Res.string.reminders_locating)
            }

            is LocationStatus.Failed -> {
                stringResource(current.problem.message())
            }

            LocationStatus.Idle -> {
                if (chosen) {
                    placeLabel(
                        settings,
                    )
                } else {
                    stringResource(Res.string.reminders_device_hint)
                }
            }
        }
    SegmentedListItem(
        selected = chosen,
        onClick = { if (!locating) Reminders.location.locate() },
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        colors = settingsItemColors(),
        leadingContent = {
            Icon(
                painterResource(Res.drawable.ic_my_location),
                null,
                tint = AyWaBayanThemeTokens.colors.tint,
            )
        },
        supportingContent = { Text(summary, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) },
        verticalAlignment = Alignment.CenterVertically,
        trailingContent = {
            when {
                locating -> {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }

                chosen -> {
                    IconButton(onClick = Reminders.location::locate, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            painterResource(Res.drawable.ic_refresh),
                            stringResource(Res.string.reminders_refresh_location),
                            tint = AyWaBayanThemeTokens.colors.tint,
                        )
                    }
                }

                else -> {
                    MenuCheck(false)
                }
            }
        },
    ) {
        Text(stringResource(Res.string.reminders_device_location))
    }
}

private fun LocationProblem.message(): StringResource =
    when (this) {
        LocationProblem.DENIED -> Res.string.reminders_location_denied
        LocationProblem.OFF -> Res.string.reminders_location_off
        LocationProblem.UNAVAILABLE -> Res.string.reminders_location_failed
    }

/** «عمّان، الأردن»; for a position away from every city, its coordinates. */
@Composable
internal fun placeLabel(settings: ReminderSettings): String {
    val place = settings.place()
    val name = place.name
    if (name != null) return stringResource(Res.string.reminders_place, name, place.country.orEmpty())
    val latitude = decimal(place.coordinates.latitude)
    val longitude = decimal(place.coordinates.longitude)
    return stringResource(Res.string.reminders_coordinates, latitude, longitude)
}
