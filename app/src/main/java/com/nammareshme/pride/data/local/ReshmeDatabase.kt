package com.nammareshme.pride.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.nammareshme.pride.data.local.dao.BatchDao
import com.nammareshme.pride.data.local.dao.ClimateLogDao
import com.nammareshme.pride.data.local.dao.UserDao
import com.nammareshme.pride.data.local.entity.BatchEntity
import com.nammareshme.pride.data.local.entity.ClimateLogEntity
import com.nammareshme.pride.data.local.entity.UserEntity

/**
 * The main Room Database for Namma Reshme.
 *
 * Equivalent to localStorage in the web app but with full relational structure:
 *   users          ← UserEntity
 *   batches        ← BatchEntity  (FK → users)
 *   climate_logs   ← ClimateLogEntity (FK → batches, CASCADE delete)
 *
 * Version history:
 *   1 – Initial schema
 */
@Database(
    entities = [
        UserEntity::class,
        BatchEntity::class,
        ClimateLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class ReshmeDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun batchDao(): BatchDao
    abstract fun climateLogDao(): ClimateLogDao

    companion object {
        @Volatile
        private var INSTANCE: ReshmeDatabase? = null

        /**
         * Thread-safe singleton instance.
         * Call this from your Application class or from a DI container.
         */
        fun getInstance(context: Context): ReshmeDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ReshmeDatabase::class.java,
                    "namma_reshme_db"
                )
                    // Allows queries on the main thread ONLY for tests/demo.
                    // Remove this in production and always use coroutines.
                    // .allowMainThreadQueries()
                    .fallbackToDestructiveMigration()   // Drop & recreate on schema change during dev
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
