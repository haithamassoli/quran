package com.haithamassoli.mathani.ui.study

import co.touchlab.kermit.Logger
import com.haithamassoli.mathani.core.AyahKey
import com.haithamassoli.mathani.core.mushaf.WordRef
import com.haithamassoli.mathani.data.bookmarks.BookmarkRepository
import com.haithamassoli.mathani.data.mushaf.MushafRepository
import com.haithamassoli.mathani.data.study.StudyRepository
import com.haithamassoli.mathani.ui.study.actions.AyahActionsViewModel
import com.haithamassoli.mathani.ui.study.panel.StudyFocus
import com.haithamassoli.mathani.ui.study.panel.StudyPanelViewModel
import com.haithamassoli.mathani.ui.study.panel.WordAudioPlayer
import com.haithamassoli.mathani.ui.study.tafsir.TafsirViewModel
import com.haithamassoli.mathani.ui.testing.FakeBookmarkRepository
import com.haithamassoli.mathani.ui.testing.FakeMushafRepository
import com.haithamassoli.mathani.ui.testing.FakeStudyRepository
import com.haithamassoli.mathani.ui.testing.MainDispatcherTest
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
                    single<BookmarkRepository> { FakeBookmarkRepository() }
                    single<MushafRepository> { FakeMushafRepository() }
                },
                studyModule,
            )
        }.koin

    @Test
    fun createsEveryViewModel() {
        val ayah = AyahKey(2, 67)
        assertNotNull(koin.get<AyahActionsViewModel> { parametersOf(ayah) })
        assertNotNull(koin.get<StudyPanelViewModel> { parametersOf(StudyFocus(WordRef(ayah, 1), page = 10)) })
        assertNotNull(koin.get<TafsirViewModel> { parametersOf(ayah) })
    }

    @Test
    fun theSessionIsSharedAndEachSheetGetsItsOwnPlayer() {
        assertSame(koin.get<StudySession>(), koin.get<StudySession>())
        assertNotSame(koin.get<WordAudioPlayer>(), koin.get<WordAudioPlayer>())
    }
}
