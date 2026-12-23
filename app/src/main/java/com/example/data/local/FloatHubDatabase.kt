package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [FloatingAppEntity::class], version = 1, exportSchema = false)
abstract class FloatHubDatabase : RoomDatabase() {
    abstract fun floatingAppDao(): FloatingAppDao

    companion object {
        @Volatile
        private var instance: FloatHubDatabase? = null

        fun getInstance(context: Context): FloatHubDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FloatHubDatabase::class.java,
                    "floathub.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
