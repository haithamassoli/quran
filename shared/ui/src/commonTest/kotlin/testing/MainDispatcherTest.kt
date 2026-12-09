package io.github.haithamassoli44.quran.ui.testing

import co.touchlab.kermit.Logger
import co.touchlab.kermit.loggerConfigInit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

/** Base class for view model tests: `viewModelScope` runs on an unconfined test dispatcher. */
@OptIn(ExperimentalCoroutinesApi::class)
internal abstract class MainDispatcherTest {
    /** A logger without writers, so tests neither print nor touch platform logging facilities. */
    protected val logger = Logger(loggerConfigInit())

    @BeforeTest
    fun setMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }
}
