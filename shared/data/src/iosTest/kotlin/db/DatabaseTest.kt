package com.haithamassoli.aywabayan.data.db

import androidx.room3.Room
import androidx.room3.RoomDatabase

class DatabaseTest : DatabaseContractTest() {
    override fun inMemoryDatabaseBuilder(): RoomDatabase.Builder<AyWaBayanDatabase> =
        Room.inMemoryDatabaseBuilder<AyWaBayanDatabase>()
}
