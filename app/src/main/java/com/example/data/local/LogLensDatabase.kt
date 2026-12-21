package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DiagnosticReportEntity::class],
    version = 4,
    exportSchema = false
)
abstract class LogLensDatabase : RoomDatabase() {
    abstract fun diagnosticReportDao(): DiagnosticReportDao

    companion object {
        @Volatile
        private var INSTANCE: LogLensDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE diagnostic_reports ADD COLUMN status TEXT NOT NULL DEFAULT 'OPEN'"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE diagnostic_reports ADD COLUMN chatHistoryJson TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE diagnostic_reports ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE diagnostic_reports ADD COLUMN developerNotes TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE diagnostic_reports ADD COLUMN generatedUnitTest TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        fun getInstance(context: Context): LogLensDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LogLensDatabase::class.java,
                    "loglens_reports.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
