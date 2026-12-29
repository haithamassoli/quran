package com.haithamassoli.aywabayan.ui.navigation

import androidx.navigation3.runtime.NavKey
import com.haithamassoli.aywabayan.core.hifz.HifzTemplate
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class BackStackTest {
    private val json =
        Json {
            serializersModule = navSavedStateConfiguration.serializersModule
            ignoreUnknownKeys = true
        }

    private fun saved(route: String) = json.decodeFromString(PolymorphicSerializer(NavKey::class), route)

    @Test
    fun aScreenThatIsGoneSinceTheUpdateDoesNotStopTheAppFromOpening() {
        val gone = """{"type":"com.haithamassoli.aywabayan.ui.navigation.WirdGoalRoute","kind":"reading"}"""
        assertEquals(WirdPlansRoute, saved(gone))
    }

    /** They opened on today alone then, and named nothing. */
    @Test
    fun theHubsOfABackStackSavedBeforeTheyOpenedOnTheirProgressAreKept() {
        val route = "com.haithamassoli.aywabayan.ui.navigation"
        assertEquals(WirdRoute(), saved("""{"type":"$route.WirdRoute"}"""))
        assertEquals(HifzRoute(tests = true), saved("""{"type":"$route.HifzRoute","tests":true}"""))
    }

    @Test
    fun backFromTheProgressOfAHubReturnsToTheProgressOfBoth() {
        val stack = mutableListOf<NavKey>(ReaderRoute(), SettingsRoute(), ProgressRoute)
        stack.open(WirdRoute(progress = true))
        // «وردي» leads to «حفظي», and a reminder of the day to its own first section.
        stack.open(HifzRoute())
        stack.openHub(WirdRoute())
        assertEquals(listOf<NavKey>(ReaderRoute(), SettingsRoute(), ProgressRoute, WirdRoute()), stack)
        stack.pop()
        assertEquals(ProgressRoute, stack.last())
    }

    @Test
    fun aPlanBegunAgainFromTheSettingsLeavesNoQuestionBehind() {
        val stack =
            mutableListOf<NavKey>(ReaderRoute(), SettingsRoute(), HifzPlanRoute, HifzStartRoute, HifzKnownRoute())
        stack.openBegunHifz()
        assertEquals(listOf<NavKey>(ReaderRoute(), SettingsRoute(), HifzRoute()), stack)
    }

    @Test
    fun aTargetFromTheReadyOnesLeadsToItsPortionAndPastThem() {
        val stack = mutableListOf<NavKey>(ReaderRoute(), WirdRoute(), WirdAddRoute, HifzGoalRoute(HifzTemplate.MULK))
        stack.openAimedHifz()
        assertEquals(listOf<NavKey>(ReaderRoute(), WirdRoute(), HifzRoute()), stack)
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
