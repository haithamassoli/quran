package com.haithamassoli.aywabayan.ui.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import kotlin.test.Test
import kotlin.test.assertEquals

/** «وردي» as the versions before its [WirdRoute.progress] saved it: an object, without a field. */
@Serializable
@SerialName("com.haithamassoli.aywabayan.ui.navigation.WirdRoute")
private data object WirdRouteBefore : NavKey

/** In the form the system keeps a back stack in, which a test on the JVM has none of ([BackStackTest] reads JSON). */
class SavedBackStackTest {
    @Test
    fun theHubOfAVersionBeforeThisOneIsRestored() {
        val before =
            SavedStateConfiguration {
                serializersModule =
                    SerializersModule { polymorphic(NavKey::class) { subclass(WirdRouteBefore::class) } }
            }
        val keys = PolymorphicSerializer(NavKey::class)
        val saved = encodeToSavedState(keys, WirdRouteBefore, before)
        assertEquals<NavKey>(WirdRoute(), decodeFromSavedState(keys, saved, navSavedStateConfiguration))
    }
}
