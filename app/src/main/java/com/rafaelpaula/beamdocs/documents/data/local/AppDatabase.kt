package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DocumentEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documentsDao(): DocumentsDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN extractedText TEXT")
                db.execSQL("ALTER TABLE documents ADD COLUMN ocrStatus TEXT NOT NULL DEFAULT 'NONE'")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // In case V2 didn't have the columns yet
                try {
                    db.execSQL("ALTER TABLE documents ADD COLUMN extractedText TEXT")
                } catch (e: Exception) { /* Column might already exist */ }
                
                try {
                    db.execSQL("ALTER TABLE documents ADD COLUMN ocrStatus TEXT NOT NULL DEFAULT 'NONE'")
                } catch (e: Exception) { /* Column might already exist */ }
            }
        }
    }
}
