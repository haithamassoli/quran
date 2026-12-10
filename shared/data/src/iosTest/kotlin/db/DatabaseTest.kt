package com.haithamassoli.mathani.data.db

import androidx.room3.Room
import androidx.room3.RoomDatabase

class DatabaseTest : DatabaseContractTest() {
    override fun inMemoryDatabaseBuilder(): RoomDatabase.Builder<MathaniDatabase> =
        Room.inMemoryDatabaseBuilder<MathaniDatabase>()
}
