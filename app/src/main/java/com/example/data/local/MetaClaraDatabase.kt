package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserSettingsEntity::class,
        PocketEntity::class,
        TransactionEntity::class,
        GoalEntity::class,
        ChallengeEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MetaClaraDatabase : RoomDatabase() {
    abstract fun metaClaraDao(): MetaClaraDao

    companion object {
        @Volatile
        private var INSTANCE: MetaClaraDatabase? = null

        fun getInstance(context: Context): MetaClaraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MetaClaraDatabase::class.java,
                    "metaclara_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
