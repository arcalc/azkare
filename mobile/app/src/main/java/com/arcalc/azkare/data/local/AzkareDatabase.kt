package com.arcalc.azkare.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CategoryEntity::class, DhikrEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AzkareDatabase : RoomDatabase() {
    abstract fun azkareDao(): AzkareDao

    companion object {
        @Volatile
        private var INSTANCE: AzkareDatabase? = null

        fun getInstance(context: Context): AzkareDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AzkareDatabase::class.java,
                    "azkare.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
