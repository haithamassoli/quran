package io.github.haithamassoli44.quran.ui.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/** A destination of the app. Routes are serializable so the back stack survives process death. */
@Serializable
internal sealed interface Route : NavKey

@Serializable
internal data object SurahListRoute : Route

@Serializable
internal data class SurahDetailRoute(
    val surahNumber: Int,
) : Route

@Serializable
internal data object SettingsRoute : Route

/** Tells the saved-state machinery how to (de)serialize the [NavKey]s on the back stack. */
internal val navSavedStateConfiguration =
    SavedStateConfiguration {
        serializersModule =
            SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(SurahListRoute::class, SurahListRoute.serializer())
                    subclass(SurahDetailRoute::class, SurahDetailRoute.serializer())
                    subclass(SettingsRoute::class, SettingsRoute.serializer())
                }
            }
    }
