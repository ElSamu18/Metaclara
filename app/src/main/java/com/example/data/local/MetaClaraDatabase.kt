package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserSettingsEntity::class,
        DailyRateEntity::class,
        PocketEntity::class,
        TransactionEntity::class,
        GoalEntity::class,
        ChallengeEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class MetaClaraDatabase : RoomDatabase() {
    abstract fun metaClaraDao(): MetaClaraDao

    companion object {
        @Volatile
        private var INSTANCE: MetaClaraDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN lastRateDate TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN montoUsd REAL NOT NULL DEFAULT 0.0"
                )
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN montoBs REAL NOT NULL DEFAULT 0.0"
                )
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN tasaAplicada REAL NOT NULL DEFAULT 1.0"
                )
                db.execSQL(
                    """
                    UPDATE transactions
                    SET montoUsd = amountPrimary,
                        tasaAplicada = CASE WHEN exchangeRateUsed > 0 THEN exchangeRateUsed ELSE 1.0 END,
                        montoBs = ROUND(amountPrimary * (CASE WHEN exchangeRateUsed > 0 THEN exchangeRateUsed ELSE 1.0 END), 2)
                    WHERE montoUsd = 0.0
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS daily_rates (
                        userId TEXT NOT NULL,
                        dateIso TEXT NOT NULL,
                        rate REAL NOT NULL,
                        updatedAtMillis INTEGER NOT NULL,
                        PRIMARY KEY(userId, dateIso)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE goals ADD COLUMN currency TEXT NOT NULL DEFAULT 'USD'"
                )
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN usdRate REAL NOT NULL DEFAULT 0.0"
                )
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN usdtRate REAL NOT NULL DEFAULT 0.0"
                )
                db.execSQL(
                    """
                    UPDATE user_settings
                    SET usdRate = CASE WHEN primaryCurrency = 'USD' THEN exchangeRate ELSE 0.0 END,
                        usdtRate = CASE WHEN primaryCurrency = 'USDT' THEN exchangeRate ELSE 0.0 END
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN evidenceImage TEXT"
                )
            }
        }

        fun getInstance(context: Context): MetaClaraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MetaClaraDatabase::class.java,
                    "metaclara_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
