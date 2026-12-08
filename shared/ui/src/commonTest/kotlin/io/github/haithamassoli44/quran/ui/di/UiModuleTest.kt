package io.github.haithamassoli44.quran.ui.di

import io.github.haithamassoli44.quran.data.bookmarks.BookmarkRepository
import io.github.haithamassoli44.quran.data.settings.SettingsRepository
import io.github.haithamassoli44.quran.ui.AppViewModel
import io.github.haithamassoli44.quran.ui.settings.SettingsViewModel
import io.github.haithamassoli44.quran.ui.surahdetail.SurahDetailViewModel
import io.github.haithamassoli44.quran.ui.surahlist.SurahListViewModel
import io.github.haithamassoli44.quran.ui.testing.FakeBookmarkRepository
import io.github.haithamassoli44.quran.ui.testing.FakeSettingsRepository
import io.github.haithamassoli44.quran.ui.testing.MainDispatcherTest
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Checks that every view model of [uiModule] can be created once the data module's repositories exist. */
internal class UiModuleTest : MainDispatcherTest() {
    private val koin =
        koinApplication {
            modules(
                module {
                    single<BookmarkRepository> { FakeBookmarkRepository() }
                    single<SettingsRepository> { FakeSettingsRepository() }
                },
                uiModule,
            )
        }.koin

    @Test
    fun createsEveryViewModel() {
        assertNotNull(koin.get<AppViewModel>())
        assertNotNull(koin.get<SurahListViewModel>())
        assertNotNull(koin.get<SettingsViewModel>())
    }

    @Test
    fun passesTheSurahNumberToTheDetailViewModel() {
        val viewModel = koin.get<SurahDetailViewModel> { parametersOf(67) }

        assertEquals("Al-Mulk", viewModel.surah?.nameTransliterated)
    }
}
