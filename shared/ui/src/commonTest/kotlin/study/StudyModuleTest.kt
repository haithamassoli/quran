package io.github.haithamassoli44.quran.ui.study

import co.touchlab.kermit.Logger
import io.github.haithamassoli44.quran.core.AyahKey
import io.github.haithamassoli44.quran.core.mushaf.WordRef
import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import io.github.haithamassoli44.quran.data.mushaf.MushafRepository
import io.github.haithamassoli44.quran.data.study.StudyRepository
import io.github.haithamassoli44.quran.ui.study.actions.AyahActionsViewModel
import io.github.haithamassoli44.quran.ui.study.panel.StudyFocus
import io.github.haithamassoli44.quran.ui.study.panel.StudyPanelViewModel
import io.github.haithamassoli44.quran.ui.study.panel.WordAudioPlayer
import io.github.haithamassoli44.quran.ui.study.tafsir.TafsirViewModel
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository
import io.github.haithamassoli44.quran.ui.testing.FakeMushafRepository
import io.github.haithamassoli44.quran.ui.testing.FakeStudyRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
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
