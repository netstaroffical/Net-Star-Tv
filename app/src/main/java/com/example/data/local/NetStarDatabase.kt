package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ContinueWatchingEntity::class,
        WatchlistEntity::class,
        LiveChannelEntity::class,
        ExtensionEntity::class,
        DownloadEntity::class,
        CustomMediaEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NetStarDatabase : RoomDatabase() {
    abstract fun netStarDao(): NetStarDao

    companion object {
        @Volatile
        private var INSTANCE: NetStarDatabase? = null

        fun getInstance(context: Context): NetStarDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NetStarDatabase::class.java,
                    "netstar_database.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
