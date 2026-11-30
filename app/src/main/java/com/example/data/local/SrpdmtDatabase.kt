package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [GameProfileEntity::class, ControlLayoutEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SrpdmtDatabase : RoomDatabase() {
    abstract fun gameProfileDao(): GameProfileDao
    abstract fun controlLayoutDao(): ControlLayoutDao

    companion object {
        fun create(context: Context): SrpdmtDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                SrpdmtDatabase::class.java,
                "srpdmt_local.db"
            ).build()
        }
    }
}
