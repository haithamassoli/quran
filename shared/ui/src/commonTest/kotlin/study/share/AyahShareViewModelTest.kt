package com.haithamassoli.aywabayan.ui.study.share

import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.links.LinkMode
import com.haithamassoli.aywabayan.core.study.AyahStudy
import com.haithamassoli.aywabayan.data.settings.ShareFormat
import com.haithamassoli.aywabayan.data.settings.SharePreferences
import com.haithamassoli.aywabayan.data.settings.ShareScript
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirChoiceReader
import com.haithamassoli.aywabayan.ui.testing.FakeDownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class AyahShareViewModelTest : MainDispatcherTest() {
    private val settings = FakeSettingsRepository()
    private val downloaded = FakeDownloadedTafsirRepository()

    private fun study(texts: Map<Int, String> = (1..7).associateWith { "آية $it" }) =
        FakeStudyRepository(
            ayahs =
                texts.entries.associate { (number, text) ->
                    AyahKey(3, number) to
                        AyahStudy(AyahKey(3, number), text, irab = null, nozool = null, tajweedNotes = null)
                } +
                    (
                        AyahKey(
                            1,
                            1,
                        ) to AyahStudy(AyahKey(1, 1), BASMALA, irab = null, nozool = null, tajweedNotes = null)
                    ),
            tafsirTexts = mapOf(AyahKey(3, 2) to mapOf(3 to "تفسير الثانية")),
        )

    private fun viewModel(
        ayah: AyahKey = AyahKey(3, 2),
        study: FakeStudyRepository = study(),
        mode: LinkMode? = null,
    ) = AyahShareViewModel(
        ayah = ayah,
        mode = mode,
        studyRepository = study,
        mushafRepository = FakeMushafRepository(),
        downloadedTafsirRepository = downloaded,
        settings = settings,
        tafsirChoices = TafsirChoiceReader(study, downloaded, settings, logger),
        logger = logger,
    )

    @Test
    fun startsAtThePressedAyahWithItsTextAndTheSurahTitle() =
        runTest {
            val state = viewModel().state.value

            assertEquals(2..2, state.range)
            assertEquals(listOf("آية 2"), state.loaded?.map { it.uthmani })
            assertEquals(0xE000 + 3, state.titleCodePoint)
            assertEquals("﴿آية 2﴾ [آل عمران: ٢]", state.text)
        }

    @Test
    fun theLinkGoesWithTheTextAndTheImageUntilItIsTurnedOff() =
        runTest {
            val viewModel = viewModel()
            viewModel.setLast(4)
            val state = viewModel.state.value
            assertEquals("${state.text}\nhttps://quran.assoli.site/surah/3/2-4", state.message)
            assertEquals("آل عمران: ٢-٤\nhttps://quran.assoli.site/surah/3/2-4", state.caption)

            viewModel.update { it.copy(link = false) }
            assertEquals(state.text, viewModel.state.value.message)
            assertNull(viewModel.state.value.caption)
        }

    @Test
    fun theLinkOpensTheReadersModeOnlyWhenAsked() =
        runTest {
            settings.setTafsirSelection(listOf("@irab"))
            val viewModel = viewModel(mode = LinkMode.TAFSIR)
            assertEquals("https://quran.assoli.site/surah/3/2", viewModel.state.value.url)

            viewModel.openSameMode(true)
            assertEquals("https://quran.assoli.site/surah/3/2?mode=tafsir&tafsir=irab", viewModel.state.value.url)
        }

    @Test
    fun theEndsOfTheRangeStayInTheSurahAndInOrder() =
        runTest {
            val viewModel = viewModel()

            viewModel.setLast(500)
            assertEquals(2..200, viewModel.state.value.range)
            viewModel.setLast(4)
            viewModel.setFirst(6)
            assertEquals(6..6, viewModel.state.value.range)
            viewModel.setFirst(3)
            viewModel.setLast(1)
            assertEquals(1..1, viewModel.state.value.range)
            viewModel.setFirst(0)
            assertEquals(1..1, viewModel.state.value.range)
        }

    @Test
    fun aRangeOfAyahsIsSharedAsOneQuotation() =
        runTest {
            val viewModel = viewModel()
            settings.sharing.value = SharePreferences(format = ShareFormat.TEXT, script = ShareScript.UTHMANI)

            viewModel.setLast(4)

            assertEquals(3, viewModel.state.value.count)
            assertEquals("﴿آية 2 (٢) آية 3 (٣) آية 4 (٤)﴾ [آل عمران: ٢-٤]", viewModel.state.value.text)
        }

    @Test
    fun theChosenTafsirFollowsTheTextAndIsReadOnlyForText() =
        runTest {
            val study = study()
            val viewModel = viewModel(study = study)

            settings.sharing.value = SharePreferences(format = ShareFormat.IMAGE, tafsir = "saadi")
            assertNull(viewModel.state.value.tafsir)
            assertEquals(emptyList(), study.tafsirBooksAsked)

            settings.sharing.value = SharePreferences(format = ShareFormat.TEXT, tafsir = "saadi")
            assertEquals(
                "تفسير السعدي",
                viewModel.state.value.chosenTafsir
                    ?.nameArabic,
            )
            assertEquals(
                """
                ﴿آية 2﴾ [آل عمران: ٢]

                تفسير السعدي:

                تفسير الثانية
                """.trimIndent(),
                viewModel.state.value.text,
            )
            assertEquals(listOf(setOf(3)), study.tafsirBooksAsked)
        }

    @Test
    fun theBasmalaOpensTheImageOfASurahsFirstAyah() =
        runTest {
            assertEquals(BASMALA, viewModel(ayah = AyahKey(3, 1)).state.value.basmala)
        }

    @Test
    fun anImageOfMoreThanAboutTwoPagesCannotBeShared() =
        runTest {
            val long = "ب".repeat(AyahShareUiState.IMAGE_TEXT_LIMIT / 2 + 1)
            val viewModel = viewModel(study = study(mapOf(1 to long, 2 to long)), ayah = AyahKey(3, 1))

            assertTrue(viewModel.state.value.canShare)
            viewModel.setLast(2)
            assertTrue(viewModel.state.value.imageTooLong)
            assertFalse(viewModel.state.value.canShare)
        }

    @Test
    fun choicesAreSaved() =
        runTest {
            viewModel().update { it.copy(showAppName = false) }

            assertFalse(settings.sharing.value.showAppName)
        }

    private companion object {
        const val BASMALA = "بِسۡمِ ٱللَّهِ"
    }
}
