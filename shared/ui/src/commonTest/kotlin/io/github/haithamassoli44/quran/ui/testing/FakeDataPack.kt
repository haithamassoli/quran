package io.github.haithamassoli44.quran.ui.testing

import io.github.haithamassoli44.quran.data.pack.DataPack
import io.github.haithamassoli44.quran.data.pack.DataPackFiles
import io.github.haithamassoli44.quran.data.pack.DataPackState
import io.github.haithamassoli44.quran.data.pack.Ornament
import io.github.haithamassoli44.quran.data.pack.PackFont
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A data pack whose [ensureInstalled] moves to [outcomes] in turn (the last one repeats), counting the calls.
 * Starts in [DataPackState.Checking] like the real one.
 */
internal class FakeDataPack(
    private val outcomes: List<DataPackState> = listOf(DataPackState.Ready),
) : DataPack {
    override val state = MutableStateFlow<DataPackState>(DataPackState.Checking)

    var installCalls = 0
        private set

    override suspend fun ensureInstalled() {
        state.value = outcomes[minOf(installCalls, outcomes.lastIndex)]
        installCalls++
    }
}

/** A pack without any files. */
internal class FakeDataPackFiles : DataPackFiles {
    override suspend fun lineImage(
        page: Int,
        line: Int,
    ): ByteArray? = null

    override suspend fun ornament(
        name: Ornament,
        night: Boolean,
    ): ByteArray? = null

    override suspend fun font(font: PackFont): ByteArray? = null
}
