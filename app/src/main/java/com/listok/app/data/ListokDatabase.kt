package com.listok.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PlantEntity::class, WateringEventEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class ListokDatabase : RoomDatabase() {
    abstract fun plants(): PlantDao
    abstract fun events(): EventDao

    companion object {
        @Volatile
        private var instance: ListokDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN previousLastWateredEpochDay INTEGER")
                db.execSQL("ALTER TABLE events ADD COLUMN previousNextWateringEpochDay INTEGER")
            }
        }

        fun get(context: Context): ListokDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ListokDatabase::class.java,
                    "listok.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
