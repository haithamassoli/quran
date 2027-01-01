package com.haithamassoli.aywabayan.ui.study

import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.core.AyahKey
import com.haithamassoli.aywabayan.core.mushaf.WordRef
import com.haithamassoli.aywabayan.data.bookmarks.BookmarkRepository
import com.haithamassoli.aywabayan.data.mushaf.MushafRepository
import com.haithamassoli.aywabayan.data.pack.DataPack
import com.haithamassoli.aywabayan.data.settings.SettingsRepository
import com.haithamassoli.aywabayan.data.study.DownloadedTafsirRepository
import com.haithamassoli.aywabayan.data.study.StudyRepository
import com.haithamassoli.aywabayan.ui.study.actions.AyahActionsViewModel
import com.haithamassoli.aywabayan.ui.study.panel.StudyFocus
import com.haithamassoli.aywabayan.ui.study.panel.StudyPanelViewModel
import com.haithamassoli.aywabayan.ui.study.panel.StudySegment
import com.haithamassoli.aywabayan.ui.study.panel.WordAudioPlayer
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirPickerViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirReadingViewModel
import com.haithamassoli.aywabayan.ui.study.tafsir.TafsirViewModel
import com.haithamassoli.aywabayan.ui.testing.FakeBookmarkRepository
import com.haithamassoli.aywabayan.ui.testing.FakeDataPack
import com.haithamassoli.aywabayan.ui.testing.FakeDownloadedTafsirRepository
import com.haithamassoli.aywabayan.ui.testing.FakeMushafRepository
import com.haithamassoli.aywabayan.ui.testing.FakeSettingsRepository
import com.haithamassoli.aywabayan.ui.testing.FakeStudyRepository
import com.haithamassoli.aywabayan.ui.testing.MainDispatcherTest
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/** Checks that [studyModule] can build its view models from the data module's repositories and a key. */
internal class StudyModuleTest : MainDispatcherTest() {
    private val koin =
        koinApplication {
            modules(
                module {
                    single<Logger> { this@StudyModuleTest.logger }
                    single<StudyRepository> { FakeStudyRepository() }
                    single<DownloadedTafsirRepository> { FakeDownloadedTafsirRepository() }
                    single<BookmarkRepository> { FakeBookmarkRepository() }
                    single<MushafRepository> { FakeMushafRepository() }
                    single<SettingsRepository> { FakeSettingsRepository() }
                    single<DataPack> { FakeDataPack() }
                },
                studyModule,
            )
        }.koin

    @Test
    fun createsEveryViewModel() {
        val ayah = AyahKey(2, 67)
        assertNotNull(koin.get<AyahActionsViewModel> { parametersOf(ayah, null) })
        assertNotNull(koin.get<AyahActionsViewModel> { parametersOf(ayah, "saadi") })
        assertNotNull(
            koin.get<StudyPanelViewModel> {
                parametersOf(StudyFocus(WordRef(ayah, 1), page = 10), StudySegment.SURAH)
            },
        )
        assertNotNull(koin.get<SurahInfoViewModel> { parametersOf(2) })
        assertNotNull(koin.get<TafsirViewModel> { parametersOf(ayah, null) })
        assertNotNull(koin.get<TafsirViewModel> { parametersOf(ayah, "@irab") })
        assertNotNull(koin.get<TafsirPickerViewModel>())
        assertNotNull(koin.get<TafsirReadingViewModel>())
    }

    @Test
    fun theSessionIsSharedAndEachSheetGetsItsOwnPlayer() {
        assertSame(koin.get<StudySession>(), koin.get<StudySession>())
        assertNotSame(koin.get<WordAudioPlayer>(), koin.get<WordAudioPlayer>())
    }
}
