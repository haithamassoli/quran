package io.github.haithamassoli44.quran.data.db

import androidx.room3.Room
import androidx.room3.RoomDatabase

class DatabaseTest : DatabaseContractTest() {
    override fun inMemoryDatabaseBuilder(): RoomDatabase.Builder<QuranDatabase> =
        Room.inMemoryDatabaseBuilder<QuranDatabase>()
}
