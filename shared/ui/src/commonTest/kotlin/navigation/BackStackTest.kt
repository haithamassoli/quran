package com.haithamassoli.aywabayan.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class BackStackTest {
    @Test
    fun aScreenThatIsGoneSinceTheUpdateDoesNotStopTheAppFromOpening() {
        val json =
            Json {
                serializersModule = navSavedStateConfiguration.serializersModule
                ignoreUnknownKeys = true
            }
        val gone = """{"type":"com.haithamassoli.aywabayan.ui.navigation.WirdGoalRoute","kind":"reading"}"""
        assertEquals(WirdPlansRoute, json.decodeFromString(PolymorphicSerializer(NavKey::class), gone))
    }

    @Test
    fun aPlanBegunAgainFromTheSettingsLeavesNoQuestionBehind() {
        val stack =
            mutableListOf<NavKey>(ReaderRoute(), SettingsRoute(), HifzPlanRoute, HifzStartRoute, HifzKnownRoute())
        stack.openBegunHifz()
        assertEquals(listOf<NavKey>(ReaderRoute(), SettingsRoute(), HifzRoute()), stack)
    }

    @Test
    fun theHubOpensOnceAndOnTheSectionAskedFor() {
        val stack = mutableListOf<NavKey>(ReaderRoute(), HifzRoute(), HifzPlanRoute)
        stack.open(HifzRoute(tests = true))
        assertEquals(listOf<NavKey>(ReaderRoute(), HifzRoute(tests = true)), stack)
    }

    @Test
    fun aNotificationReturnsFromAPageOfTheAlertsToAllOfThem() {
        val stack = mutableListOf<NavKey>(ReaderRoute(), RemindersRoute("LOCATION"), RemindersRoute(page = "TIMES"))
        stack.openHub(RemindersRoute())
        assertEquals(listOf<NavKey>(ReaderRoute(), RemindersRoute()), stack)
    }
}
